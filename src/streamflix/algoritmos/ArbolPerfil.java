package streamflix.algoritmos;

import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Interaccion;
import streamflix.modelo.Recomendacion;
import streamflix.modelo.Usuario;
import streamflix.recursividad.OrdenRecursivo;

import java.util.ArrayList;
import java.util.List;

public class ArbolPerfil {
    public static final String[] ATRIBUTOS = {"edad", "meses suscrito", "horario", "dispositivo", "plan", "país"};
    public static final String[] PLANES = {"Básico", "Estándar", "Premium"};
    public static final String[] PAISES = {"Perú", "México", "Colombia", "Chile", "Argentina", "España", "EE.UU.", "Brasil"};

    private ArbolDecision arbol;
    private double[][] notaGrupo;
    private String[] nombresGrupo;

    public void entrenar(ConjuntoDatos d, int[] grupoUsuario, String[] nombresGrupo, List<Integer> usuariosEntrenamiento) {
        this.nombresGrupo = nombresGrupo;
        double[][] x = new double[usuariosEntrenamiento.size()][];
        int[] y = new int[x.length];
        for (int i = 0; i < x.length; i++) {
            int u = usuariosEntrenamiento.get(i);
            x[i] = caracteristicas(d.usuarios.get(u));
            y[i] = grupoUsuario[u];
        }
        String[][] cat = new String[ATRIBUTOS.length][];
        cat[2] = RecomendadorArbol.HORARIOS;
        cat[3] = RecomendadorArbol.DISPOSITIVOS;
        cat[4] = PLANES;
        cat[5] = PAISES;
        arbol = new ArbolDecision(ATRIBUTOS, cat, nombresGrupo, 5, 12);
        arbol.entrenar(x, y);

        int k = nombresGrupo.length, np = d.numPeliculas();

        double[][] gusto = new double[k][np];
        int[] miembros = new int[k];
        for (int u : usuariosEntrenamiento) {
            miembros[grupoUsuario[u]]++;
            for (Interaccion in : d.porUsuario.get(u)) {
                if (in.leGusto()) gusto[grupoUsuario[u]][in.pelicula]++;
            }
        }
        notaGrupo = new double[k][np];
        for (int q = 0; q < k; q++) {
            for (int p = 0; p < np; p++) {
                notaGrupo[q][p] = gusto[q][p] / Math.max(1, miembros[q]);
            }
        }
    }

    public static double[] caracteristicas(Usuario u) {
        return new double[]{
            u.edad, u.mesesSuscrito,
            RecomendadorArbol.indice(RecomendadorArbol.HORARIOS, u.horario),
            RecomendadorArbol.indice(RecomendadorArbol.DISPOSITIVOS, u.dispositivo),
            RecomendadorArbol.indice(PLANES, u.plan),
            RecomendadorArbol.indice(PAISES, u.pais)
        };
    }

    public int predecirGrupo(Usuario u) {
        return arbol.predecir(caracteristicas(u));
    }

    public List<Recomendacion> recomendar(Usuario u, int n) {
        int q = predecirGrupo(u);
        List<Recomendacion> c = new ArrayList<Recomendacion>();
        for (int p = 0; p < notaGrupo[q].length; p++) {
            c.add(new Recomendacion(p, notaGrupo[q][p], "Favorita del grupo " + nombresGrupo[q]));
        }
        return OrdenRecursivo.mejores(c, n);
    }

    public ArbolDecision arbol() {
        return arbol;
    }

    public double[][] notaGrupo() {
        return notaGrupo;
    }
}
