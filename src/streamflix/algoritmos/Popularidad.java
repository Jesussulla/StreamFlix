package streamflix.algoritmos;

import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Pelicula;

public class Popularidad extends Recomendador {
    private double[] ranking;
    private boolean[] generoTop;
    private String[] topGeneros = new String[3];

    @Override
    public String nombre() {
        return "Sistema actual (popularidad)";
    }

    @Override
    public void entrenar(ConjuntoDatos d) {
        this.datos = d;
        int[] vistasGenero = new int[Pelicula.GENEROS.length];
        for (Pelicula p : d.peliculas) {
            for (String g : p.generos) vistasGenero[Pelicula.indiceGenero(g)] += d.vistasPelicula[p.indice];
        }
        generoTop = new boolean[Pelicula.GENEROS.length];
        for (int k = 0; k < 3; k++) {
            int mejor = -1;
            for (int g = 0; g < vistasGenero.length; g++) {
                if (!generoTop[g] && (mejor < 0 || vistasGenero[g] > vistasGenero[mejor])) mejor = g;
            }
            generoTop[mejor] = true;
            topGeneros[k] = Pelicula.GENEROS[mejor];
        }
        int max = 1;
        for (int v : d.vistasPelicula) max = Math.max(max, v);
        ranking = new double[d.numPeliculas()];
        for (Pelicula p : d.peliculas) {
            double pop = Math.log(1 + d.vistasPelicula[p.indice]) / Math.log(1 + max);
            double bono = generoTop[Pelicula.indiceGenero(p.generoPrincipal())] ? 1.0 : 0.0;
            ranking[p.indice] = bono + 0.6 * pop + 0.4 * (d.mediaPelicula[p.indice] - 1) / 4;
        }
    }

    @Override
    public double predecir(int u, int p) {
        return limitar(datos.mediaPelicula[p]);
    }

    @Override
    public double puntaje(int u, int p) {
        return ranking[p];
    }

    @Override
    public String motivo(int u, int p) {
        return "Popular en " + datos.peliculas.get(p).generoPrincipal();
    }

    public String[] generosTop() {
        return topGeneros;
    }
}
