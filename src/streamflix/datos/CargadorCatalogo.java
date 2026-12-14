package streamflix.datos;

import streamflix.modelo.Pelicula;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class CargadorCatalogo {
    private CargadorCatalogo() { }

    public static List<Pelicula> leer(String ruta) throws IOException {
        List<Pelicula> lista = new ArrayList<Pelicula>();
        BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(ruta), StandardCharsets.UTF_8));
        try {
            String linea = br.readLine();
            if (linea != null && linea.startsWith("﻿")) linea = linea.substring(1);
            int i = 0;
            while ((linea = br.readLine()) != null) {
                if (linea.trim().isEmpty()) continue;
                String[] c = linea.split(";", -1);
                if (c.length < 10) throw new IOException("Fila con columnas faltantes: " + linea);
                lista.add(new Pelicula(i++, c[0], c[1], Integer.parseInt(c[2]), Integer.parseInt(c[3]),
                        c[4].split("\\|"), c[5], c[6], c[7], Double.parseDouble(c[8]), c[9]));
            }
        } finally {
            br.close();
        }
        return lista;
    }
}
