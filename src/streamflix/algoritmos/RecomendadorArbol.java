package streamflix.algoritmos;

import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Interaccion;
import streamflix.modelo.Pelicula;
import streamflix.modelo.Usuario;

import java.util.List;

public class RecomendadorArbol extends Recomendador {
    public static final String[] ATRIBUTOS = {
        "afinidad con el género", "nota de la crítica", "popularidad", "nota media de otros",
        "edad", "duración", "año de estreno", "exigencia del usuario",
        "género principal", "clasificación", "horario", "dispositivo"
    };
    public static final String[] CLASIFICACIONES = {"APT", "+7", "+14", "+18"};
    public static final String[] HORARIOS = {"Mañana", "Tarde", "Noche", "Madrugada"};
    public static final String[] DISPOSITIVOS = {"TV", "Celular", "Laptop", "Tablet"};

    private final int profundidad;
    private final int minHoja;
    private ArbolDecision arbol;
    private int maxVistas;

    public RecomendadorArbol(int profundidad, int minHoja) {
        this.profundidad = profundidad;
        this.minHoja = minHoja;
    }

    public RecomendadorArbol() {
        this(6, 40);
    }

    @Override
    public String nombre() {
        return "Árbol de decisión";
    }

    @Override
    public void entrenar(ConjuntoDatos d) {
        this.datos = d;
        maxVistas = 1;
        for (int v : d.vistasPelicula) maxVistas = Math.max(maxVistas, v);
        List<Interaccion> filas = d.interacciones;
        double[][] x = new double[filas.size()][];
        int[] y = new int[filas.size()];
        for (int i = 0; i < filas.size(); i++) {
            Interaccion in = filas.get(i);
            x[i] = caracteristicas(in.usuario, in.pelicula);
            y[i] = in.leGusto() ? 1 : 0;
        }
        String[][] cat = new String[ATRIBUTOS.length][];
        cat[8] = Pelicula.GENEROS;
        cat[9] = CLASIFICACIONES;
        cat[10] = HORARIOS;
        cat[11] = DISPOSITIVOS;
        arbol = new ArbolDecision(ATRIBUTOS, cat, new String[]{"No recomendar", "Recomendar"}, profundidad, minHoja);
        arbol.entrenar(x, y);
    }

    public double[] caracteristicas(int u, int p) {
        Pelicula pe = datos.peliculas.get(p);
        Usuario us = datos.usuarios.get(u);
        boolean vista = datos.vio(u, p);
        double propia = vista ? datos.notas[u][p] : 0;

        double[] pref = datos.preferenciaGeneros(u, p);
        double afinidad = 0;
        for (int i = 0; i < pe.generos.length; i++) {
            afinidad += pref[Pelicula.indiceGenero(pe.generos[i])] * (i == 0 ? 1.5 : 1.0);
        }
        afinidad /= (pe.generos.length + 0.5);

        int vistas = datos.vistasPelicula[p] - (vista ? 1 : 0);
        double sumaP = datos.mediaPelicula[p] * (datos.vistasPelicula[p] + 5) - 5 * datos.mediaGlobal - propia;
        double mediaOtros = (sumaP + 5 * datos.mediaGlobal) / (vistas + 5);

        List<Interaccion> hist = datos.porUsuario.get(u);
        double sumaU = 0;
        for (Interaccion in : hist) sumaU += in.notaEfectiva();
        int nU = hist.size() - (vista ? 1 : 0);
        double mediaU = (sumaU - propia + 3 * datos.mediaGlobal) / (nU + 3);

        return new double[]{
            afinidad,
            pe.notaCritica,
            Math.log(1 + vistas) / Math.log(1 + maxVistas),
            mediaOtros,
            us.edad,
            pe.duracion,
            pe.anio,
            mediaU,
            Pelicula.indiceGenero(pe.generoPrincipal()),
            indice(CLASIFICACIONES, pe.clasificacion),
            indice(HORARIOS, us.horario),
            indice(DISPOSITIVOS, us.dispositivo)
        };
    }

    public double probabilidad(int u, int p) {
        return arbol.probabilidades(caracteristicas(u, p))[1];
    }

    @Override
    public double predecir(int u, int p) {
        return 1 + 4 * probabilidad(u, p);
    }

    @Override
    public double puntaje(int u, int p) {
        return probabilidad(u, p) + 0.01 * datos.mediaPelicula[p];
    }

    public boolean clasificar(int u, int p) {
        return arbol.predecir(caracteristicas(u, p)) == 1;
    }

    public List<String> explicar(int u, int p) {
        return arbol.camino(caracteristicas(u, p));
    }

    @Override
    public String motivo(int u, int p) {
        List<String> c = explicar(u, p);
        return "Árbol: " + c.get(0);
    }

    public ArbolDecision arbol() {
        return arbol;
    }

    static int indice(String[] arr, String v) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(v)) return i;
        return 0;
    }
}
