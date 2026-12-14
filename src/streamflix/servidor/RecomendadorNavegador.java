package streamflix.servidor;

import streamflix.algoritmos.ArbolPerfil;
import streamflix.algoritmos.BasadoEnContenido;
import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Interaccion;
import streamflix.modelo.Recomendacion;
import streamflix.modelo.Usuario;
import streamflix.recursividad.ExploradorSimilares;
import streamflix.recursividad.OrdenRecursivo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class RecomendadorNavegador {
    public static final int VECINOS = 25;

    private final ConjuntoDatos datos;
    private final BasadoEnContenido contenido;
    private final ExploradorSimilares explorador;
    private final boolean[][] gusta;
    private final boolean[][] vio;
    private final int[] cuantasLeGustan;
    private final int[] gustaA;
    private final double[] tasaGusto;
    private ArbolPerfil arbolPerfil;
    private String[] nombresGrupo;

    public RecomendadorNavegador(ConjuntoDatos datos, BasadoEnContenido contenido) {
        this.datos = datos;
        this.contenido = contenido;
        this.explorador = new ExploradorSimilares(contenido.matrizSimilitud(), 4);
        int nu = datos.numUsuarios(), np = datos.numPeliculas();
        gusta = new boolean[nu][np];
        vio = new boolean[nu][np];
        cuantasLeGustan = new int[nu];
        gustaA = new int[np];
        int[] vistas = new int[np];
        for (Interaccion in : datos.interacciones) {
            vio[in.usuario][in.pelicula] = true;
            vistas[in.pelicula]++;
            if (in.leGusto() && !gusta[in.usuario][in.pelicula]) {
                gusta[in.usuario][in.pelicula] = true;
                cuantasLeGustan[in.usuario]++;
                gustaA[in.pelicula]++;
            }
        }
        tasaGusto = new double[np];
        for (int p = 0; p < np; p++) tasaGusto[p] = (gustaA[p] + 1.0) / (vistas[p] + 2.0);
    }

    public void setArbolPerfil(ArbolPerfil arbol, String[] nombres) {
        this.arbolPerfil = arbol;
        this.nombresGrupo = nombres;
    }

    public static class Grupo {
        public int grupo;
        public String nombre;
        public double confianza;
        public double[] probabilidades;
        public List<String> camino;
        public final List<Recomendacion> favoritas = new ArrayList<Recomendacion>();
        public double[] puntajeNormalizado;
    }

    public Grupo grupo(Usuario u, int n) {
        if (arbolPerfil == null || u == null) return null;
        Grupo g = new Grupo();
        double[] x = ArbolPerfil.caracteristicas(u);
        g.grupo = arbolPerfil.arbol().predecir(x);
        g.nombre = nombresGrupo[g.grupo];
        g.probabilidades = arbolPerfil.arbol().probabilidades(x);
        g.confianza = g.probabilidades[g.grupo];
        g.camino = arbolPerfil.arbol().camino(x);
        double[] notas = arbolPerfil.notaGrupo()[g.grupo];
        double max = 1e-9;
        for (double v : notas) max = Math.max(max, v);
        g.puntajeNormalizado = new double[notas.length];
        List<Recomendacion> c = new ArrayList<Recomendacion>();
        for (int p = 0; p < notas.length; p++) {
            g.puntajeNormalizado[p] = notas[p] / max;
            c.add(new Recomendacion(p, notas[p], "Favorita del grupo " + g.nombre));
        }
        g.favoritas.addAll(OrdenRecursivo.mejores(c, n));
        return g;
    }

    public static class Resultado {
        public final List<Recomendacion> lista = new ArrayList<Recomendacion>();
        public int vecinosUsados;
        public Grupo grupo;
    }

    public Resultado paraPerfil(List<Integer> leGustan, int n, Usuario perfil) {
        Resultado res = new Resultado();
        int np = datos.numPeliculas(), nu = datos.numUsuarios();
        res.grupo = grupo(perfil, 10);
        if (leGustan.isEmpty()) {
            if (res.grupo != null) {
                List<Recomendacion> fav = grupo(perfil, n).favoritas;
                res.lista.addAll(fav);
            }
            return res;
        }
        boolean[] marcada = new boolean[np];
        for (int p : leGustan) marcada[p] = true;

        double[] sim = new double[nu];
        for (int v = 0; v < nu; v++) {
            if (cuantasLeGustan[v] == 0) continue;
            int comunes = 0;
            for (int p : leGustan) if (gusta[v][p]) comunes++;
            sim[v] = comunes / Math.sqrt((double) leGustan.size() * cuantasLeGustan[v]);
        }
        int[] vecinos = mejores(sim, VECINOS);
        res.vecinosUsados = vecinos.length;

        double[] explorado = new double[np];
        for (int p : leGustan) {
            Map<Integer, Double> m = explorador.explorar(p, 3, true);
            for (Map.Entry<Integer, Double> e : m.entrySet())
                explorado[e.getKey()] = Math.max(explorado[e.getKey()], e.getValue());
        }

        List<Recomendacion> candidatos = new ArrayList<Recomendacion>();
        for (int c = 0; c < np; c++) {
            if (marcada[c]) continue;
            double sumaGusto = 0, sumaVio = 0;
            int aCuantos = 0;
            for (int v : vecinos) {
                if (vio[v][c]) sumaVio += sim[v];
                if (gusta[v][c]) { sumaGusto += sim[v]; aCuantos++; }
            }

            double colaborativo = (sumaGusto + tasaGusto[c]) / (sumaVio + 1.0);

            int desde = -1;
            double cont = 0;
            for (int p : leGustan) {
                double s = contenido.similitud(p, c);
                if (s > cont) { cont = s; desde = p; }
            }
            double deGrupo = res.grupo == null ? 0 : res.grupo.puntajeNormalizado[c];
            double puntaje = res.grupo == null
                    ? 0.55 * colaborativo + 0.35 * cont + 0.10 * explorado[c]
                    : 0.48 * colaborativo + 0.30 * cont + 0.08 * explorado[c] + 0.14 * deGrupo;
            String motivo;
            if (aCuantos >= 3 && 0.55 * colaborativo >= 0.35 * cont)
                motivo = "Gustó a " + aCuantos + " usuarios como tú";
            else if (res.grupo != null && deGrupo >= 0.75 && 0.14 * deGrupo >= 0.30 * cont * 0.5)
                motivo = "Favorita del grupo " + res.grupo.nombre;
            else if (desde >= 0)
                motivo = "Parecida a " + datos.peliculas.get(desde).titulo;
            else
                motivo = "Bien valorada por usuarios parecidos";
            candidatos.add(new Recomendacion(c, puntaje, motivo));
        }
        List<Recomendacion> ordenadas = OrdenRecursivo.ordenar(candidatos);
        for (int i = 0; i < Math.min(n, ordenadas.size()); i++) res.lista.add(ordenadas.get(i));
        return res;
    }

    public List<Recomendacion> similares(int p, int n) {
        int np = datos.numPeliculas(), nu = datos.numUsuarios();
        List<Recomendacion> lista = new ArrayList<Recomendacion>();
        for (int q = 0; q < np; q++) {
            if (q == p) continue;
            int ambas = 0;
            for (int u = 0; u < nu; u++) if (gusta[u][p] && gusta[u][q]) ambas++;
            double co = (gustaA[p] == 0 || gustaA[q] == 0) ? 0 : ambas / Math.sqrt((double) gustaA[p] * gustaA[q]);
            double cont = contenido.similitud(p, q);
            double puntaje = 0.6 * cont + 0.4 * co;
            String motivo = (0.4 * co > 0.6 * cont * 0.6 && ambas >= 5)
                    ? "Gustó a " + ambas + " fans de esta"
                    : "Géneros y estilo parecidos";
            lista.add(new Recomendacion(q, puntaje, motivo));
        }
        List<Recomendacion> ordenadas = OrdenRecursivo.ordenar(lista);
        return ordenadas.subList(0, Math.min(n, ordenadas.size()));
    }

    private static int[] mejores(double[] valores, int k) {
        List<Integer> idx = new ArrayList<Integer>();
        for (int i = 0; i < valores.length; i++) if (valores[i] > 0) idx.add(i);
        idx.sort((a, b) -> Double.compare(valores[b], valores[a]));
        int m = Math.min(k, idx.size());
        int[] r = new int[m];
        for (int i = 0; i < m; i++) r[i] = idx.get(i);
        return r;
    }
}
