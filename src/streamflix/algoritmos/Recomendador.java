package streamflix.algoritmos;

import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Recomendacion;
import streamflix.recursividad.OrdenRecursivo;

import java.util.ArrayList;
import java.util.List;

public abstract class Recomendador {
    protected ConjuntoDatos datos;

    public abstract String nombre();

    public abstract void entrenar(ConjuntoDatos datos);

    public abstract double predecir(int u, int p);

    public String motivo(int u, int p) {
        return "";
    }

    public double puntaje(int u, int p) {
        return predecir(u, p);
    }

    public List<Recomendacion> recomendar(int u, int n) {
        List<Recomendacion> candidatos = new ArrayList<Recomendacion>();
        for (int p = 0; p < datos.numPeliculas(); p++) {
            if (datos.vio(u, p)) continue;
            candidatos.add(new Recomendacion(p, puntaje(u, p), null));
        }
        List<Recomendacion> top = OrdenRecursivo.mejores(candidatos, n);
        List<Recomendacion> conMotivo = new ArrayList<Recomendacion>(top.size());
        for (Recomendacion r : top) conMotivo.add(new Recomendacion(r.pelicula, r.puntaje, motivo(u, r.pelicula)));
        return conMotivo;
    }

    protected static double limitar(double nota) {
        return Math.max(1.0, Math.min(5.0, nota));
    }
}
