package streamflix.algoritmos;

import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Interaccion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class Hibrido extends Recomendador {
    private final FiltradoColaborativo colaborativo = new FiltradoColaborativo();
    private final BasadoEnContenido contenido = new BasadoEnContenido();
    private final RecomendadorArbol arbol = new RecomendadorArbol();
    private double wC = 0.5, wT = 0.3, wA = 0.2;
    private boolean ajustarPesos = true;
    private final List<double[]> historialAjuste = new ArrayList<double[]>();

    @Override
    public String nombre() {
        return "Híbrido (propuesto)";
    }

    public void setAjustarPesos(boolean v) {
        ajustarPesos = v;
    }

    public void setPesos(double c, double t, double a) {
        wC = c;
        wT = t;
        wA = a;
    }

    @Override
    public void entrenar(ConjuntoDatos d) {
        this.datos = d;
        if (ajustarPesos) ajustar(d);
        colaborativo.entrenar(d);
        contenido.entrenar(d);
        arbol.entrenar(d);
    }

    private void ajustar(ConjuntoDatos d) {
        List<Interaccion> todas = new ArrayList<Interaccion>(d.interacciones);
        Collections.shuffle(todas, new Random(7));
        int corte = (int) (todas.size() * 0.85);
        ConjuntoDatos sub = d.conInteracciones(new ArrayList<Interaccion>(todas.subList(0, corte)));
        List<Interaccion> val = todas.subList(corte, todas.size());
        FiltradoColaborativo c = new FiltradoColaborativo();
        BasadoEnContenido t = new BasadoEnContenido();
        RecomendadorArbol a = new RecomendadorArbol();
        c.entrenar(sub);
        t.entrenar(sub);
        a.entrenar(sub);
        double[][] pred = new double[val.size()][3];
        for (int i = 0; i < val.size(); i++) {
            Interaccion in = val.get(i);
            pred[i][0] = c.predecir(in.usuario, in.pelicula);
            pred[i][1] = t.predecir(in.usuario, in.pelicula);
            pred[i][2] = a.predecir(in.usuario, in.pelicula);
        }
        double mejorError = Double.MAX_VALUE;
        historialAjuste.clear();
        for (int ic = 0; ic <= 10; ic++) {
            for (int it = 0; it <= 10 - ic; it++) {
                double pc = ic / 10.0, pt = it / 10.0, pa = (10 - ic - it) / 10.0;
                double se = 0;
                for (int i = 0; i < val.size(); i++) {
                    double p = pc * pred[i][0] + pt * pred[i][1] + pa * pred[i][2];
                    double e = p - val.get(i).notaEfectiva();
                    se += e * e;
                }
                double rmse = Math.sqrt(se / val.size());
                historialAjuste.add(new double[]{pc, pt, pa, rmse});
                if (rmse < mejorError) {
                    mejorError = rmse;
                    wC = pc;
                    wT = pt;
                    wA = pa;
                }
            }
        }
    }

    @Override
    public double predecir(int u, int p) {
        return limitar(wC * colaborativo.predecir(u, p) + wT * contenido.predecir(u, p) + wA * arbol.predecir(u, p));
    }

    @Override
    public String motivo(int u, int p) {
        double[] v = colaborativo.resumenVecinos(u, p);
        int ref = contenido.masParecidaQueLeGusto(u, p);
        if (ref >= 0 && (v[0] < 5 || contenido.similitud(p, ref) > 0.75)) {
            return "Porque te gustó " + datos.peliculas.get(ref).titulo;
        }
        return colaborativo.motivo(u, p);
    }

    public double[] pesos() {
        return new double[]{wC, wT, wA};
    }

    public List<double[]> historialAjuste() {
        return historialAjuste;
    }

    public FiltradoColaborativo colaborativo() { return colaborativo; }
    public BasadoEnContenido contenido() { return contenido; }
    public RecomendadorArbol arbol() { return arbol; }
}
