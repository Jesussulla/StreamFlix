package streamflix.evaluacion;

import streamflix.algoritmos.ArbolPerfil;
import streamflix.algoritmos.BasadoEnContenido;
import streamflix.algoritmos.Popularidad;
import streamflix.algoritmos.Recomendador;
import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Interaccion;
import streamflix.modelo.Recomendacion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;

public class ValidacionCruzada {
    public static final int TOP = 10;

    public static class Resultado {
        public final String modelo;
        public final double[] rmse, mae, precision, recall, ndcg, acierto, cobertura, diversidad;
        public final double[] exactitud, precisionClase, recallClase, f1;
        public final double[] tiempoMs;

        Resultado(String modelo, int k) {
            this.modelo = modelo;
            rmse = new double[k]; mae = new double[k]; precision = new double[k]; recall = new double[k];
            ndcg = new double[k]; acierto = new double[k]; cobertura = new double[k]; diversidad = new double[k];
            exactitud = new double[k]; precisionClase = new double[k]; recallClase = new double[k]; f1 = new double[k];
            tiempoMs = new double[k];
        }
    }

    private final int k;
    private final long semilla;

    public ValidacionCruzada(int k, long semilla) {
        this.k = k;
        this.semilla = semilla;
    }

    public List<Resultado> evaluar(ConjuntoDatos d, List<Supplier<Recomendador>> fabricas) {
        List<Interaccion> todas = new ArrayList<Interaccion>(d.interacciones);
        Collections.shuffle(todas, new Random(semilla));
        int[] particion = new int[todas.size()];
        for (int i = 0; i < particion.length; i++) particion[i] = i % k;

        List<Resultado> resultados = new ArrayList<Resultado>();
        for (Supplier<Recomendador> f : fabricas) resultados.add(new Resultado(f.get().nombre(), k));

        BasadoEnContenido refDiversidad = new BasadoEnContenido();
        refDiversidad.entrenar(d);
        double[][] simContenido = refDiversidad.matrizSimilitud();

        for (int vuelta = 0; vuelta < k; vuelta++) {
            List<Interaccion> entrenamiento = new ArrayList<Interaccion>();
            List<Interaccion> prueba = new ArrayList<Interaccion>();
            for (int i = 0; i < todas.size(); i++) {
                if (particion[i] == vuelta) prueba.add(todas.get(i)); else entrenamiento.add(todas.get(i));
            }
            ConjuntoDatos train = d.conInteracciones(entrenamiento);

            List<Set<Integer>> relevantes = new ArrayList<Set<Integer>>();
            for (int u = 0; u < d.numUsuarios(); u++) relevantes.add(new HashSet<Integer>());
            for (Interaccion in : prueba) if (in.leGusto()) relevantes.get(in.usuario).add(in.pelicula);

            for (int m = 0; m < fabricas.size(); m++) {
                Recomendador modelo = fabricas.get(m).get();
                Resultado r = resultados.get(m);
                long t0 = System.nanoTime();
                modelo.entrenar(train);
                r.tiempoMs[vuelta] = (System.nanoTime() - t0) / 1e6;

                double se = 0, ae = 0;
                int tp = 0, fp = 0, fn = 0, tn = 0;
                for (Interaccion in : prueba) {
                    double p = modelo.predecir(in.usuario, in.pelicula);
                    double e = p - in.notaEfectiva();
                    se += e * e;
                    ae += Math.abs(e);
                    boolean predice = p >= 3.5;
                    boolean real = in.leGusto();
                    if (predice && real) tp++; else if (predice) fp++; else if (real) fn++; else tn++;
                }
                r.rmse[vuelta] = Math.sqrt(se / prueba.size());
                r.mae[vuelta] = ae / prueba.size();
                r.exactitud[vuelta] = (tp + tn) / (double) prueba.size();
                r.precisionClase[vuelta] = tp + fp == 0 ? 0 : tp / (double) (tp + fp);
                r.recallClase[vuelta] = tp + fn == 0 ? 0 : tp / (double) (tp + fn);
                r.f1[vuelta] = r.precisionClase[vuelta] + r.recallClase[vuelta] == 0 ? 0
                        : 2 * r.precisionClase[vuelta] * r.recallClase[vuelta] / (r.precisionClase[vuelta] + r.recallClase[vuelta]);

                double sp = 0, sr = 0, sn = 0, sa = 0, sd = 0;
                int usuarios = 0;
                Set<Integer> recomendadas = new HashSet<Integer>();
                for (int u = 0; u < d.numUsuarios(); u++) {
                    if (relevantes.get(u).isEmpty()) continue;
                    List<Recomendacion> recs = modelo.recomendar(u, TOP);
                    for (Recomendacion x : recs) recomendadas.add(x.pelicula);
                    sp += Metricas.precision(recs, relevantes.get(u), TOP);
                    sr += Metricas.recall(recs, relevantes.get(u), TOP);
                    sn += Metricas.ndcg(recs, relevantes.get(u), TOP);
                    sa += Metricas.acierto(recs, relevantes.get(u), TOP);
                    sd += Metricas.diversidad(recs, simContenido);
                    usuarios++;
                }
                r.precision[vuelta] = sp / usuarios;
                r.recall[vuelta] = sr / usuarios;
                r.ndcg[vuelta] = sn / usuarios;
                r.acierto[vuelta] = sa / usuarios;
                r.diversidad[vuelta] = sd / usuarios;
                r.cobertura[vuelta] = recomendadas.size() / (double) d.numPeliculas();
            }
            System.out.printf("   Vuelta %d de %d lista (%d para entrenar, %d para probar)%n",
                    vuelta + 1, k, entrenamiento.size(), prueba.size());
        }
        return resultados;
    }

