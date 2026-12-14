package streamflix.modelo;

import java.util.Arrays;
import java.util.List;

public class Pelicula {
    public static final String[] GENEROS = {
        "Acción", "Aventura", "Comedia", "Drama", "Romance", "Terror",
        "Suspenso", "Ciencia ficción", "Fantasía", "Animación", "Documental", "Crimen"
    };

    public final int indice;
    public final String id;
    public final String titulo;
    public final int anio;
    public final int duracion;
    public final String[] generos;
    public final String director;
    public final String pais;
    public final String clasificacion;
    public final double notaCritica;
    public final String sinopsis;

    public Pelicula(int indice, String id, String titulo, int anio, int duracion, String[] generos,
                    String director, String pais, String clasificacion, double notaCritica, String sinopsis) {
        this.indice = indice;
        this.id = id;
        this.titulo = titulo;
        this.anio = anio;
        this.duracion = duracion;
        this.generos = generos;
        this.director = director;
        this.pais = pais;
        this.clasificacion = clasificacion;
        this.notaCritica = notaCritica;
        this.sinopsis = sinopsis;
    }

    public String generoPrincipal() {
        return generos[0];
    }

    public boolean tieneGenero(String g) {
        for (String x : generos) if (x.equals(g)) return true;
        return false;
    }

    public double[] vectorGeneros() {
        double[] v = new double[GENEROS.length];
        List<String> lista = Arrays.asList(generos);
        for (int i = 0; i < GENEROS.length; i++) v[i] = lista.contains(GENEROS[i]) ? 1 : 0;
        return v;
    }

    public static int indiceGenero(String g) {
        for (int i = 0; i < GENEROS.length; i++) if (GENEROS[i].equals(g)) return i;
        return -1;
    }

    public String decada() {
        return (anio / 10 * 10) + "s";
    }

    @Override
    public String toString() {
        return titulo + " (" + anio + ")";
    }
}
