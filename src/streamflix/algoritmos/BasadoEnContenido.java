package streamflix.algoritmos;

import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Interaccion;
import streamflix.modelo.Pelicula;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BasadoEnContenido extends Recomendador {
    private final int k;
    private double[][] vectores;
    private double[][] similitud;
    private List<String> nombresAtributos;

    public BasadoEnContenido(int k) {
        this.k = k;
    }

    public BasadoEnContenido() {
        this(15);
    }

    @Override
    public String nombre() {
        return "Basado en contenido";
    }

    @Override
    public void entrenar(ConjuntoDatos d) {
        this.datos = d;
        construirVectores(d.peliculas);
        int np = d.numPeliculas();
        similitud = new double[np][np];
        for (int a = 0; a < np; a++) {
            for (int b = a; b < np; b++) {
                double s = a == b ? 1 : coseno(vectores[a], vectores[b]);
                similitud[a][b] = s;
                similitud[b][a] = s;
            }
        }
    }

    private void construirVectores(List<Pelicula> peliculas) {
        Map<String, Integer> columnas = new LinkedHashMap<String, Integer>();
        for (String g : Pelicula.GENEROS) columnas.put("género:" + g, columnas.size());
        for (Pelicula p : peliculas) {
            agregar(columnas, "década:" + p.decada());
            agregar(columnas, "duración:" + bloqueDuracion(p.duracion));
            agregar(columnas, "edad:" + p.clasificacion);
            agregar(columnas, "director:" + p.director);
        }
        nombresAtributos = new ArrayList<String>(columnas.keySet());

        double[] idf = new double[Pelicula.GENEROS.length];
        for (int g = 0; g < idf.length; g++) {
            int c = 0;
            for (Pelicula p : peliculas) if (p.tieneGenero(Pelicula.GENEROS[g])) c++;
            idf[g] = Math.log((double) peliculas.size() / Math.max(1, c));
        }
        vectores = new double[peliculas.size()][columnas.size()];
        for (Pelicula p : peliculas) {
            double[] v = vectores[p.indice];
            for (int i = 0; i < p.generos.length; i++) {
                int g = Pelicula.indiceGenero(p.generos[i]);
                v[g] = idf[g] * (i == 0 ? 1.0 : 0.8);
            }
            v[columnas.get("década:" + p.decada())] = 0.35;
            v[columnas.get("duración:" + bloqueDuracion(p.duracion))] = 0.25;
            v[columnas.get("edad:" + p.clasificacion)] = 0.35;
            v[columnas.get("director:" + p.director)] = 0.45;
        }
    }

    private static void agregar(Map<String, Integer> m, String clave) {
        if (!m.containsKey(clave)) m.put(clave, m.size());
    }

    public static String bloqueDuracion(int min) {
        if (min < 95) return "corta";
        if (min <= 115) return "media";
        return "larga";
    }

    public static double coseno(double[] a, double[] b) {
        double num = 0, da = 0, db = 0;
        for (int i = 0; i < a.length; i++) {
            num += a[i] * b[i];
            da += a[i] * a[i];
            db += b[i] * b[i];
        }
        return da == 0 || db == 0 ? 0 : num / Math.sqrt(da * db);
    }

    @Override
    public double predecir(int u, int p) {
        List<Interaccion> vistas = datos.porUsuario.get(u);
        double[] mejoresSim = new double[k];
        double[] mejoresNota = new double[k];
        int lleno = 0;
        for (Interaccion in : vistas) {
            if (in.pelicula == p) continue;
            double s = similitud[p][in.pelicula];
            if (s <= 0) continue;
            if (lleno < k) {
                mejoresSim[lleno] = s;
                mejoresNota[lleno++] = in.notaEfectiva();
            } else {
                int min = 0;
                for (int i = 1; i < k; i++) if (mejoresSim[i] < mejoresSim[min]) min = i;
                if (s > mejoresSim[min]) {
                    mejoresSim[min] = s;
                    mejoresNota[min] = in.notaEfectiva();
                }
            }
        }
        double mu = datos.mediaUsuario[u];
        double num = 0, den = 0;
        for (int i = 0; i < lleno; i++) {
            double w = mejoresSim[i] * mejoresSim[i];
            num += w * (mejoresNota[i] - mu);
            den += w;
        }
        if (den == 0) return limitar(mu);
        return limitar(mu + num / (den + 0.15));
    }

    public int masParecidaQueLeGusto(int u, int p) {
        int mejor = -1;
        double sMejor = 0;
        for (Interaccion in : datos.porUsuario.get(u)) {
            if (!in.leGusto() || in.pelicula == p) continue;
            double s = similitud[p][in.pelicula];
            if (s > sMejor) {
                sMejor = s;
                mejor = in.pelicula;
            }
        }
        return mejor;
    }

    @Override
    public String motivo(int u, int p) {
        int ref = masParecidaQueLeGusto(u, p);
        if (ref < 0) return "Por sus géneros: " + String.join(", ", datos.peliculas.get(p).generos);
        return "Porque te gustó " + datos.peliculas.get(ref).titulo;
    }

    public double similitud(int a, int b) {
        return similitud[a][b];
    }

    public double[][] matrizSimilitud() {
        return similitud;
    }

    public List<String> atributos() {
        return nombresAtributos;
    }
}
