package streamflix.analisis;

import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Pelicula;

import java.util.Random;

public class KMeans {
    public final int k;
    public double[][] centroides;
    public int[] grupo;
    public double inercia;
    private final long semilla;

    public KMeans(int k, long semilla) {
        this.k = k;
        this.semilla = semilla;
    }

    public static double[][] vectoresPreferencia(ConjuntoDatos d) {
        double[][] x = new double[d.numUsuarios()][];
        for (int u = 0; u < x.length; u++) x[u] = d.preferenciaGeneros(u, -1);
        return x;
    }

    public KMeans entrenar(double[][] x) {
        Random rnd = new Random(semilla);
        double mejor = Double.MAX_VALUE;
        for (int intento = 0; intento < 6; intento++) {
            double[][] c = iniciarPlusPlus(x, rnd);
            int[] g = new int[x.length];
            for (int it = 0; it < 100; it++) {
                boolean cambio = false;
                for (int i = 0; i < x.length; i++) {
                    int m = masCercano(x[i], c);
                    if (m != g[i] || it == 0) { cambio = cambio || m != g[i]; g[i] = m; }
                }
                double[][] nuevo = new double[k][x[0].length];
                int[] cuenta = new int[k];
                for (int i = 0; i < x.length; i++) {
                    cuenta[g[i]]++;
                    for (int j = 0; j < x[i].length; j++) nuevo[g[i]][j] += x[i][j];
                }
                for (int q = 0; q < k; q++) {
                    if (cuenta[q] == 0) { nuevo[q] = x[rnd.nextInt(x.length)].clone(); continue; }
                    for (int j = 0; j < nuevo[q].length; j++) nuevo[q][j] /= cuenta[q];
                }
                c = nuevo;
                if (!cambio && it > 0) break;
            }
            double in = 0;
            for (int i = 0; i < x.length; i++) in += dist2(x[i], c[g[i]]);
            if (in < mejor) {
                mejor = in;
                centroides = c;
                grupo = g.clone();
            }
        }
        inercia = mejor;
        return this;
    }

    private double[][] iniciarPlusPlus(double[][] x, Random rnd) {
        double[][] c = new double[k][];
        c[0] = x[rnd.nextInt(x.length)].clone();
        double[] d = new double[x.length];
        for (int q = 1; q < k; q++) {
            double total = 0;
            for (int i = 0; i < x.length; i++) {
                double m = Double.MAX_VALUE;
                for (int r = 0; r < q; r++) m = Math.min(m, dist2(x[i], c[r]));
                d[i] = m;
                total += m;
            }
            double t = rnd.nextDouble() * total;
            int elegido = x.length - 1;
            for (int i = 0; i < x.length; i++) {
                t -= d[i];
                if (t <= 0) { elegido = i; break; }
            }
            c[q] = x[elegido].clone();
        }
        return c;
    }

    public int masCercano(double[] v, double[][] c) {
        int m = 0;
        double best = Double.MAX_VALUE;
        for (int q = 0; q < c.length; q++) {
            double dd = dist2(v, c[q]);
            if (dd < best) { best = dd; m = q; }
        }
        return m;
    }

    public static double dist2(double[] a, double[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) s += (a[i] - b[i]) * (a[i] - b[i]);
        return s;
    }

    public double silueta(double[][] x) {
        double total = 0;
        for (int i = 0; i < x.length; i++) {
            double[] suma = new double[k];
            int[] cuenta = new int[k];
            for (int j = 0; j < x.length; j++) {
                if (i == j) continue;
                suma[grupo[j]] += Math.sqrt(dist2(x[i], x[j]));
                cuenta[grupo[j]]++;
            }
            double a = cuenta[grupo[i]] == 0 ? 0 : suma[grupo[i]] / cuenta[grupo[i]];
            double b = Double.MAX_VALUE;
            for (int q = 0; q < k; q++) if (q != grupo[i] && cuenta[q] > 0) b = Math.min(b, suma[q] / cuenta[q]);
            total += (b - a) / Math.max(a, b);
        }
        return total / x.length;
    }

    public String nombreGrupo(int q) {
        int a = -1, b = -1;
        double[] c = centroides[q];
        for (int g = 0; g < c.length; g++) {
            if (a < 0 || c[g] > c[a]) { b = a; a = g; }
            else if (b < 0 || c[g] > c[b]) b = g;
        }
        return Pelicula.GENEROS[a] + " y " + Pelicula.GENEROS[b];
    }

    public int tamano(int q) {
        int n = 0;
        for (int g : grupo) if (g == q) n++;
        return n;
    }
}
