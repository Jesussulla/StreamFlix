package streamflix.algoritmos;

import streamflix.datos.ConjuntoDatos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FiltradoColaborativo extends Recomendador {
    private final int k;
    private final int minComunes;
    private double[][] similitud;
    private int[][] vecinosOrdenados;

    public FiltradoColaborativo(int k, int minComunes) {
        this.k = k;
        this.minComunes = minComunes;
    }

    public FiltradoColaborativo() {
        this(25, 3);
    }

    @Override
    public String nombre() {
        return "Filtrado colaborativo";
    }

    @Override
    public void entrenar(ConjuntoDatos d) {
        this.datos = d;
        int nu = d.numUsuarios(), np = d.numPeliculas();

        double[][] c = new double[nu][np];
        for (int u = 0; u < nu; u++) {
            for (int p = 0; p < np; p++) {
                c[u][p] = d.vio(u, p) ? d.notas[u][p] - d.mediaUsuario[u] : Double.NaN;
            }
        }
        similitud = new double[nu][nu];
        for (int a = 0; a < nu; a++) {
            for (int b = a + 1; b < nu; b++) {
                double num = 0, da = 0, db = 0;
                int comunes = 0;
                for (int p = 0; p < np; p++) {
                    double x = c[a][p], y = c[b][p];
                    if (Double.isNaN(x) || Double.isNaN(y)) continue;
                    num += x * y;
                    da += x * x;
                    db += y * y;
                    comunes++;
                }
                double s = 0;
                if (comunes >= minComunes && da > 0 && db > 0) {
                    s = num / Math.sqrt(da * db);
                    s *= comunes / (comunes + 5.0);
                }
                similitud[a][b] = s;
                similitud[b][a] = s;
            }
        }
        vecinosOrdenados = new int[nu][];
        for (int u = 0; u < nu; u++) {
            final double[] fila = similitud[u];
            Integer[] idx = new Integer[nu];
            for (int i = 0; i < nu; i++) idx[i] = i;
            Arrays.sort(idx, (x, y) -> Double.compare(fila[y], fila[x]));
            List<Integer> lista = new ArrayList<Integer>();
            for (Integer v : idx) {
                if (v == u || fila[v] <= 0) continue;
                lista.add(v);
                if (lista.size() >= 120) break;
            }
            vecinosOrdenados[u] = new int[lista.size()];
            for (int i = 0; i < lista.size(); i++) vecinosOrdenados[u][i] = lista.get(i);
        }
    }

    @Override
    public double predecir(int u, int p) {
        double num = 0, den = 0;
        int usados = 0;
        for (int v : vecinosOrdenados[u]) {
            if (!datos.vio(v, p)) continue;
            double s = similitud[u][v];
            num += s * (datos.notas[v][p] - datos.mediaUsuario[v]);
            den += Math.abs(s);
            if (++usados >= k) break;
        }
        if (den == 0) {
            return limitar(datos.mediaUsuario[u] + 0.5 * (datos.mediaPelicula[p] - datos.mediaGlobal));
        }
        return limitar(datos.mediaUsuario[u] + num / den);
    }

    public double[] resumenVecinos(int u, int p) {
        double suma = 0;
        int n = 0;
        for (int v : vecinosOrdenados[u]) {
            if (!datos.vio(v, p)) continue;
            suma += datos.notas[v][p];
            if (++n >= k) break;
        }
        return new double[]{n, n == 0 ? 0 : suma / n};
    }

    @Override
    public String motivo(int u, int p) {
        double[] r = resumenVecinos(u, p);
        if (r[0] == 0) return "Recomendada por su buena nota general";
        return String.format(java.util.Locale.US, "%d usuarios con gustos como los tuyos le dieron %.1f de 5", (int) r[0], r[1]);
    }

    public double similitud(int a, int b) {
        return similitud[a][b];
    }

    public int[] vecinos(int u, int cuantos) {
        return Arrays.copyOf(vecinosOrdenados[u], Math.min(cuantos, vecinosOrdenados[u].length));
    }
}
