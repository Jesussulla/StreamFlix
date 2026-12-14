package streamflix.modelo;

public class Usuario {
    public final int indice;
    public final String id;
    public final String nombre;
    public final int edad;
    public final String pais;
    public final String plan;
    public final String dispositivo;
    public final String horario;
    public final int mesesSuscrito;

    public final int grupoReal;

    public Usuario(int indice, String id, String nombre, int edad, String pais, String plan,
                   String dispositivo, String horario, int mesesSuscrito, int grupoReal) {
        this.indice = indice;
        this.id = id;
        this.nombre = nombre;
        this.edad = edad;
        this.pais = pais;
        this.plan = plan;
        this.dispositivo = dispositivo;
        this.horario = horario;
        this.mesesSuscrito = mesesSuscrito;
        this.grupoReal = grupoReal;
    }

    public String rangoEdad() {
        if (edad < 25) return "18-24";
        if (edad < 35) return "25-34";
        if (edad < 45) return "35-44";
        if (edad < 55) return "45-54";
        return "55+";
    }
}
