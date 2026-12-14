package streamflix.modelo;

public class Interaccion {
    public final int usuario;
    public final int pelicula;
    public final int nota;
    public final int minutosVistos;
    public final double porcentajeVisto;
    public final boolean agregoALista;
    public final String fecha;
    public final int hora;
    public final String dispositivo;

    public Interaccion(int usuario, int pelicula, int nota, int minutosVistos, double porcentajeVisto,
                       boolean agregoALista, String fecha, int hora, String dispositivo) {
        this.usuario = usuario;
        this.pelicula = pelicula;
        this.nota = nota;
        this.minutosVistos = minutosVistos;
        this.porcentajeVisto = porcentajeVisto;
        this.agregoALista = agregoALista;
        this.fecha = fecha;
        this.hora = hora;
        this.dispositivo = dispositivo;
    }

    public boolean tieneNotaExplicita() {
        return nota > 0;
    }

    public double notaEfectiva() {
        if (nota > 0) return nota;
        if (porcentajeVisto >= 0.90) return 4.5;
        if (porcentajeVisto >= 0.70) return 4.0;
        if (porcentajeVisto >= 0.45) return 3.0;
        if (porcentajeVisto >= 0.25) return 2.0;
        return 1.0;
    }

    public boolean leGusto() {
        return notaEfectiva() >= 4.0;
    }
}
