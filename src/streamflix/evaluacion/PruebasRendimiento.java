package streamflix.evaluacion;

import streamflix.algoritmos.FiltradoColaborativo;
import streamflix.algoritmos.Hibrido;
import streamflix.algoritmos.Recomendador;
import streamflix.algoritmos.RecomendadorArbol;
import streamflix.datos.ConjuntoDatos;
import streamflix.datos.GeneradorDatos;
import streamflix.exportar.Json;
import streamflix.modelo.Pelicula;
import streamflix.recursividad.ExploradorSimilares;
import streamflix.recursividad.OrdenRecursivo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class PruebasRendimiento {
    private PruebasRendimiento() { }

    public static Map<String, Object> medirModelo(Recomendador m, ConjuntoDatos d) {
        long t0 = System.nanoTime();
        m.entrenar(d);
        double entrenar = (System.nanoTime() - t0) / 1e6;
        for (int u = 0; u < Math.min(50, d.numUsuarios()); u++) m.recomendar(u, 10);
        long t1 = System.nanoTime();
        for (int u = 0; u < d.numUsuarios(); u++) m.recomendar(u, 10);
        double total = (System.nanoTime() - t1) / 1e6;
        Map<String, Object> r = Json.obj();
        r.put("modelo", m.nombre());
        r.put("entrenamientoMs", Json.r(entrenar, 1));
        r.put("latenciaMs", Json.r(total / d.numUsuarios(), 3));
        r.put("recomendacionesPorSegundo", Math.round(d.numUsuarios() / (total / 1000)));
        return r;
    }

    public static List<Map<String, Object>> escalabilidad(List<Pelicula> catalogo, int[] tamanos) {
        List<Map<String, Object>> lista = new ArrayList<Map<String, Object>>();
        for (int n : tamanos) {
            ConjuntoDatos d = new GeneradorDatos(catalogo, 1000 + n).generar(n);
            FiltradoColaborativo cf = new FiltradoColaborativo();
            Hibrido h = new Hibrido();
            h.setAjustarPesos(false);
            Map<String, Object> mc = medirModelo(cf, d);
            Map<String, Object> mh = medirModelo(h, d);
            Map<String, Object> r = Json.obj();
            r.put("usuarios", n);
            r.put("interacciones", d.interacciones.size());
            r.put("colaborativoEntrenamientoMs", mc.get("entrenamientoMs"));
            r.put("colaborativoLatenciaMs", mc.get("latenciaMs"));
            r.put("hibridoEntrenamientoMs", mh.get("entrenamientoMs"));
            r.put("hibridoLatenciaMs", mh.get("latenciaMs"));
            lista.add(r);
            System.out.printf("   %5d usuarios: híbrido entrena en %s ms y responde en %s ms%n",
                    n, mh.get("entrenamientoMs"), mh.get("latenciaMs"));
        }
        return lista;
    }

    public static List<Map<String, Object>> ordenamiento(int[] tamanos) {
        List<Map<String, Object>> lista = new ArrayList<Map<String, Object>>();
        Random rnd = new Random(3);

        double[] w = new double[2000];
        for (int i = 0; i < w.length; i++) w[i] = rnd.nextDouble();
        for (int i = 0; i < 20; i++) { OrdenRecursivo.mergeSort(w.clone(), new double[w.length], 0, w.length); OrdenRecursivo.seleccion(w.clone()); }
        for (int n : tamanos) {
            double[] base = new double[n];
            for (int i = 0; i < n; i++) base[i] = rnd.nextDouble();
            double[] a = base.clone();
            long t0 = System.nanoTime();
            OrdenRecursivo.mergeSort(a, new double[n], 0, n);
            double rec = (System.nanoTime() - t0) / 1e6;
            double[] b = base.clone();
            t0 = System.nanoTime();
            OrdenRecursivo.seleccion(b);
            double sel = (System.nanoTime() - t0) / 1e6;
            double[] c = base.clone();
            t0 = System.nanoTime();
            Arrays.sort(c);
            double java = (System.nanoTime() - t0) / 1e6;
            Map<String, Object> r = Json.obj();
            r.put("n", n);
            r.put("mergeSortRecursivoMs", Json.r(rec, 3));
            r.put("seleccionIterativaMs", Json.r(sel, 3));
            r.put("arraysSortMs", Json.r(java, 3));
            lista.add(r);
        }
        return lista;
    }

    public static Map<String, Object> arbol(RecomendadorArbol arbol, ConjuntoDatos d) {
        int veces = 0;
        long t0 = System.nanoTime();
        for (int rep = 0; rep < 3; rep++) {
            for (int u = 0; u < d.numUsuarios(); u++) {
                for (int p = 0; p < d.numPeliculas(); p += 3) { arbol.probabilidad(u, p); veces++; }
            }
        }
        double us = (System.nanoTime() - t0) / 1e3 / veces;
        Map<String, Object> r = Json.obj();
        r.put("prediccionesMedidas", veces);
        r.put("microsegundosPorPrediccion", Json.r(us, 2));
        r.put("nodos", arbol.arbol().contarNodos(arbol.arbol().raiz()));
        r.put("hojas", arbol.arbol().contarHojas(arbol.arbol().raiz()));
        r.put("profundidad", arbol.arbol().profundidad(arbol.arbol().raiz()));
        return r;
    }

    public static Map<String, Object> memorizacion(double[][] similitud) {
        ExploradorSimilares e = new ExploradorSimilares(similitud, 5);
        e.explorar(0, 4, true);
        long t0 = System.nanoTime();
        int llamadasCon = 0, llamadasSin = 0;
        for (int p = 0; p < similitud.length; p++) { e.explorar(p, 4, true); llamadasCon += e.llamadas(); }
        double con = (System.nanoTime() - t0) / 1e6;
        t0 = System.nanoTime();
        for (int p = 0; p < similitud.length; p++) { e.explorar(p, 4, false); llamadasSin += e.llamadas(); }
        double sin = (System.nanoTime() - t0) / 1e6;
        Map<String, Object> r = Json.obj();
        r.put("profundidad", 4);
        r.put("llamadasConMemo", llamadasCon / similitud.length);
        r.put("llamadasSinMemo", llamadasSin / similitud.length);
        r.put("msConMemo", Json.r(con, 2));
        r.put("msSinMemo", Json.r(sin, 2));
        return r;
    }

    public static double memoriaUsadaMb() {
        Runtime rt = Runtime.getRuntime();
        return (rt.totalMemory() - rt.freeMemory()) / (1024.0 * 1024.0);
    }
}
