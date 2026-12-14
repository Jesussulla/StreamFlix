package streamflix.servidor;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import streamflix.Main;
import streamflix.algoritmos.ArbolPerfil;
import streamflix.algoritmos.Hibrido;
import streamflix.algoritmos.RecomendadorArbol;
import streamflix.analisis.KMeans;
import streamflix.datos.CargadorCatalogo;
import streamflix.datos.ConjuntoDatos;
import streamflix.datos.GeneradorDatos;
import streamflix.exportar.Json;
import streamflix.modelo.Pelicula;
import streamflix.modelo.Recomendacion;
import streamflix.modelo.Usuario;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ServidorWeb {
    private static ConjuntoDatos datos;
    private static Hibrido modelo;
    private static RecomendadorNavegador navegador;
    private static final Map<String, Integer> indicePelicula = new HashMap<String, Integer>();
    private static final Map<String, Integer> indiceUsuario = new HashMap<String, Integer>();

    public static void main(String[] args) throws Exception {
        int puerto = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        System.out.println("Cargando datos y entrenando el modelo híbrido...");
        List<Pelicula> cat = CargadorCatalogo.leer("datos/peliculas.csv");
        datos = new GeneradorDatos(cat, Main.SEMILLA).generar(Main.USUARIOS);
        modelo = new Hibrido();
        long t0 = System.currentTimeMillis();
        modelo.entrenar(datos);
        for (Usuario u : datos.usuarios) indiceUsuario.put(u.id, u.indice);
        for (Pelicula p : datos.peliculas) indicePelicula.put(p.id, p.indice);
        navegador = new RecomendadorNavegador(datos, modelo.contenido());

        double[][] pref = KMeans.vectoresPreferencia(datos);
        KMeans mejor = null;
        double mejorSil = -1;
        for (int k = 4; k <= 10; k++) {
            KMeans km = new KMeans(k, Main.SEMILLA).entrenar(pref);
            double sil = km.silueta(pref);
            if (sil > mejorSil) { mejorSil = sil; mejor = km; }
        }
        String[] nombres = new String[mejor.k];
        for (int q = 0; q < mejor.k; q++) nombres[q] = mejor.nombreGrupo(q);
        List<Integer> todos = new ArrayList<Integer>();
        for (int u = 0; u < datos.numUsuarios(); u++) todos.add(u);
        ArbolPerfil arbolPerfil = new ArbolPerfil();
        arbolPerfil.entrenar(datos, mejor.grupo, nombres, todos);
        navegador.setArbolPerfil(arbolPerfil, nombres);
        System.out.println("Árbol de perfil listo: " + mejor.k + " grupos de gustos");
        System.out.println("Modelo listo en " + (System.currentTimeMillis() - t0) + " ms");

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        server.createContext("/api/recomendar", ServidorWeb::recomendar);
        server.createContext("/api/para-ti", ServidorWeb::paraTi);
        server.createContext("/api/similares", ServidorWeb::similares);
        server.createContext("/api/estado", ServidorWeb::estado);
        server.createContext("/", ServidorWeb::archivo);
        server.start();
        System.out.println("Abrir en el navegador: http://localhost:" + puerto);
        System.out.println("Presionar Ctrl + C para detener.");
    }

    private static void recomendar(HttpExchange ex) throws IOException {
        Map<String, String> q = parametros(ex.getRequestURI().getRawQuery());
        Integer u = indiceUsuario.get(q.getOrDefault("usuario", "U0001").toUpperCase());
        if (u == null) {
            responder(ex, 404, "application/json", "{\"error\":\"Usuario no encontrado\"}");
            return;
        }
        int n;
        try {
            n = Math.max(1, Math.min(30, Integer.parseInt(q.getOrDefault("n", "10"))));
        } catch (NumberFormatException e) {
            n = 10;
        }
        long t0 = System.nanoTime();
        List<Recomendacion> recs = modelo.recomendar(u, n);
        double ms = (System.nanoTime() - t0) / 1e6;
        List<Object> lista = new ArrayList<Object>();
        for (Recomendacion r : recs) {
            Map<String, Object> m = Json.obj();
            m.put("pelicula", datos.peliculas.get(r.pelicula).id);
            m.put("titulo", datos.peliculas.get(r.pelicula).titulo);
            m.put("notaEstimada", Json.r(r.puntaje, 2));
            m.put("motivo", r.motivo);
            lista.add(m);
        }
        Map<String, Object> out = Json.obj();
        out.put("usuario", datos.usuarios.get(u).id);
        out.put("tiempoMs", Json.r(ms, 3));
        out.put("recomendaciones", lista);
        responder(ex, 200, "application/json", Json.escribir(out));
    }

    private static int entero(String valor, int defecto, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(valor)));
        } catch (NumberFormatException e) {
            return defecto;
        }
    }

    private static Map<String, Object> pelicula(Recomendacion r) {
        Map<String, Object> m = Json.obj();
        m.put("pelicula", datos.peliculas.get(r.pelicula).id);
        m.put("titulo", datos.peliculas.get(r.pelicula).titulo);
        m.put("puntaje", Json.r(r.puntaje, 3));
        m.put("motivo", r.motivo);
        return m;
    }

    private static void paraTi(HttpExchange ex) throws IOException {
        Map<String, String> q = parametros(ex.getRequestURI().getRawQuery());
        List<Integer> gustos = new ArrayList<Integer>();
        for (String id : q.getOrDefault("gustos", "").split(",")) {
            Integer i = indicePelicula.get(id.trim().toUpperCase());
            if (i != null && !gustos.contains(i)) gustos.add(i);
        }
        int n = entero(q.getOrDefault("n", "14"), 14, 1, 40);
        Usuario perfil = perfil(q);
        long t0 = System.nanoTime();
        RecomendadorNavegador.Resultado res = navegador.paraPerfil(gustos, n, perfil);
        double ms = (System.nanoTime() - t0) / 1e6;
        List<Object> lista = new ArrayList<Object>();
        for (Recomendacion r : res.lista) lista.add(pelicula(r));
        Map<String, Object> out = Json.obj();
        out.put("motor", "java");
        out.put("vecinos", res.vecinosUsados);
        if (res.grupo != null) {
            Map<String, Object> g = Json.obj();
            g.put("nombre", res.grupo.nombre);
            g.put("confianza", Json.r(res.grupo.confianza, 3));
            g.put("camino", res.grupo.camino);
            List<Object> prob = new ArrayList<Object>();
            for (double v : res.grupo.probabilidades) prob.add(Json.r(v, 3));
            g.put("probabilidades", prob);
            List<Object> fav = new ArrayList<Object>();
            for (Recomendacion r : res.grupo.favoritas) fav.add(pelicula(r));
            g.put("favoritas", fav);
            out.put("arbol", g);
        }
        out.put("tiempoMs", Json.r(ms, 2));
        out.put("recomendaciones", lista);
        responder(ex, 200, "application/json", Json.escribir(out));
    }

    private static Usuario perfil(Map<String, String> q) {
        String horario = valido(q.get("horario"), RecomendadorArbol.HORARIOS);
        String dispositivo = valido(q.get("dispositivo"), RecomendadorArbol.DISPOSITIVOS);
        String plan = valido(q.get("plan"), ArbolPerfil.PLANES);
        String pais = valido(q.get("pais"), ArbolPerfil.PAISES);
        int edad = entero(q.getOrDefault("edad", ""), -1, -1, 99);

        int meses = entero(q.getOrDefault("meses", ""), 1, 1, 60);
        if (edad < 13 || horario == null || dispositivo == null || plan == null || pais == null) return null;
        return new Usuario(-1, "WEB", "web", edad, pais, plan, dispositivo, horario, meses, -1);
    }

    private static String valido(String v, String[] opciones) {
        if (v == null) return null;
        for (String o : opciones) if (o.equals(v.trim())) return o;
        return null;
    }

    private static void similares(HttpExchange ex) throws IOException {
        Map<String, String> q = parametros(ex.getRequestURI().getRawQuery());
        Integer p = indicePelicula.get(q.getOrDefault("pelicula", "").trim().toUpperCase());
        if (p == null) {
            responder(ex, 404, "application/json", "{\"error\":\"Película no encontrada\"}");
            return;
        }
        int n = entero(q.getOrDefault("n", "8"), 8, 1, 30);
        long t0 = System.nanoTime();
        List<Recomendacion> recs = navegador.similares(p, n);
        double ms = (System.nanoTime() - t0) / 1e6;
        List<Object> lista = new ArrayList<Object>();
        for (Recomendacion r : recs) lista.add(pelicula(r));
        Map<String, Object> out = Json.obj();
        out.put("motor", "java");
        out.put("tiempoMs", Json.r(ms, 2));
        out.put("recomendaciones", lista);
        responder(ex, 200, "application/json", Json.escribir(out));
    }

    private static void estado(HttpExchange ex) throws IOException {
        Map<String, Object> out = Json.obj();
        out.put("motor", "java");
        out.put("modelo", modelo.nombre());
        out.put("pesos", modelo.pesos());
        out.put("usuarios", datos.numUsuarios());
        out.put("peliculas", datos.numPeliculas());
        out.put("interacciones", datos.interacciones.size());
        responder(ex, 200, "application/json", Json.escribir(out));
    }

    private static void archivo(HttpExchange ex) throws IOException {
        String ruta = ex.getRequestURI().getPath();
        File f = new File("StreamFlix.html");
        if (!(ruta.equals("/") || ruta.equals("/StreamFlix.html")) || !f.isFile()) {
            responder(ex, 404, "text/plain", "No encontrado");
            return;
        }
        byte[] contenido = Files.readAllBytes(f.toPath());
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        ex.sendResponseHeaders(200, contenido.length);
        OutputStream os = ex.getResponseBody();
        os.write(contenido);
        os.close();
    }

    private static void responder(HttpExchange ex, int codigo, String tipo, String cuerpo) throws IOException {
        byte[] b = cuerpo.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", tipo + (tipo.contains("charset") ? "" : "; charset=utf-8"));
        ex.sendResponseHeaders(codigo, b.length);
        OutputStream os = ex.getResponseBody();
        os.write(b);
        os.close();
    }

    private static Map<String, String> parametros(String q) throws IOException {
        Map<String, String> m = new HashMap<String, String>();
        if (q == null) return m;
        for (String par : q.split("&")) {
            int i = par.indexOf('=');
            if (i > 0) m.put(URLDecoder.decode(par.substring(0, i), "UTF-8"), URLDecoder.decode(par.substring(i + 1), "UTF-8"));
        }
        return m;
    }
}
