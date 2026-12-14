package streamflix.evaluacion;

import streamflix.algoritmos.Recomendador;
import streamflix.datos.ConjuntoDatos;
import streamflix.datos.GeneradorDatos;
import streamflix.modelo.Pelicula;
import streamflix.modelo.Recomendacion;

import java.util.List;
import java.util.Random;

public class SimuladorAB {
    public static class Resultado {
        public String sistema;
        public double tasaReproduccion;
        public double minutosPorSesion;
        public double satisfaccion;
        public double usuariosSatisfechos;
        public double abandono;
        public double horasMes;
        public double notaRealLista;
    }

    private final GeneradorDatos mundo;
    private final int repeticiones;
    private final long semilla;

    public SimuladorAB(GeneradorDatos mundo, int repeticiones, long semilla) {
        this.mundo = mundo;
        this.repeticiones = repeticiones;
        this.semilla = semilla;
    }

    public Resultado simular(Recomendador sistema, ConjuntoDatos d, String nombre) {
        Random rnd = new Random(semilla);
        int nu = d.numUsuarios();
        double plays = 0, mostradas = 0, minutos = 0, sumaSatis = 0, abandonos = 0, notaLista = 0;
        double satisfechos = 0;
        @SuppressWarnings("unchecked")
        List<Recomendacion>[] listas = new List[nu];
        for (int u = 0; u < nu; u++) listas[u] = sistema.recomendar(u, 10);

        for (int rep = 0; rep < repeticiones; rep++) {
            for (int u = 0; u < nu; u++) {
                double satisU = 0;
                int playsU = 0;
                List<Recomendacion> lista = listas[u];
                for (int pos = 0; pos < lista.size(); pos++) {
                    int p = lista.get(pos).pelicula;
                    double real = mundo.notaReal(u, p);
                    if (rep == 0) notaLista += real;
                    mostradas++;
                    double mira = 1 / (1 + pos * 0.35);
                    double quiere = 1 / (1 + Math.exp(-2.2 * (real - 3.4)));
                    if (rnd.nextDouble() < mira * quiere * 0.55) {
                        plays++;
                        playsU++;
                        Pelicula pe = d.peliculas.get(p);
                        double pct = Math.max(0.05, Math.min(1, 0.18 * real + 0.1 + rnd.nextGaussian() * 0.12));
                        if (pct < 0.3) abandonos++;
                        minutos += pe.duracion * pct;
                        double s = Math.max(1, Math.min(5, real + rnd.nextGaussian() * 0.4));
                        sumaSatis += s;
                        satisU += s;
                    }
                }
                if (playsU > 0 && satisU / playsU >= 4) satisfechos++;
            }
        }
        Resultado r = new Resultado();
        r.sistema = nombre;
        r.tasaReproduccion = plays / mostradas;
        r.minutosPorSesion = minutos / (repeticiones * (double) nu);
        r.satisfaccion = plays == 0 ? 0 : sumaSatis / plays;
        r.usuariosSatisfechos = satisfechos / (repeticiones * (double) nu);
        r.abandono = plays == 0 ? 0 : abandonos / plays;
        r.horasMes = r.minutosPorSesion * 20 / 60.0;
        r.notaRealLista = notaLista / (nu * 10.0);
        return r;
    }
}
