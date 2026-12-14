package streamflix.exportar;

import streamflix.datos.ConjuntoDatos;
import streamflix.modelo.Interaccion;
import streamflix.modelo.Usuario;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class EscritorCsv {
    private EscritorCsv() { }

    public static void escribir(String ruta, String cabecera, List<String> filas) throws IOException {
        File f = new File(ruta);
        if (f.getParentFile() != null) f.getParentFile().mkdirs();
        PrintWriter w = new PrintWriter(new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8));
        try {
            w.print('﻿');
            w.println(cabecera);
            for (String fila : filas) w.println(fila);
        } finally {
            w.close();
        }
    }

    public static void usuarios(ConjuntoDatos d, String ruta) throws IOException {
        java.util.List<String> filas = new java.util.ArrayList<String>();
        for (Usuario u : d.usuarios) {
            filas.add(String.join(";", u.id, u.nombre, String.valueOf(u.edad), u.pais, u.plan,
                    u.dispositivo, u.horario, String.valueOf(u.mesesSuscrito)));
        }
        escribir(ruta, "id;nombre;edad;pais;plan;dispositivo;horario_preferido;meses_suscrito", filas);
    }

    public static void interacciones(ConjuntoDatos d, String ruta) throws IOException {
        java.util.List<String> filas = new java.util.ArrayList<String>();
        for (Interaccion in : d.interacciones) {
            filas.add(String.join(";", d.usuarios.get(in.usuario).id, d.peliculas.get(in.pelicula).id,
                    in.nota == 0 ? "" : String.valueOf(in.nota), String.valueOf(in.minutosVistos),
                    String.format(java.util.Locale.US, "%.3f", in.porcentajeVisto), in.agregoALista ? "1" : "0",
                    in.fecha, String.valueOf(in.hora), in.dispositivo));
        }
        escribir(ruta, "usuario;pelicula;nota;minutos_vistos;porcentaje_visto;agrego_a_lista;fecha;hora;dispositivo", filas);
    }
}
