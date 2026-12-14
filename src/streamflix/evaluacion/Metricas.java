package streamflix.evaluacion;

import streamflix.modelo.Recomendacion;

import java.util.List;
import java.util.Set;

public final class Metricas {
    private Metricas() { }

    public static double precision(List<Recomendacion> recs, Set<Integer> relevantes, int k) {
        int aciertos = 0, n = Math.min(k, recs.size());
        for (int i = 0; i < n; i++) if (relevantes.contains(recs.get(i).pelicula)) aciertos++;
        return n == 0 ? 0 : aciertos / (double) k;
    }

    public static double recall(List<Recomendacion> recs, Set<Integer> relevantes, int k) {
        if (relevantes.isEmpty()) return 0;
        int aciertos = 0, n = Math.min(k, recs.size());
        for (int i = 0; i < n; i++) if (relevantes.contains(recs.get(i).pelicula)) aciertos++;
        return aciertos / (double) relevantes.size();
    }

    public static double ndcg(List<Recomendacion> recs, Set<Integer> relevantes, int k) {
        double dcg = 0, idcg = 0;
        int n = Math.min(k, recs.size());
        for (int i = 0; i < n; i++) {
            if (relevantes.contains(recs.get(i).pelicula)) dcg += 1 / log2(i + 2);
        }
        for (int i = 0; i < Math.min(k, relevantes.size()); i++) idcg += 1 / log2(i + 2);
        return idcg == 0 ? 0 : dcg / idcg;
    }

    public static double acierto(List<Recomendacion> recs, Set<Integer> relevantes, int k) {
        int n = Math.min(k, recs.size());
        for (int i = 0; i < n; i++) if (relevantes.contains(recs.get(i).pelicula)) return 1;
        return 0;
    }

    public static double diversidad(List<Recomendacion> recs, double[][] similitud) {
        double s = 0;
        int pares = 0;
        for (int i = 0; i < recs.size(); i++) {
            for (int j = i + 1; j < recs.size(); j++) {
                s += similitud[recs.get(i).pelicula][recs.get(j).pelicula];
                pares++;
            }
        }
        return pares == 0 ? 0 : 1 - s / pares;
    }

    public static double media(double[] v) {
        double s = 0;
        for (double x : v) s += x;
        return v.length == 0 ? 0 : s / v.length;
    }

    public static double desviacion(double[] v) {
        double m = media(v), s = 0;
        for (double x : v) s += (x - m) * (x - m);
        return v.length < 2 ? 0 : Math.sqrt(s / (v.length - 1));
    }

    private static double log2(double x) {
        return Math.log(x) / Math.log(2);
    }
}
