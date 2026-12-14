package streamflix.exportar;

import streamflix.algoritmos.ArbolPerfil;
import streamflix.algoritmos.BasadoEnContenido;
import streamflix.algoritmos.FiltradoColaborativo;
import streamflix.algoritmos.Hibrido;
import streamflix.algoritmos.Popularidad;
import streamflix.algoritmos.RecomendadorArbol;
import streamflix.analisis.KMeans;
import streamflix.datos.ConjuntoDatos;
import streamflix.datos.GeneradorDatos;
import streamflix.evaluacion.Metricas;
import streamflix.evaluacion.SimuladorAB;
import streamflix.evaluacion.ValidacionCruzada;
import streamflix.modelo.Interaccion;
import streamflix.modelo.Pelicula;
import streamflix.modelo.Recomendacion;
import streamflix.modelo.Usuario;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ExportadorWeb {
    private final ConjuntoDatos d;
    private final Popularidad actual;
    private final Hibrido hibrido;
    private final ArbolPerfil perfil;
    private final KMeans km;
    private final String[] nombresGrupo;
    private final Map<String, Object> raiz = Json.obj();

    public ExportadorWeb(ConjuntoDatos d, GeneradorDatos g, Popularidad actual, Hibrido hibrido,
                         ArbolPerfil perfil, KMeans km, String[] nombresGrupo) {
        this.d = d;
        this.actual = actual;
        this.hibrido = hibrido;
        this.perfil = perfil;
        this.km = km;
        this.nombresGrupo = nombresGrupo;
        raiz.put("generado", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        raiz.put("generos", Pelicula.GENEROS);
        raiz.put("peliculas", peliculas());
        raiz.put("usuarios", usuarios());
        raiz.put("modelo", modelo());
    }

    public void agregar(String clave, Object valor) {
        raiz.put(clave, valor);
    }

    private List<Object> peliculas() {
        List<Object> l = new ArrayList<Object>();
        for (Pelicula p : d.peliculas) {
            Map<String, Object> m = Json.obj();
            m.put("id", p.id);
            m.put("t", p.titulo);
            m.put("a", p.anio);
            m.put("d", p.duracion);
            m.put("g", p.generos);
            m.put("dir", p.director);
            m.put("pais", p.pais);
            m.put("cl", p.clasificacion);
            m.put("nc", p.notaCritica);
            m.put("s", p.sinopsis);
            m.put("v", d.vistasPelicula[p.indice]);
            m.put("m", Json.r(d.mediaPelicula[p.indice], 2));
            l.add(m);
        }
        return l;
    }

    private List<Object> usuarios() {
        FiltradoColaborativo cf = hibrido.colaborativo();
        BasadoEnContenido ct = hibrido.contenido();
        RecomendadorArbol ar = hibrido.arbol();
        List<Object> l = new ArrayList<Object>();
        for (Usuario u : d.usuarios) {
            Map<String, Object> m = Json.obj();
            m.put("id", u.id);
            m.put("n", u.nombre);
            m.put("e", u.edad);
            m.put("pais", u.pais);
            m.put("plan", u.plan);
            m.put("disp", u.dispositivo);
            m.put("hor", u.horario);
            m.put("mes", u.mesesSuscrito);
            m.put("gr", km.grupo[u.indice]);
            List<Object> vistas = new ArrayList<Object>();
            for (Interaccion in : d.porUsuario.get(u.indice)) {
                vistas.add(new Object[]{in.pelicula, Json.r(in.notaEfectiva(), 1), (int) Math.round(in.porcentajeVisto * 100), in.tieneNotaExplicita()});
            }
            m.put("v", vistas);

            Map<String, Object> r = Json.obj();
            List<Object> h = new ArrayList<Object>();
            List<Recomendacion> recH = hibrido.recomendar(u.indice, 12);
            for (Recomendacion x : recH) {
                h.add(new Object[]{x.pelicula, Json.r(x.puntaje, 2), x.motivo,
                        Json.r(cf.predecir(u.indice, x.pelicula), 2), Json.r(ct.predecir(u.indice, x.pelicula), 2),
                        Json.r(ar.probabilidad(u.indice, x.pelicula), 3)});
            }
            r.put("h", h);
            List<Object> c = new ArrayList<Object>();
            for (Recomendacion x : cf.recomendar(u.indice, 10)) {
                double[] v = cf.resumenVecinos(u.indice, x.pelicula);
                c.add(new Object[]{x.pelicula, Json.r(x.puntaje, 2), (int) v[0], Json.r(v[1], 2)});
            }
            r.put("c", c);
            List<Object> t = new ArrayList<Object>();
            for (Recomendacion x : ct.recomendar(u.indice, 10)) {
                t.add(new Object[]{x.pelicula, Json.r(x.puntaje, 2), ct.masParecidaQueLeGusto(u.indice, x.pelicula)});
            }
            r.put("t", t);
            List<Object> a = new ArrayList<Object>();
            for (Recomendacion x : ar.recomendar(u.indice, 10)) a.add(new Object[]{x.pelicula, Json.r(ar.probabilidad(u.indice, x.pelicula), 3)});
            r.put("a", a);
            List<Object> p = new ArrayList<Object>();
            for (Recomendacion x : actual.recomendar(u.indice, 10)) p.add(x.pelicula);
            r.put("p", p);
            m.put("r", r);
            if (!recH.isEmpty()) m.put("camino", ar.explicar(u.indice, recH.get(0).pelicula));

            List<Object> vec = new ArrayList<Object>();
            for (int v : cf.vecinos(u.indice, 5)) vec.add(new Object[]{v, Json.r(cf.similitud(u.indice, v), 3)});
            m.put("vec", vec);
            l.add(m);
        }
        return l;
    }

    private Map<String, Object> modelo() {
        Map<String, Object> m = Json.obj();
        double[] w = hibrido.pesos();
        m.put("pesos", w);
        List<Object> grid = new ArrayList<Object>();
        for (double[] g : hibrido.historialAjuste()) grid.add(new double[]{g[0], g[1], g[2], Json.r(g[3], 4)});
        m.put("ajustePesos", grid);
        RecomendadorArbol ar = hibrido.arbol();
        m.put("arbolAtributos", RecomendadorArbol.ATRIBUTOS);
        m.put("arbol", new Json.Crudo(ar.arbol().json()));
        m.put("importancias", redondear(ar.arbol().importancias()));
        m.put("arbolNodos", ar.arbol().contarNodos(ar.arbol().raiz()));
        m.put("arbolHojas", ar.arbol().contarHojas(ar.arbol().raiz()));
        m.put("arbolProfundidad", ar.arbol().profundidad(ar.arbol().raiz()));
        m.put("perfilAtributos", ArbolPerfil.ATRIBUTOS);
        m.put("perfilArbol", new Json.Crudo(perfil.arbol().json()));
        m.put("perfilImportancias", redondear(perfil.arbol().importancias()));
        m.put("perfilValores", new Object[]{null, null, RecomendadorArbol.HORARIOS, RecomendadorArbol.DISPOSITIVOS, ArbolPerfil.PLANES, ArbolPerfil.PAISES});
        List<Object> favoritas = new ArrayList<Object>();
        double[][] ng = perfil.notaGrupo();
        for (int q = 0; q < ng.length; q++) {
            final double[] fila = ng[q];
            Integer[] idx = new Integer[fila.length];
            for (int i = 0; i < idx.length; i++) idx[i] = i;
            java.util.Arrays.sort(idx, (x, y) -> Double.compare(fila[y], fila[x]));
            List<Object> top = new ArrayList<Object>();
            for (int i = 0; i < 15; i++) top.add(new Object[]{idx[i], Json.r(fila[idx[i]], 2)});
            favoritas.add(top);
        }
        m.put("favoritasGrupo", favoritas);
        m.put("generosTopActual", actual.generosTop());

        double[][] s = hibrido.contenido().matrizSimilitud();
        double[][] sr = new double[s.length][s.length];
        for (int i = 0; i < s.length; i++) for (int j = 0; j < s.length; j++) sr[i][j] = Json.r(s[i][j], 2);
        m.put("simContenido", sr);
        m.put("mediaGlobal", Json.r(d.mediaGlobal, 3));
        return m;
    }

    public Map<String, Object> kmeans(List<Map<String, Object>> codo, double pureza) {
        Map<String, Object> m = Json.obj();
        m.put("k", km.k);
        m.put("codo", codo);
        m.put("pureza", Json.r(pureza, 4));
        m.put("nombres", nombresGrupo);
        int[] tam = new int[km.k];
        for (int q = 0; q < km.k; q++) tam[q] = km.tamano(q);
        m.put("tamanos", tam);
        double[][] c = new double[km.k][];
        for (int q = 0; q < km.k; q++) c[q] = redondear(km.centroides[q]);
        m.put("centroides", c);
        return m;
    }

    public Map<String, Object> validacion(List<ValidacionCruzada.Resultado> res, ValidacionCruzada.ResultadoFrio frio) {
        Map<String, Object> m = Json.obj();
        List<Object> modelos = new ArrayList<Object>();
        for (ValidacionCruzada.Resultado r : res) {
            Map<String, Object> x = Json.obj();
            x.put("modelo", r.modelo);
            x.put("rmse", redondear(r.rmse));
            x.put("mae", redondear(r.mae));
            x.put("precision", redondear(r.precision));
            x.put("recall", redondear(r.recall));
            x.put("ndcg", redondear(r.ndcg));
            x.put("acierto", redondear(r.acierto));
            x.put("cobertura", redondear(r.cobertura));
            x.put("diversidad", redondear(r.diversidad));
            x.put("exactitud", redondear(r.exactitud));
            x.put("f1", redondear(r.f1));
            x.put("tiempoMs", redondear(r.tiempoMs));
            modelos.add(x);
        }
        m.put("k", 5);
        m.put("top", ValidacionCruzada.TOP);
        m.put("modelos", modelos);
        Map<String, Object> f = Json.obj();
        f.put("exactitudGrupo", redondear(frio.exactitudGrupo));
        f.put("mayoritaria", Json.r(frio.mayoritaria, 4));
        f.put("precisionArbol", redondear(frio.precisionArbol));
        f.put("precisionPopular", redondear(frio.precisionPopular));
        f.put("ndcgArbol", redondear(frio.ndcgArbol));
        f.put("ndcgPopular", redondear(frio.ndcgPopular));
        m.put("frio", f);
        return m;
    }

    public List<Object> ab(List<SimuladorAB.Resultado> res) {
        List<Object> l = new ArrayList<Object>();
        for (SimuladorAB.Resultado r : res) {
            Map<String, Object> x = Json.obj();
            x.put("sistema", r.sistema);
            x.put("reproduccion", Json.r(r.tasaReproduccion, 4));
            x.put("minutos", Json.r(r.minutosPorSesion, 2));
            x.put("satisfaccion", Json.r(r.satisfaccion, 3));
            x.put("satisfechos", Json.r(r.usuariosSatisfechos, 4));
            x.put("abandono", Json.r(r.abandono, 4));
            x.put("horasMes", Json.r(r.horasMes, 2));
            x.put("notaLista", Json.r(r.notaRealLista, 3));
            l.add(x);
        }
        return l;
    }

    public void escribir(String ruta) throws IOException {
        File f = new File(ruta);
        f.getParentFile().mkdirs();
        Writer w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8);
        try {
            w.write("// Archivo generado por streamflix.Main (Java). No editar a mano.\n");
            w.write("window.STREAMFLIX = ");
            w.write(Json.escribir(raiz));
            w.write(";\n");
        } finally {
            w.close();
        }
    }

    public void escribirCsv(String carpeta, List<ValidacionCruzada.Resultado> res, List<SimuladorAB.Resultado> ab,
                            List<Map<String, Object>> codo, List<Map<String, Object>> rend,
                            List<Map<String, Object>> escala, List<Map<String, Object>> orden) throws IOException {
        List<String> f = new ArrayList<String>();
        for (ValidacionCruzada.Resultado r : res) {
            for (int i = 0; i < r.rmse.length; i++) {
                f.add(String.format(Locale.US, "%s;%d;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f", r.modelo, i + 1, r.rmse[i], r.mae[i],
                        r.precision[i], r.recall[i], r.ndcg[i], r.cobertura[i], r.exactitud[i], r.f1[i]));
            }
        }
        EscritorCsv.escribir(carpeta + "/csv/validacion_cruzada_por_particion.csv", "modelo;particion;rmse;mae;precision_10;recall_10;ndcg_10;cobertura;exactitud;f1", f);

        f = new ArrayList<String>();
        for (ValidacionCruzada.Resultado r : res) {
            f.add(String.format(Locale.US, "%s;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f;%.1f", r.modelo,
                    Metricas.media(r.rmse), Metricas.desviacion(r.rmse), Metricas.media(r.mae), Metricas.media(r.precision),
                    Metricas.media(r.recall), Metricas.media(r.ndcg), Metricas.media(r.acierto), Metricas.media(r.cobertura),
                    Metricas.media(r.diversidad), Metricas.media(r.f1), Metricas.media(r.tiempoMs)));
        }
        EscritorCsv.escribir(carpeta + "/csv/resumen_modelos.csv", "modelo;rmse;rmse_desv;mae;precision_10;recall_10;ndcg_10;acierto_10;cobertura;diversidad;f1;entrenamiento_ms", f);

        f = new ArrayList<String>();
        for (SimuladorAB.Resultado r : ab) {
            f.add(String.format(Locale.US, "%s;%.4f;%.2f;%.3f;%.4f;%.4f;%.2f", r.sistema, r.tasaReproduccion, r.minutosPorSesion,
                    r.satisfaccion, r.usuariosSatisfechos, r.abandono, r.horasMes));
        }
        EscritorCsv.escribir(carpeta + "/csv/prueba_ab_simulada.csv", "sistema;tasa_reproduccion;minutos_por_sesion;satisfaccion;usuarios_satisfechos;abandono;horas_mes", f);

        f = new ArrayList<String>();
        for (Map<String, Object> m : codo) f.add(m.get("k") + ";" + m.get("inercia") + ";" + m.get("silueta"));
        EscritorCsv.escribir(carpeta + "/csv/kmeans_codo.csv", "k;inercia;silueta", f);

        f = new ArrayList<String>();
        for (Map<String, Object> m : rend) f.add(m.get("modelo") + ";" + m.get("entrenamientoMs") + ";" + m.get("latenciaMs") + ";" + m.get("recomendacionesPorSegundo"));
        EscritorCsv.escribir(carpeta + "/csv/rendimiento_modelos.csv", "modelo;entrenamiento_ms;latencia_ms;recomendaciones_por_segundo", f);

        f = new ArrayList<String>();
        for (Map<String, Object> m : escala) f.add(m.get("usuarios") + ";" + m.get("interacciones") + ";" + m.get("colaborativoEntrenamientoMs") + ";"
                + m.get("colaborativoLatenciaMs") + ";" + m.get("hibridoEntrenamientoMs") + ";" + m.get("hibridoLatenciaMs"));
        EscritorCsv.escribir(carpeta + "/csv/rendimiento_escalabilidad.csv", "usuarios;interacciones;cf_entrenamiento_ms;cf_latencia_ms;hibrido_entrenamiento_ms;hibrido_latencia_ms", f);

        f = new ArrayList<String>();
        for (Map<String, Object> m : orden) f.add(m.get("n") + ";" + m.get("mergeSortRecursivoMs") + ";" + m.get("seleccionIterativaMs") + ";" + m.get("arraysSortMs"));
        EscritorCsv.escribir(carpeta + "/csv/rendimiento_recursividad.csv", "n;merge_sort_recursivo_ms;seleccion_iterativa_ms;arrays_sort_ms", f);

        f = new ArrayList<String>();
        double[] imp = hibrido.arbol().arbol().importancias();
        for (int i = 0; i < imp.length; i++) f.add(RecomendadorArbol.ATRIBUTOS[i] + ";" + String.format(Locale.US, "%.4f", imp[i]));
        EscritorCsv.escribir(carpeta + "/csv/importancia_arbol.csv", "caracteristica;importancia", f);

        f = new ArrayList<String>();
        for (Usuario u : d.usuarios) {
            int pos = 1;
            for (Recomendacion r : hibrido.recomendar(u.indice, 10)) {
                f.add(u.id + ";" + pos++ + ";" + d.peliculas.get(r.pelicula).id + ";" + d.peliculas.get(r.pelicula).titulo + ";"
                        + String.format(Locale.US, "%.3f", r.puntaje) + ";" + r.motivo);
            }
        }
        EscritorCsv.escribir(carpeta + "/csv/recomendaciones_hibrido.csv", "usuario;posicion;pelicula;titulo;nota_estimada;motivo", f);

        java.io.PrintWriter w = new java.io.PrintWriter(new OutputStreamWriter(new FileOutputStream(carpeta + "/arbol_decision.txt"), StandardCharsets.UTF_8));
        w.println("ÁRBOL DE DECISIÓN: ¿recomendar la película?");
        w.println(hibrido.arbol().arbol().imprimir());
        w.println();
        w.println("ÁRBOL DE PERFIL (usuarios nuevos): ¿a qué grupo de gustos pertenece?");
        w.println(perfil.arbol().imprimir());
        w.close();
    }

    private static double[] redondear(double[] v) {
        double[] r = new double[v.length];
        for (int i = 0; i < v.length; i++) r[i] = Json.r(v[i], 4);
        return r;
    }
}
