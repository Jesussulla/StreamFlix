package streamflix.recursividad;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ExploradorSimilares {
    private final double[][] similitud;
    private final int vecinosPorNivel;
    private int llamadas;

    public ExploradorSimilares(double[][] similitud, int vecinosPorNivel) {
        this.similitud = similitud;
        this.vecinosPorNivel = vecinosPorNivel;
    }

    public Map<Integer, Double> explorar(int inicio, int profundidad, boolean usarMemo) {
        llamadas = 0;
        Map<Integer, Double> resultado = new HashMap<Integer, Double>();
        Set<Integer> camino = new HashSet<Integer>();
        camino.add(inicio);
        explorar(inicio, 1.0, profundidad, resultado, camino, usarMemo);
        resultado.remove(inicio);
        return resultado;
    }

    private void explorar(int actual, double puntaje, int restante, Map<Integer, Double> memo,
                          Set<Integer> camino, boolean usarMemo) {
        llamadas++;
        if (restante == 0) return;
        int[] vecinos = masParecidas(actual);
        for (int v : vecinos) {
            if (camino.contains(v)) continue;
            double nuevo = puntaje * similitud[actual][v];
            Double previo = memo.get(v);
            if (usarMemo && previo != null && previo >= nuevo) continue;
            if (previo == null || nuevo > previo) memo.put(v, nuevo);
            camino.add(v);
            explorar(v, nuevo, restante - 1, memo, camino, usarMemo);
            camino.remove(v);
        }
    }

    private int[] masParecidas(int p) {
        int[] mejor = new int[vecinosPorNivel];
        double[] sim = new double[vecinosPorNivel];
        java.util.Arrays.fill(mejor, -1);
        for (int q = 0; q < similitud.length; q++) {
            if (q == p) continue;
            double s = similitud[p][q];
            for (int i = 0; i < vecinosPorNivel; i++) {
                if (mejor[i] < 0 || s > sim[i]) {
                    for (int j = vecinosPorNivel - 1; j > i; j--) { mejor[j] = mejor[j - 1]; sim[j] = sim[j - 1]; }
                    mejor[i] = q;
                    sim[i] = s;
                    break;
                }
            }
        }
        return mejor;
    }

    public int llamadas() {
        return llamadas;
    }
}
