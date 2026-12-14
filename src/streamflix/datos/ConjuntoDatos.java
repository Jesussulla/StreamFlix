package streamflix.datos;

import streamflix.modelo.Interaccion;
import streamflix.modelo.Pelicula;
import streamflix.modelo.Usuario;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ConjuntoDatos {
    public final List<Pelicula> peliculas;
    public final List<Usuario> usuarios;
    public final List<Interaccion> interacciones;

    public final double[][] notas;
    public final List<List<Interaccion>> porUsuario;
    public final double[] mediaUsuario;
    public final double[] mediaPelicula;
    public final int[] vistasPelicula;
    public final double mediaGlobal;

    public ConjuntoDatos(List<Pelicula> peliculas, List<Usuario> usuarios, List<Interaccion> interacciones) {
        this.peliculas = peliculas;
        this.usuarios = usuarios;
        this.interacciones = interacciones;
        int nu = usuarios.size(), np = peliculas.size();

        notas = new double[nu][np];
        for (double[] fila : notas) Arrays.fill(fila, Double.NaN);
        porUsuario = new ArrayList<List<Interaccion>>(nu);
        for (int i = 0; i < nu; i++) porUsuario.add(new ArrayList<Interaccion>());

        double[] sumaP = new double[np];
        vistasPelicula = new int[np];
        double suma = 0;
        for (Interaccion in : interacciones) {
            double n = in.notaEfectiva();
            notas[in.usuario][in.pelicula] = n;
            porUsuario.get(in.usuario).add(in);
            sumaP[in.pelicula] += n;
            vistasPelicula[in.pelicula]++;
            suma += n;
        }
        mediaGlobal = interacciones.isEmpty() ? 3.0 : suma / interacciones.size();

        mediaUsuario = new double[nu];
        for (int u = 0; u < nu; u++) {
            List<Interaccion> l = porUsuario.get(u);
            double s = 0;
            for (Interaccion in : l) s += in.notaEfectiva();

            mediaUsuario[u] = (s + 3 * mediaGlobal) / (l.size() + 3);
        }
        mediaPelicula = new double[np];
        for (int p = 0; p < np; p++) {
            mediaPelicula[p] = (sumaP[p] + 5 * mediaGlobal) / (vistasPelicula[p] + 5);
        }
    }

    public ConjuntoDatos conInteracciones(List<Interaccion> otras) {
        return new ConjuntoDatos(peliculas, usuarios, otras);
    }

    public boolean vio(int u, int p) {
        return !Double.isNaN(notas[u][p]);
    }

    public int numUsuarios() { return usuarios.size(); }
    public int numPeliculas() { return peliculas.size(); }

    public double densidad() {
        return interacciones.size() / (double) (usuarios.size() * (long) peliculas.size());
    }

    public double[] preferenciaGeneros(int u, int excluirPelicula) {
        int g = Pelicula.GENEROS.length;
        double[] suma = new double[g];
        int[] cuenta = new int[g];
        double sumaTotal = 0;
        int n = 0;
        for (Interaccion in : porUsuario.get(u)) {
            if (in.pelicula == excluirPelicula) continue;
            double nota = in.notaEfectiva();
            sumaTotal += nota;
            n++;
            for (String gen : peliculas.get(in.pelicula).generos) {
                int k = Pelicula.indiceGenero(gen);
                suma[k] += nota;
                cuenta[k]++;
            }
        }
        double media = n == 0 ? mediaGlobal : (sumaTotal + 3 * mediaGlobal) / (n + 3);
        double[] pref = new double[g];
        for (int k = 0; k < g; k++) {
            pref[k] = (suma[k] + 2 * media) / (cuenta[k] + 2) - media;
        }
        return pref;
    }
}