    public static class ResultadoFrio {
        public double[] exactitudGrupo, precisionArbol, precisionPopular, ndcgArbol, ndcgPopular;
        public double mayoritaria;
    }

    public ResultadoFrio evaluarArranqueEnFrio(ConjuntoDatos d, int[] grupo, String[] nombres) {
        List<Integer> usuarios = new ArrayList<Integer>();
        for (int u = 0; u < d.numUsuarios(); u++) usuarios.add(u);
        Collections.shuffle(usuarios, new Random(semilla + 1));
        ResultadoFrio r = new ResultadoFrio();
        r.exactitudGrupo = new double[k]; r.precisionArbol = new double[k]; r.precisionPopular = new double[k];
        r.ndcgArbol = new double[k]; r.ndcgPopular = new double[k];
        int[] cuenta = new int[nombres.length];
        for (int g : grupo) cuenta[g]++;
        int max = 0;
        for (int c : cuenta) max = Math.max(max, c);
        r.mayoritaria = max / (double) grupo.length;

        for (int vuelta = 0; vuelta < k; vuelta++) {
            List<Integer> train = new ArrayList<Integer>(), test = new ArrayList<Integer>();
            for (int i = 0; i < usuarios.size(); i++) (i % k == vuelta ? test : train).add(usuarios.get(i));
            ArbolPerfil arbol = new ArbolPerfil();
            arbol.entrenar(d, grupo, nombres, train);

            List<Interaccion> soloTrain = new ArrayList<Interaccion>();
            Set<Integer> setTrain = new HashSet<Integer>(train);
            for (Interaccion in : d.interacciones) if (setTrain.contains(in.usuario)) soloTrain.add(in);
            Popularidad pop = new Popularidad();
            pop.entrenar(d.conInteracciones(soloTrain));

            double ok = 0, pa = 0, pp = 0, na = 0, nn = 0;
            for (int u : test) {
                if (arbol.predecirGrupo(d.usuarios.get(u)) == grupo[u]) ok++;
                Set<Integer> gusta = new HashSet<Integer>();
                for (Interaccion in : d.porUsuario.get(u)) if (in.leGusto()) gusta.add(in.pelicula);
                List<Recomendacion> ra = arbol.recomendar(d.usuarios.get(u), TOP);
                List<Recomendacion> rp = pop.recomendar(u, TOP);
                pa += Metricas.precision(ra, gusta, TOP);
                pp += Metricas.precision(rp, gusta, TOP);
                na += Metricas.ndcg(ra, gusta, TOP);
                nn += Metricas.ndcg(rp, gusta, TOP);
            }
            r.exactitudGrupo[vuelta] = ok / test.size();
            r.precisionArbol[vuelta] = pa / test.size();
            r.precisionPopular[vuelta] = pp / test.size();
            r.ndcgArbol[vuelta] = na / test.size();
            r.ndcgPopular[vuelta] = nn / test.size();
        }
        return r;
    }
}
