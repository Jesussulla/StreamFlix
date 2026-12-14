package streamflix;

import streamflix.algoritmos.ArbolPerfil;
import streamflix.algoritmos.BasadoEnContenido;
import streamflix.algoritmos.FiltradoColaborativo;
import streamflix.algoritmos.Hibrido;
import streamflix.algoritmos.Popularidad;
import streamflix.algoritmos.Recomendador;
import streamflix.algoritmos.RecomendadorArbol;
import streamflix.analisis.AnalisisPatrones;
import streamflix.analisis.KMeans;
import streamflix.datos.CargadorCatalogo;
import streamflix.datos.ConjuntoDatos;
import streamflix.datos.GeneradorDatos;
import streamflix.evaluacion.Metricas;
import streamflix.evaluacion.PruebasRendimiento;
import streamflix.evaluacion.SimuladorAB;
import streamflix.evaluacion.ValidacionCruzada;
import streamflix.exportar.EscritorCsv;
import streamflix.exportar.ExportadorWeb;
import streamflix.exportar.Json;
import streamflix.modelo.Pelicula;
import streamflix.modelo.Recomendacion;
import streamflix.recursividad.CatalogoJerarquico;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

public class Main {
    public static final long SEMILLA = 42;
    public static final int USUARIOS = 600;

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.US);
        boolean rapido = args.length > 0 && args[0].equals("--rapido");
        ByteArrayOutputStream copia = new ByteArrayOutputStream();
        PrintStream consola = new PrintStream(new FileOutputStream(java.io.FileDescriptor.out), true, "UTF-8");
        System.setOut(new PrintStream(new Doble(consola, copia), true, "UTF-8"));
        long inicio = System.currentTimeMillis();

        titulo("STREAMFLIX · SISTEMA DE RECOMENDACIÓN DE PELÍCULAS");
        System.out.println("Curso: Artificial Intelligence with Machine Learning in Java (PIAD-428)");
        System.out.println("Datos ficticios generados con semilla " + SEMILLA + " (resultados reproducibles)\n");

        seccion("1. Datos");
        List<Pelicula> catalogo = CargadorCatalogo.leer("datos/peliculas.csv");
        GeneradorDatos generador = new GeneradorDatos(catalogo, SEMILLA);
        ConjuntoDatos datos = generador.generar(USUARIOS);
        EscritorCsv.usuarios(datos, "datos/usuarios.csv");
        EscritorCsv.interacciones(datos, "datos/interacciones.csv");
        Map<String, Object> patrones = AnalisisPatrones.analizar(datos);
        @SuppressWarnings("unchecked")
        Map<String, Object> res = (Map<String, Object>) patrones.get("resumen");
        System.out.printf("Películas: %d | Usuarios: %d | Visualizaciones: %d%n", catalogo.size(), USUARIOS, datos.interacciones.size());
        System.out.printf("Densidad de la matriz: %.1f %% | Con nota explícita: %.1f %% | Nota promedio: %.2f%n",
                100 * datos.densidad(), 100 * (Double) res.get("porcentajeExplicitas"), (Double) res.get("notaPromedio"));
        System.out.println("Archivos: datos/usuarios.csv, datos/interacciones.csv");

        seccion("2. Patrones y correlaciones");
        @SuppressWarnings("unchecked")
        List<Object> corr = (List<Object>) patrones.get("correlaciones");
        for (Object o : corr) {
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
            System.out.printf("  %-48s r = %6.3f (%s)%n", m.get("variables"), (Double) m.get("r"), m.get("fuerza"));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> cg = (Map<String, Object>) patrones.get("correlacionGeneros");
        System.out.println("  Géneros que se ven juntos (correlación más alta):");
        for (Object o : (Object[]) cg.get("masPositivas")) {
            Object[] p = (Object[]) o;
            System.out.printf("     %s + %s: %.2f%n", p[0], p[1], (Double) p[2]);
        }

        seccion("3. Grupos de gustos (K-Means)");
        double[][] pref = KMeans.vectoresPreferencia(datos);
        List<Map<String, Object>> codo = new ArrayList<Map<String, Object>>();
        KMeans mejorK = null;
        double mejorSil = -1;
        for (int k = 2; k <= 10; k++) {
            KMeans km = new KMeans(k, SEMILLA).entrenar(pref);
            double sil = km.silueta(pref);
            Map<String, Object> m = Json.obj();
            m.put("k", k);
            m.put("inercia", Json.r(km.inercia, 2));
            m.put("silueta", Json.r(sil, 4));
            codo.add(m);
            System.out.printf("  k = %2d  inercia = %8.2f  silueta = %.3f%n", k, km.inercia, sil);
            if (k >= 4 && sil > mejorSil) { mejorSil = sil; mejorK = km; }
        }
        String[] nombresGrupo = new String[mejorK.k];
        for (int q = 0; q < mejorK.k; q++) nombresGrupo[q] = mejorK.nombreGrupo(q);
        double pureza = pureza(mejorK.grupo, datos, mejorK.k);
        System.out.printf("  Elegido k = %d (mejor silueta con k >= 4). Pureza frente a los grupos reales: %.1f %%%n", mejorK.k, 100 * pureza);
        for (int q = 0; q < mejorK.k; q++) System.out.printf("     Grupo %d: %-32s %3d usuarios%n", q + 1, nombresGrupo[q], mejorK.tamano(q));

        seccion("4. Entrenamiento de modelos con todos los datos");
        Popularidad actual = new Popularidad();
        actual.entrenar(datos);
        System.out.println("  Sistema actual: géneros más vistos = " + String.join(", ", actual.generosTop()));
        Hibrido hibrido = new Hibrido();
        long t0 = System.nanoTime();
        hibrido.entrenar(datos);
        System.out.printf("  Híbrido entrenado en %.0f ms. Pesos: colaborativo %.1f, contenido %.1f, árbol %.1f%n",
                (System.nanoTime() - t0) / 1e6, hibrido.pesos()[0], hibrido.pesos()[1], hibrido.pesos()[2]);
        RecomendadorArbol arbol = hibrido.arbol();
        System.out.printf("  Árbol de decisión: %d nodos, %d hojas, profundidad %d%n",
                arbol.arbol().contarNodos(arbol.arbol().raiz()), arbol.arbol().contarHojas(arbol.arbol().raiz()),
                arbol.arbol().profundidad(arbol.arbol().raiz()));
        System.out.println("  Importancia de cada característica:");
        double[] imp = arbol.arbol().importancias();
        Integer[] orden = ordenar(imp);
        for (Integer i : orden) {
            if (imp[i] < 0.001) continue;
            System.out.printf("     %-26s %5.1f %%  %s%n", RecomendadorArbol.ATRIBUTOS[i], 100 * imp[i], barra(imp[i]));
        }
        System.out.println("\n  Primeros niveles del árbol:");
        String[] lineas = arbol.arbol().imprimir().split("\n");
        for (int i = 0; i < Math.min(18, lineas.length); i++) System.out.println("    " + lineas[i]);
        if (lineas.length > 18) System.out.println("    ...");

        ArbolPerfil arbolPerfil = new ArbolPerfil();
        List<Integer> todos = new ArrayList<Integer>();
        for (int u = 0; u < USUARIOS; u++) todos.add(u);
        arbolPerfil.entrenar(datos, mejorK.grupo, nombresGrupo, todos);

        seccion("5. Validación cruzada (5 particiones)");
        List<Supplier<Recomendador>> fabricas = new ArrayList<Supplier<Recomendador>>();
        fabricas.add(Popularidad::new);
        fabricas.add(FiltradoColaborativo::new);
        fabricas.add(BasadoEnContenido::new);
        fabricas.add(RecomendadorArbol::new);
        fabricas.add(Hibrido::new);
        ValidacionCruzada cv = new ValidacionCruzada(5, SEMILLA);
        List<ValidacionCruzada.Resultado> resultados = cv.evaluar(datos, fabricas);
        System.out.println();
        System.out.printf("  %-30s %7s %7s %8s %8s %8s %9s %7s%n", "Modelo", "RMSE", "MAE", "Prec@10", "Rec@10", "NDCG@10", "Cobertura", "F1");
        for (ValidacionCruzada.Resultado r : resultados) {
            System.out.printf("  %-30s %7.3f %7.3f %7.1f%% %7.1f%% %8.3f %8.0f%% %6.1f%%%n", r.modelo,
                    Metricas.media(r.rmse), Metricas.media(r.mae), 100 * Metricas.media(r.precision),
                    100 * Metricas.media(r.recall), Metricas.media(r.ndcg), 100 * Metricas.media(r.cobertura), 100 * Metricas.media(r.f1));
        }
        ValidacionCruzada.ResultadoFrio frio = cv.evaluarArranqueEnFrio(datos, mejorK.grupo, nombresGrupo);
        System.out.printf("%n  Usuarios nuevos (árbol de perfil): acierta el grupo %.1f %% (azar informado: %.1f %%)%n",
                100 * Metricas.media(frio.exactitudGrupo), 100 * frio.mayoritaria);
        System.out.printf("  Precisión@10 para usuarios nuevos: árbol %.1f %% vs. sistema actual %.1f %%%n",
                100 * Metricas.media(frio.precisionArbol), 100 * Metricas.media(frio.precisionPopular));

        seccion("6. Comparación con el sistema actual (prueba A/B simulada)");
        SimuladorAB ab = new SimuladorAB(generador, 30, SEMILLA);
        List<SimuladorAB.Resultado> abRes = new ArrayList<SimuladorAB.Resultado>();
        abRes.add(ab.simular(actual, datos, "Sistema actual"));
        FiltradoColaborativo soloCf = hibrido.colaborativo();
        abRes.add(ab.simular(soloCf, datos, "Solo colaborativo"));
        abRes.add(ab.simular(hibrido.contenido(), datos, "Solo contenido"));
        abRes.add(ab.simular(hibrido, datos, "Híbrido propuesto"));
        System.out.printf("  %-20s %10s %12s %12s %12s %10s%n", "Sistema", "Reproduce", "Min/sesión", "Satisfacción", "Satisfechos", "Horas/mes");
        for (SimuladorAB.Resultado r : abRes) {
            System.out.printf("  %-20s %9.1f%% %12.1f %12.2f %11.1f%% %10.1f%n", r.sistema, 100 * r.tasaReproduccion,
                    r.minutosPorSesion, r.satisfaccion, 100 * r.usuariosSatisfechos, r.horasMes);
        }
        SimuladorAB.Resultado a = abRes.get(0), b = abRes.get(abRes.size() - 1);
        System.out.printf("  Mejora del híbrido: +%.0f %% tiempo de visualización, +%.0f %% satisfacción media%n",
                100 * (b.minutosPorSesion / a.minutosPorSesion - 1), 100 * (b.satisfaccion / a.satisfaccion - 1));

        seccion("7. Recursividad");
        CatalogoJerarquico cat = new CatalogoJerarquico(catalogo);
        System.out.printf("  Catálogo como árbol: %d películas, profundidad %d%n", cat.contar(cat.raiz()), cat.profundidad(cat.raiz()));
        System.out.println("  Ruta de 'Paradoja': " + cat.buscar(cat.raiz(), "Paradoja", ""));
        List<Pelicula> buenasTerror = new ArrayList<Pelicula>();
        cat.recolectar(cat.raiz().hijos.get("Terror"), p -> p.notaCritica >= 7, buenasTerror);
        System.out.println("  Terror con nota de crítica >= 7 (búsqueda recursiva): " + buenasTerror);
        StringBuilder arbolCat = new StringBuilder();
        cat.imprimir(cat.raiz(), 1, arbolCat);
        String[] lc = arbolCat.toString().split("\n");
        for (int i = 0; i < Math.min(8, lc.length); i++) System.out.println("  " + lc[i]);
        System.out.println("    ...");

        seccion("8. Pruebas de rendimiento");
        List<Map<String, Object>> rendModelos = new ArrayList<Map<String, Object>>();
        for (Supplier<Recomendador> f : fabricas) {
            Map<String, Object> m = PruebasRendimiento.medirModelo(f.get(), datos);
            rendModelos.add(m);
            System.out.printf("  %-30s entrena %8.1f ms | responde %6.3f ms | %6d recomendaciones/s%n",
                    m.get("modelo"), (Double) m.get("entrenamientoMs"), (Double) m.get("latenciaMs"), (Long) m.get("recomendacionesPorSegundo"));
        }
        List<Map<String, Object>> escala = new ArrayList<Map<String, Object>>();
        if (!rapido) {
            System.out.println("  Escalabilidad:");
            escala = PruebasRendimiento.escalabilidad(catalogo, new int[]{300, 600, 1200, 2400});
        }
        List<Map<String, Object>> ordenes = PruebasRendimiento.ordenamiento(new int[]{1000, 5000, 20000});
        for (Map<String, Object> m : ordenes) {
            System.out.printf("  Ordenar %6d puntajes: merge sort recursivo %7.2f ms | selección iterativa %8.2f ms%n",
                    (Integer) m.get("n"), (Double) m.get("mergeSortRecursivoMs"), (Double) m.get("seleccionIterativaMs"));
        }
        Map<String, Object> rendArbol = PruebasRendimiento.arbol(arbol, datos);
        System.out.printf("  Árbol: %.2f µs por predicción (recorrido recursivo)%n", (Double) rendArbol.get("microsegundosPorPrediccion"));
        Map<String, Object> memo = PruebasRendimiento.memorizacion(hibrido.contenido().matrizSimilitud());
        System.out.printf("  Explorar similares (profundidad 4): %s llamadas con memoria vs %s sin memoria%n",
                memo.get("llamadasConMemo"), memo.get("llamadasSinMemo"));
        double memoria = PruebasRendimiento.memoriaUsadaMb();
        System.out.printf("  Memoria usada por la JVM: %.0f MB%n", memoria);

        seccion("9. Ejemplo de recomendación");
        int ejemplo = 6;
        System.out.println("  Usuario " + datos.usuarios.get(ejemplo).id + " · " + datos.usuarios.get(ejemplo).nombre
                + " · " + datos.usuarios.get(ejemplo).edad + " años · grupo: " + nombresGrupo[mejorK.grupo[ejemplo]]);
        List<Recomendacion> recs = hibrido.recomendar(ejemplo, 5);
        for (Recomendacion r : recs) {
            System.out.printf("   %.2f ★  %-30s %s%n", r.puntaje, datos.peliculas.get(r.pelicula).titulo, r.motivo);
        }
        System.out.println("  Camino en el árbol para la primera:");
        for (String paso : arbol.explicar(ejemplo, recs.get(0).pelicula)) System.out.println("     " + paso);

        seccion("10. Exportación");
        ExportadorWeb exp = new ExportadorWeb(datos, generador, actual, hibrido, arbolPerfil, mejorK, nombresGrupo);
        exp.agregar("patrones", patrones);
        exp.agregar("kmeans", exp.kmeans(codo, pureza));
        exp.agregar("validacion", exp.validacion(resultados, frio));
        exp.agregar("ab", exp.ab(abRes));
        Map<String, Object> rend = Json.obj();
        rend.put("modelos", rendModelos);
        rend.put("escalabilidad", escala);
        rend.put("ordenamiento", ordenes);
        rend.put("arbol", rendArbol);
        rend.put("memorizacion", memo);
        rend.put("memoriaMb", Json.r(memoria, 1));
        exp.agregar("rendimiento", rend);
        StringBuilder catJson = new StringBuilder();
        cat.json(cat.raiz(), catJson);
        exp.agregar("catalogoArbol", new Json.Crudo(catJson.toString()));
        exp.escribir("web/data/datos.js");
        exp.escribirCsv("resultados", resultados, abRes, codo, rendModelos, escala, ordenes);
        System.out.println("  web/data/datos.js y carpeta resultados/ actualizados");
        System.out.printf("%nTiempo total: %.1f s%n", (System.currentTimeMillis() - inicio) / 1000.0);

        File f = new File("resultados/reporte_consola.txt");
        f.getParentFile().mkdirs();
        FileOutputStream fo = new FileOutputStream(f);
        fo.write(copia.toByteArray());
        fo.close();
    }

    static double pureza(int[] grupo, ConjuntoDatos d, int k) {
        int aciertos = 0;
        for (int q = 0; q < k; q++) {
            int[] c = new int[GeneradorDatos.GRUPOS.length];
            for (int u = 0; u < grupo.length; u++) if (grupo[u] == q) c[d.usuarios.get(u).grupoReal]++;
            int max = 0;
            for (int x : c) max = Math.max(max, x);
            aciertos += max;
        }
        return aciertos / (double) grupo.length;
    }

    static Integer[] ordenar(final double[] v) {
        Integer[] idx = new Integer[v.length];
        for (int i = 0; i < v.length; i++) idx[i] = i;
        Arrays.sort(idx, (x, y) -> Double.compare(v[y], v[x]));
        return idx;
    }

    static String barra(double v) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < (int) Math.round(v * 40); i++) sb.append('█');
        return sb.toString();
    }

    static void titulo(String t) {
        String linea = repetir("═", t.length() + 4);
        System.out.println(linea);
        System.out.println("  " + t);
        System.out.println(linea);
    }

    static void seccion(String t) {
        System.out.println();
        System.out.println(t);
        System.out.println(repetir("─", t.length()));
    }

    static String repetir(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }

    static class Doble extends OutputStream {
        private final OutputStream a, b;
        Doble(OutputStream a, OutputStream b) { this.a = a; this.b = b; }
        @Override public void write(int x) throws java.io.IOException { a.write(x); b.write(x); }
        @Override public void write(byte[] buf, int off, int len) throws java.io.IOException { a.write(buf, off, len); b.write(buf, off, len); }
        @Override public void flush() throws java.io.IOException { a.flush(); b.flush(); }
    }
}
