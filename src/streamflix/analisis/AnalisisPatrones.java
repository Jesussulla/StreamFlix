package streamflix.analisis;

import streamflix.datos.ConjuntoDatos;
import streamflix.exportar.Json;
import streamflix.modelo.Interaccion;
import streamflix.modelo.Pelicula;
import streamflix.modelo.Usuario;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public final class AnalisisPatrones {
    private AnalisisPatrones() { }

    public static final String[] RANGOS_EDAD = {"18-24", "25-34", "35-44", "45-54", "55+"};
    public static final String[] DISPOSITIVOS = {"TV", "Celular", "Laptop", "Tablet"};

    public static Map<String, Object> analizar(ConjuntoDatos d) {
        Map<String, Object> r = Json.obj();
        r.put("resumen", resumen(d));
        r.put("distribucionNotas", distribucionNotas(d));
        r.put("vistasPorHora", vistasPorHora(d));
        r.put("correlacionGeneros", correlacionGeneros(d));
        r.put("edadGenero", edadGenero(d));
        r.put("correlaciones", correlaciones(d));
        r.put("dispositivoGenero", dispositivoGenero(d));
        return r;
    }

    static Map<String, Object> resumen(ConjuntoDatos d) {
        int explicitas = 0;
        double minutos = 0, suma = 0;
        for (Interaccion in : d.interacciones) {
            if (in.tieneNotaExplicita()) { explicitas++; suma += in.nota; }
            minutos += in.minutosVistos;
        }
        Map<String, Object> m = Json.obj();
        m.put("usuarios", d.numUsuarios());
        m.put("peliculas", d.numPeliculas());
        m.put("interacciones", d.interacciones.size());
        m.put("densidad", Json.r(d.densidad(), 4));
        m.put("notasExplicitas", explicitas);
        m.put("porcentajeExplicitas", Json.r(explicitas / (double) d.interacciones.size(), 4));
        m.put("notaPromedio", Json.r(suma / explicitas, 3));
        m.put("horasVistas", Math.round(minutos / 60));
        m.put("vistasPorUsuario", Json.r(d.interacciones.size() / (double) d.numUsuarios(), 1));
        return m;
    }

    static int[] distribucionNotas(ConjuntoDatos d) {
        int[] c = new int[5];
        for (Interaccion in : d.interacciones) if (in.tieneNotaExplicita()) c[in.nota - 1]++;
        return c;
    }

    static Map<String, Object> vistasPorHora(ConjuntoDatos d) {
        String[] generos = {"Terror", "Animación", "Documental", "Romance"};
        int[] total = new int[24];
        int[][] porGenero = new int[generos.length][24];
        for (Interaccion in : d.interacciones) {
            total[in.hora]++;
            Pelicula p = d.peliculas.get(in.pelicula);
            for (int g = 0; g < generos.length; g++) if (p.tieneGenero(generos[g])) porGenero[g][in.hora]++;
        }
        Map<String, Object> m = Json.obj();
        m.put("total", total);
        Map<String, Object> pg = Json.obj();
        for (int g = 0; g < generos.length; g++) pg.put(generos[g], porGenero[g]);
        m.put("porGenero", pg);
        return m;
    }

    static Map<String, Object> correlacionGeneros(ConjuntoDatos d) {
        int g = Pelicula.GENEROS.length;
        double[][] pref = KMeans.vectoresPreferencia(d);
        double[][] corr = new double[g][g];
        for (int a = 0; a < g; a++) {
            for (int b = 0; b < g; b++) {
                double[] x = new double[pref.length], y = new double[pref.length];
                for (int u = 0; u < pref.length; u++) { x[u] = pref[u][a]; y[u] = pref[u][b]; }
                corr[a][b] = Json.r(pearson(x, y), 3);
            }
        }
        List<Object[]> pares = new ArrayList<Object[]>();
        for (int a = 0; a < g; a++) for (int b = a + 1; b < g; b++) pares.add(new Object[]{Pelicula.GENEROS[a], Pelicula.GENEROS[b], corr[a][b]});
        pares.sort((p, q) -> Double.compare((Double) q[2], (Double) p[2]));
        Map<String, Object> m = Json.obj();
        m.put("generos", Pelicula.GENEROS);
        m.put("matriz", corr);
        m.put("masPositivas", pares.subList(0, 5).toArray());
        m.put("masNegativas", pares.subList(pares.size() - 5, pares.size()).toArray());
        return m;
    }

    static Map<String, Object> edadGenero(ConjuntoDatos d) {
        int g = Pelicula.GENEROS.length;
        double[][] suma = new double[RANGOS_EDAD.length][g];
        int[][] cuenta = new int[RANGOS_EDAD.length][g];
        int[][] vistas = new int[RANGOS_EDAD.length][g];
        for (Interaccion in : d.interacciones) {
            int r = Arrays.asList(RANGOS_EDAD).indexOf(d.usuarios.get(in.usuario).rangoEdad());
            for (String gen : d.peliculas.get(in.pelicula).generos) {
                int k = Pelicula.indiceGenero(gen);
                suma[r][k] += in.notaEfectiva();
                cuenta[r][k]++;
                vistas[r][k]++;
            }
        }
        double[][] media = new double[RANGOS_EDAD.length][g];
        double[][] cuota = new double[RANGOS_EDAD.length][g];
        for (int r = 0; r < RANGOS_EDAD.length; r++) {
            int tot = 0;
            for (int k = 0; k < g; k++) tot += vistas[r][k];
            for (int k = 0; k < g; k++) {
                media[r][k] = cuenta[r][k] == 0 ? 0 : Json.r(suma[r][k] / cuenta[r][k], 2);
                cuota[r][k] = tot == 0 ? 0 : Json.r(vistas[r][k] / (double) tot, 4);
            }
        }
        Map<String, Object> m = Json.obj();
        m.put("rangos", RANGOS_EDAD);
        m.put("notaMedia", media);
        m.put("cuotaVistas", cuota);
        return m;
    }

    static List<Object> correlaciones(ConjuntoDatos d) {
        List<Object> lista = new ArrayList<Object>();
        int n = d.interacciones.size();
        double[] nota = new double[n], pct = new double[n], dur = new double[n];
        for (int i = 0; i < n; i++) {
            Interaccion in = d.interacciones.get(i);
            nota[i] = in.notaEfectiva();
            pct[i] = in.porcentajeVisto;
            dur[i] = d.peliculas.get(in.pelicula).duracion;
        }
        lista.add(par("Nota del usuario vs. porcentaje visto", pearson(nota, pct)));
        lista.add(par("Duración de la película vs. porcentaje visto", pearson(dur, pct)));

        double[] critica = new double[d.numPeliculas()], mediaP = new double[d.numPeliculas()], vistas = new double[d.numPeliculas()];
        for (Pelicula p : d.peliculas) {
            critica[p.indice] = p.notaCritica;
            mediaP[p.indice] = d.mediaPelicula[p.indice];
            vistas[p.indice] = d.vistasPelicula[p.indice];
        }
        lista.add(par("Nota de la crítica vs. nota media de usuarios", pearson(critica, mediaP)));
        lista.add(par("Cantidad de vistas vs. nota media", pearson(vistas, mediaP)));

        double[][] pref = KMeans.vectoresPreferencia(d);
        double[] edad = new double[d.numUsuarios()], doc = new double[d.numUsuarios()], ter = new double[d.numUsuarios()];
        for (Usuario u : d.usuarios) {
            edad[u.indice] = u.edad;
            doc[u.indice] = pref[u.indice][Pelicula.indiceGenero("Documental")];
            ter[u.indice] = pref[u.indice][Pelicula.indiceGenero("Terror")];
        }
        lista.add(par("Edad vs. gusto por Documental", pearson(edad, doc)));
        lista.add(par("Edad vs. gusto por Terror", pearson(edad, ter)));
        return lista;
    }

    private static Map<String, Object> par(String nombre, double r) {
        Map<String, Object> m = Json.obj();
        m.put("variables", nombre);
        m.put("r", Json.r(r, 3));
        double a = Math.abs(r);
        m.put("fuerza", a >= 0.6 ? "fuerte" : a >= 0.3 ? "moderada" : a >= 0.1 ? "débil" : "casi nula");
        return m;
    }

    static Map<String, Object> dispositivoGenero(ConjuntoDatos d) {
        int g = Pelicula.GENEROS.length;
        int[][] c = new int[DISPOSITIVOS.length][g];
        int[] tot = new int[DISPOSITIVOS.length];
        for (Interaccion in : d.interacciones) {
            int k = Arrays.asList(DISPOSITIVOS).indexOf(in.dispositivo);
            tot[k]++;
            c[k][Pelicula.indiceGenero(d.peliculas.get(in.pelicula).generoPrincipal())]++;
        }
        double[][] pct = new double[DISPOSITIVOS.length][g];
        for (int k = 0; k < DISPOSITIVOS.length; k++)
            for (int j = 0; j < g; j++) pct[k][j] = Json.r(c[k][j] / (double) Math.max(1, tot[k]), 4);
        Map<String, Object> m = Json.obj();
        m.put("dispositivos", DISPOSITIVOS);
        m.put("vistas", tot);
        m.put("porcentaje", pct);
        return m;
    }

    public static double pearson(double[] x, double[] y) {
        double mx = 0, my = 0;
        for (int i = 0; i < x.length; i++) { mx += x[i]; my += y[i]; }
        mx /= x.length;
        my /= y.length;
        double num = 0, dx = 0, dy = 0;
        for (int i = 0; i < x.length; i++) {
            num += (x[i] - mx) * (y[i] - my);
            dx += (x[i] - mx) * (x[i] - mx);
            dy += (y[i] - my) * (y[i] - my);
        }
        return dx == 0 || dy == 0 ? 0 : num / Math.sqrt(dx * dy);
    }
}
