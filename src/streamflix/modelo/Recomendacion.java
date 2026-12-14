package streamflix.modelo;

public class Recomendacion implements Comparable<Recomendacion> {
    public final int pelicula;
    public final double puntaje;
    public final String motivo;

    public Recomendacion(int pelicula, double puntaje, String motivo) {
        this.pelicula = pelicula;
        this.puntaje = puntaje;
        this.motivo = motivo;
    }

    @Override
    public int compareTo(Recomendacion o) {
        return Double.compare(o.puntaje, this.puntaje);
    }
}
