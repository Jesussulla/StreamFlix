package streamflix.recursividad;

import streamflix.modelo.Recomendacion;

import java.util.ArrayList;
import java.util.List;

public final class OrdenRecursivo {
    private OrdenRecursivo() { }

    public static List<Recomendacion> ordenar(List<Recomendacion> lista) {
        if (lista.size() <= 1) return new ArrayList<Recomendacion>(lista);
        int mitad = lista.size() / 2;
        List<Recomendacion> izq = ordenar(lista.subList(0, mitad));
        List<Recomendacion> der = ordenar(lista.subList(mitad, lista.size()));
        return mezclar(izq, der);
    }

    private static List<Recomendacion> mezclar(List<Recomendacion> a, List<Recomendacion> b) {
        List<Recomendacion> r = new ArrayList<Recomendacion>(a.size() + b.size());
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            if (a.get(i).puntaje >= b.get(j).puntaje) r.add(a.get(i++));
            else r.add(b.get(j++));
        }
        while (i < a.size()) r.add(a.get(i++));
        while (j < b.size()) r.add(b.get(j++));
        return r;
    }

    public static List<Recomendacion> mejores(List<Recomendacion> candidatos, int n) {
        List<Recomendacion> orden = ordenar(candidatos);
        return new ArrayList<Recomendacion>(orden.subList(0, Math.min(n, orden.size())));
    }

    public static void mergeSort(double[] a, double[] tmp, int ini, int fin) {
        if (fin - ini <= 1) return;
        int mid = (ini + fin) >>> 1;
        mergeSort(a, tmp, ini, mid);
        mergeSort(a, tmp, mid, fin);
        int i = ini, j = mid, k = ini;
        while (i < mid && j < fin) tmp[k++] = a[i] >= a[j] ? a[i++] : a[j++];
        while (i < mid) tmp[k++] = a[i++];
        while (j < fin) tmp[k++] = a[j++];
        System.arraycopy(tmp, ini, a, ini, fin - ini);
    }

    public static void seleccion(double[] a) {
        for (int i = 0; i < a.length - 1; i++) {
            int max = i;
            for (int j = i + 1; j < a.length; j++) if (a[j] > a[max]) max = j;
            double t = a[i]; a[i] = a[max]; a[max] = t;
        }
    }
}
