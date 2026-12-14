package streamflix.datos;

import streamflix.modelo.Interaccion;
import streamflix.modelo.Pelicula;
import streamflix.modelo.Usuario;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GeneradorDatos {
    public static final String[] GRUPOS = {
        "Adrenalina", "Corazón", "Miedo", "Familia", "Mundos", "Realidad", "Intriga"
    };
    private static final double[] PESO_GRUPO = {0.18, 0.17, 0.12, 0.15, 0.14, 0.10, 0.14};

    private static final double[][] GUSTO_GRUPO = {
        {1.00, 0.80, 0.15, 0.10, -0.20, 0.00, 0.40, 0.50, 0.20, -0.10, -0.20, 0.50},
        {-0.10, 0.10, 0.60, 0.85, 1.00, -0.50, 0.00, -0.20, 0.10, 0.10, 0.10, -0.10},
        {0.20, 0.00, -0.20, 0.00, -0.30, 1.00, 0.85, 0.35, 0.00, -0.40, -0.20, 0.30},
        {0.10, 0.55, 0.85, 0.00, 0.10, -0.60, -0.30, 0.20, 0.70, 1.00, 0.00, -0.30},
        {0.45, 0.60, 0.00, 0.10, -0.20, 0.10, 0.20, 1.00, 0.90, 0.10, 0.00, 0.00},
        {-0.20, 0.10, 0.00, 0.70, 0.00, -0.40, 0.10, 0.10, -0.20, -0.30, 1.00, 0.40},
        {0.30, 0.00, 0.00, 0.55, -0.10, 0.20, 0.90, 0.10, -0.20, -0.30, 0.20, 1.00}
    };
    private static final double[][] EDAD_GRUPO = {{29, 7}, {34, 10}, {25, 5}, {38, 6}, {28, 7}, {46, 11}, {40, 10}};
    private static final String[] HORARIOS = {"Mañana", "Tarde", "Noche", "Madrugada"};
    private static final double[][] HORARIO_GRUPO = {
        {.10, .25, .50, .15}, {.10, .30, .50, .10}, {.03, .12, .45, .40}, {.20, .45, .33, .02},
        {.07, .23, .45, .25}, {.30, .35, .30, .05}, {.12, .25, .48, .15}
    };
    private static final String[] DISPOSITIVOS = {"TV", "Celular", "Laptop", "Tablet"};
    private static final double[][] DISPOSITIVO_GRUPO = {
        {.45, .30, .20, .05}, {.25, .50, .15, .10}, {.20, .45, .30, .05}, {.60, .10, .05, .25},
        {.35, .20, .40, .05}, {.40, .15, .25, .20}, {.45, .20, .25, .10}
    };
    private static final String[] PLANES = {"Básico", "Estándar", "Premium"};
    private static final String[] PAISES = {"Perú", "México", "Colombia", "Chile", "Argentina", "España", "EE.UU.", "Brasil"};
    private static final double[] PESO_PAIS = {.30, .20, .12, .10, .10, .08, .05, .05};

    private static final String[] NOMBRES = {
        "Ana", "Luis", "María", "Carlos", "Lucía", "Jorge", "Valeria", "Diego", "Camila", "Andrés",
        "Sofía", "Miguel", "Daniela", "José", "Fernanda", "Pedro", "Gabriela", "Raúl", "Paola", "Héctor",
        "Rosa", "Javier", "Natalia", "Sergio", "Carmen", "Iván", "Patricia", "Óscar", "Elena", "Mario",
        "Isabel", "Renzo", "Mónica", "Kevin", "Julia", "Bruno", "Alejandra", "Franco", "Teresa", "Hugo"
    };
    private static final String[] APELLIDOS = {
        "Quispe", "Flores", "García", "Rodríguez", "Mamani", "Torres", "Vargas", "Rojas", "Castillo", "Huamán",
        "Ramos", "Chávez", "Mendoza", "Salazar", "Paredes", "Cruz", "Díaz", "Ríos", "Gutiérrez", "Herrera",
        "Medina", "Aguilar", "Ponce", "Valdivia", "Carpio", "Zegarra", "Benavides", "Lazo"
    };

    private final Random rnd;
    private final List<Pelicula> peliculas;
    private double[][] gustoUsuario;
    private double[] sesgoUsuario;
    private double[] sensibilidadCalidad;
    private double[] marketing;

    public GeneradorDatos(List<Pelicula> peliculas, long semilla) {
        this.peliculas = peliculas;
        this.rnd = new Random(semilla);
    }

    public ConjuntoDatos generar(int numUsuarios) {
        List<Usuario> usuarios = new ArrayList<Usuario>();
        gustoUsuario = new double[numUsuarios][];
        sesgoUsuario = new double[numUsuarios];
        sensibilidadCalidad = new double[numUsuarios];

        marketing = new double[peliculas.size()];
        for (Pelicula p : peliculas) {
            marketing[p.indice] = rnd.nextGaussian() * 0.6 + (p.anio >= 2022 ? 0.35 : 0);
        }

        for (int u = 0; u < numUsuarios; u++) {
            int g1 = elegir(PESO_GRUPO);
            int g2 = elegir(PESO_GRUPO);
            double[] gusto = new double[Pelicula.GENEROS.length];
            for (int k = 0; k < gusto.length; k++) {
                gusto[k] = 0.78 * GUSTO_GRUPO[g1][k] + 0.22 * GUSTO_GRUPO[g2][k] + rnd.nextGaussian() * 0.12;
            }
            gustoUsuario[u] = gusto;
            sesgoUsuario[u] = rnd.nextGaussian() * 0.35;

            int edad = (int) Math.round(EDAD_GRUPO[g1][0] + rnd.nextGaussian() * EDAD_GRUPO[g1][1]);
            edad = Math.max(18, Math.min(72, edad));
            sensibilidadCalidad[u] = 0.25 + (edad > 40 ? 0.20 : 0);

            double[] pesoPlan = g1 == 3 ? new double[]{.15, .40, .45} : g1 == 2 ? new double[]{.50, .40, .10} : new double[]{.35, .45, .20};
            String nombre = NOMBRES[rnd.nextInt(NOMBRES.length)] + " " + APELLIDOS[rnd.nextInt(APELLIDOS.length)];
            usuarios.add(new Usuario(u, String.format("U%04d", u + 1), nombre, edad,
                    PAISES[elegir(PESO_PAIS)], PLANES[elegir(pesoPlan)],
                    DISPOSITIVOS[elegir(DISPOSITIVO_GRUPO[g1])], HORARIOS[elegir(HORARIO_GRUPO[g1])],
                    1 + rnd.nextInt(60), g1));
        }

        List<Interaccion> interacciones = new ArrayList<Interaccion>();
        int np = peliculas.size();
        for (Usuario us : usuarios) {
            int u = us.indice;
            int cuantas = 14 + rnd.nextInt(29);
            double[] peso = new double[np];
            for (int p = 0; p < np; p++) {
                Pelicula pe = peliculas.get(p);
                peso[p] = Math.exp(2.6 * afinidad(u, pe) + 0.5 * marketing[p] + 0.3 * calidad(pe));
            }
            for (int k = 0; k < cuantas; k++) {
                int p = elegir(peso);
                peso[p] = 0;
                interacciones.add(crearInteraccion(us, peliculas.get(p)));
            }
        }
        return new ConjuntoDatos(peliculas, usuarios, interacciones);
    }

    private Interaccion crearInteraccion(Usuario us, Pelicula pe) {
        double real = notaReal(us.indice, pe.indice);
        int nota = (int) Math.round(real + rnd.nextGaussian() * 0.6);
        nota = Math.max(1, Math.min(5, nota));
        double pct;
        if (nota >= 4) pct = 0.85 + rnd.nextDouble() * 0.15;
        else if (nota == 3) pct = 0.50 + rnd.nextDouble() * 0.40;
        else if (nota == 2) pct = 0.20 + rnd.nextDouble() * 0.40;
        else pct = 0.05 + rnd.nextDouble() * 0.30;
        int minutos = (int) Math.round(pe.duracion * pct);
        boolean explicita = rnd.nextDouble() < 0.78;
        boolean lista = rnd.nextDouble() < (nota >= 4 ? 0.35 : 0.05);

        int franja = rnd.nextDouble() < 0.75 ? indice(HORARIOS, us.horario) : rnd.nextInt(4);
        int hora = franja == 0 ? 6 + rnd.nextInt(6) : franja == 1 ? 12 + rnd.nextInt(6) : franja == 2 ? 18 + rnd.nextInt(6) : rnd.nextInt(6);
        String disp = rnd.nextDouble() < 0.70 ? us.dispositivo : DISPOSITIVOS[rnd.nextInt(4)];
        int mes = 1 + rnd.nextInt(11);
        int dia = 1 + rnd.nextInt(28);
        String fecha = String.format("2026-%02d-%02d", mes, dia);
        return new Interaccion(us.indice, pe.indice, explicita ? nota : 0, minutos, Math.round(pct * 1000) / 1000.0,
                lista, fecha, hora, disp);
    }

    public double afinidad(int u, Pelicula p) {
        double max = -9, suma = 0;
        for (String g : p.generos) {
            double v = gustoUsuario[u][Pelicula.indiceGenero(g)];
            max = Math.max(max, v);
            suma += v;
        }
        return 0.6 * max + 0.4 * suma / p.generos.length;
    }

    private static double calidad(Pelicula p) {
        return (p.notaCritica - 7.0);
    }

    public double notaReal(int u, int p) {
        Pelicula pe = peliculas.get(p);
        double z = 3.2 * (afinidad(u, pe) - 0.35) + sensibilidadCalidad[u] * calidad(pe) + sesgoUsuario[u];
        return 1 + 4 / (1 + Math.exp(-z));
    }

    public Random aleatorio() {
        return rnd;
    }

    private int elegir(double[] pesos) {
        double total = 0;
        for (double w : pesos) total += w;
        double r = rnd.nextDouble() * total;
        for (int i = 0; i < pesos.length; i++) {
            r -= pesos[i];
            if (r <= 0) return i;
        }
        return pesos.length - 1;
    }

    private static int indice(String[] arr, String v) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(v)) return i;
        return 0;
    }
}
