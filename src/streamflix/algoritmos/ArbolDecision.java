package streamflix.algoritmos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ArbolDecision {
    public static class Nodo {
        public int atributo = -1;
        public double umbral;
        public int categoria;
        public Nodo si, no;
        public double[] distribucion;
        public int muestras;
        public double gini;
        public int clase;

        public boolean esHoja() {
            return atributo < 0;
        }
    }

    private final String[] atributos;
    private final String[][] valoresCategoricos;
    private final String[] clases;
    private final int profundidadMax;
    private final int minMuestrasHoja;
    private Nodo raiz;
    private double[] importancia;
    private int totalEntrenamiento;

    public ArbolDecision(String[] atributos, String[][] valoresCategoricos, String[] clases,
                         int profundidadMax, int minMuestrasHoja) {
        this.atributos = atributos;
        this.valoresCategoricos = valoresCategoricos;
        this.clases = clases;
        this.profundidadMax = profundidadMax;
        this.minMuestrasHoja = minMuestrasHoja;
    }

    public void entrenar(double[][] x, int[] y) {
        totalEntrenamiento = y.length;
        importancia = new double[atributos.length];
        int[] idx = new int[y.length];
        for (int i = 0; i < idx.length; i++) idx[i] = i;
        raiz = construir(x, y, idx, 0);
        podar(raiz);
        acumularImportancia(raiz);
        double total = 0;
        for (double v : importancia) total += v;
        if (total > 0) for (int i = 0; i < importancia.length; i++) importancia[i] /= total;
    }

    private Nodo construir(double[][] x, int[] y, int[] idx, int profundidad) {
        Nodo nodo = new Nodo();
        nodo.muestras = idx.length;
        nodo.distribucion = distribucion(y, idx);
        nodo.gini = gini(nodo.distribucion);
        nodo.clase = argMax(nodo.distribucion);

        if (profundidad >= profundidadMax || idx.length < 2 * minMuestrasHoja || nodo.gini < 1e-9) {
            return nodo;
        }

        Division mejor = mejorDivision(x, y, idx);
        if (mejor == null || mejor.ganancia <= 1e-6) return nodo;

        nodo.atributo = mejor.atributo;
        nodo.umbral = mejor.umbral;
        nodo.categoria = mejor.categoria;

        int[][] partes = partir(x, idx, nodo);
        nodo.si = construir(x, y, partes[0], profundidad + 1);
        nodo.no = construir(x, y, partes[1], profundidad + 1);
        return nodo;
    }

    private static class Division {
        int atributo;
        double umbral;
        int categoria;
        double ganancia;
    }

    private Division mejorDivision(double[][] x, int[] y, int[] idx) {
        double giniPadre = gini(distribucion(y, idx));
        Division mejor = null;
        int nc = clases.length;
        for (int a = 0; a < atributos.length; a++) {
            if (valoresCategoricos[a] != null) {
                for (int c = 0; c < valoresCategoricos[a].length; c++) {
                    double[] izq = new double[nc], der = new double[nc];
                    int ni = 0, nd = 0;
                    for (int i : idx) {
                        if ((int) x[i][a] == c) { izq[y[i]]++; ni++; } else { der[y[i]]++; nd++; }
                    }
                    mejor = evaluar(mejor, giniPadre, izq, der, ni, nd, a, 0, c);
                }
            } else {
                double[] valores = new double[idx.length];
                for (int i = 0; i < idx.length; i++) valores[i] = x[idx[i]][a];
                for (double t : umbrales(valores)) {
                    double[] izq = new double[nc], der = new double[nc];
                    int ni = 0, nd = 0;
                    for (int i : idx) {
                        if (x[i][a] <= t) { izq[y[i]]++; ni++; } else { der[y[i]]++; nd++; }
                    }
                    mejor = evaluar(mejor, giniPadre, izq, der, ni, nd, a, t, 0);
                }
            }
        }
        return mejor;
    }

    private Division evaluar(Division mejor, double giniPadre, double[] izq, double[] der, int ni, int nd,
                             int a, double umbral, int cat) {
        if (ni < minMuestrasHoja || nd < minMuestrasHoja) return mejor;
        double n = ni + nd;
        double g = (ni / n) * gini(normalizar(izq, ni)) + (nd / n) * gini(normalizar(der, nd));
        double ganancia = giniPadre - g;
        if (mejor == null || ganancia > mejor.ganancia) {
            Division d = new Division();
            d.atributo = a;
            d.umbral = umbral;
            d.categoria = cat;
            d.ganancia = ganancia;
            return d;
        }
        return mejor;
    }

    private static double[] umbrales(double[] v) {
        double[] s = v.clone();
        Arrays.sort(s);
        List<Double> cortes = new ArrayList<Double>();
        int pasos = 20;
        for (int i = 1; i < pasos; i++) {
            double a = s[(int) ((long) i * (s.length - 1) / pasos)];
            double b = s[Math.min(s.length - 1, (int) ((long) i * (s.length - 1) / pasos) + 1)];
            double t = Math.round((a + b) / 2 * 1000) / 1000.0;
            if (cortes.isEmpty() || cortes.get(cortes.size() - 1) != t) cortes.add(t);
        }
        double[] r = new double[cortes.size()];
        for (int i = 0; i < r.length; i++) r[i] = cortes.get(i);
        return r;
    }

    private int[][] partir(double[][] x, int[] idx, Nodo n) {
        int[] si = new int[idx.length], no = new int[idx.length];
        int a = 0, b = 0;
        for (int i : idx) {
            if (vaASi(n, x[i])) si[a++] = i; else no[b++] = i;
        }
        return new int[][]{Arrays.copyOf(si, a), Arrays.copyOf(no, b)};
    }

    private boolean vaASi(Nodo n, double[] fila) {
        if (valoresCategoricos[n.atributo] != null) return (int) fila[n.atributo] == n.categoria;
        return fila[n.atributo] <= n.umbral;
    }

    public int podar(Nodo n) {
        if (n == null || n.esHoja()) return 0;
        int quitados = podar(n.si) + podar(n.no);
        if (n.si.esHoja() && n.no.esHoja() && n.si.clase == n.no.clase) {
            n.atributo = -1;
            n.si = null;
            n.no = null;
            quitados += 2;
        }
        return quitados;
    }

    private void acumularImportancia(Nodo n) {
        if (n == null || n.esHoja()) return;
        double bajada = n.muestras * n.gini - n.si.muestras * n.si.gini - n.no.muestras * n.no.gini;
        importancia[n.atributo] += bajada / totalEntrenamiento;
        acumularImportancia(n.si);
        acumularImportancia(n.no);
    }

    public int predecir(double[] x) {
        return hoja(raiz, x).clase;
    }

    public double[] probabilidades(double[] x) {
        return hoja(raiz, x).distribucion;
    }

    private Nodo hoja(Nodo n, double[] x) {
        if (n.esHoja()) return n;
        return hoja(vaASi(n, x) ? n.si : n.no, x);
    }

    public List<String> camino(double[] x) {
        List<String> pasos = new ArrayList<String>();
        recorrer(raiz, x, pasos);
        return pasos;
    }

    private void recorrer(Nodo n, double[] x, List<String> pasos) {
        if (n.esHoja()) {
            pasos.add(String.format(Locale.US, "Decisión: %s (%.0f %% de %d casos)",
                    clases[n.clase], 100 * n.distribucion[n.clase], n.muestras));
            return;
        }
        boolean si = vaASi(n, x);
        pasos.add(pregunta(n) + (si ? " → sí" : " → no"));
        recorrer(si ? n.si : n.no, x, pasos);
    }

    public String pregunta(Nodo n) {
        if (valoresCategoricos[n.atributo] != null) {
            return "¿" + atributos[n.atributo] + " = " + valoresCategoricos[n.atributo][n.categoria] + "?";
        }
        return String.format(Locale.US, "¿%s ≤ %s?", atributos[n.atributo], formato(n.umbral));
    }

    private static String formato(double v) {
        if (Math.abs(v - Math.round(v)) < 1e-9) return String.valueOf((long) Math.round(v));
        return String.format(Locale.US, "%.2f", v);
    }

    public int contarNodos(Nodo n) {
        if (n == null) return 0;
        return 1 + contarNodos(n.si) + contarNodos(n.no);
    }

    public int contarHojas(Nodo n) {
        if (n == null) return 0;
        if (n.esHoja()) return 1;
        return contarHojas(n.si) + contarHojas(n.no);
    }

    public int profundidad(Nodo n) {
        if (n == null || n.esHoja()) return 0;
        return 1 + Math.max(profundidad(n.si), profundidad(n.no));
    }

    public String imprimir() {
        StringBuilder sb = new StringBuilder();
        imprimir(raiz, "", sb);
        return sb.toString();
    }

    private void imprimir(Nodo n, String sangria, StringBuilder sb) {
        if (n.esHoja()) {
            sb.append(sangria).append(String.format(Locale.US, "→ %s  [%d casos, %.0f %%]%n",
                    clases[n.clase], n.muestras, 100 * n.distribucion[n.clase]));
            return;
        }
        sb.append(sangria).append(pregunta(n)).append(String.format(" (%d casos)%n", n.muestras));
        sb.append(sangria).append("  sí:\n");
        imprimir(n.si, sangria + "    ", sb);
        sb.append(sangria).append("  no:\n");
        imprimir(n.no, sangria + "    ", sb);
    }

    public String json() {
        StringBuilder sb = new StringBuilder();
        json(raiz, sb);
        return sb.toString();
    }

    private void json(Nodo n, StringBuilder sb) {
        sb.append("{\"n\":").append(n.muestras)
          .append(",\"g\":").append(String.format(Locale.US, "%.3f", n.gini))
          .append(",\"c\":").append(n.clase)
          .append(",\"d\":[");
        for (int i = 0; i < n.distribucion.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(String.format(Locale.US, "%.3f", n.distribucion[i]));
        }
        sb.append(']');
        if (!n.esHoja()) {
            sb.append(",\"q\":\"").append(pregunta(n).replace("\"", "'")).append('"');
            sb.append(",\"a\":").append(n.atributo);
            if (valoresCategoricos[n.atributo] != null) sb.append(",\"k\":").append(n.categoria);
            else sb.append(",\"u\":").append(String.format(Locale.US, "%.4f", n.umbral));
            sb.append(",\"si\":");
            json(n.si, sb);
            sb.append(",\"no\":");
            json(n.no, sb);
        }
        sb.append('}');
    }

    private double[] distribucion(int[] y, int[] idx) {
        double[] d = new double[clases.length];
        for (int i : idx) d[y[i]]++;
        return normalizar(d, idx.length);
    }

    private static double[] normalizar(double[] c, int n) {
        double[] r = new double[c.length];
        if (n == 0) return r;
        for (int i = 0; i < c.length; i++) r[i] = c[i] / n;
        return r;
    }

    private static double gini(double[] p) {
        double s = 1;
        for (double v : p) s -= v * v;
        return s;
    }

    private static int argMax(double[] v) {
        int m = 0;
        for (int i = 1; i < v.length; i++) if (v[i] > v[m]) m = i;
        return m;
    }

    public Nodo raiz() { return raiz; }
    public double[] importancias() { return importancia; }
    public String[] atributos() { return atributos; }
    public String[] clases() { return clases; }
}
