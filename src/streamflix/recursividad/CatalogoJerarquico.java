package streamflix.recursividad;

import streamflix.modelo.Pelicula;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public class CatalogoJerarquico {
    public static class Nodo {
        public final String nombre;
        public final Map<String, Nodo> hijos = new LinkedHashMap<String, Nodo>();
        public final List<Pelicula> peliculas = new ArrayList<Pelicula>();

        Nodo(String nombre) {
            this.nombre = nombre;
        }

        Nodo hijo(String n) {
            Nodo h = hijos.get(n);
            if (h == null) {
                h = new Nodo(n);
                hijos.put(n, h);
            }
            return h;
        }
    }

    private final Nodo raiz = new Nodo("Catálogo StreamFlix");

    public CatalogoJerarquico(List<Pelicula> peliculas) {
        for (String g : Pelicula.GENEROS) raiz.hijo(g);
        for (Pelicula p : peliculas) {
            raiz.hijo(p.generoPrincipal()).hijo(p.decada()).peliculas.add(p);
        }
    }

    public Nodo raiz() {
        return raiz;
    }

    public int contar(Nodo n) {
        int total = n.peliculas.size();
        for (Nodo h : n.hijos.values()) total += contar(h);
        return total;
    }

    public int profundidad(Nodo n) {
        int max = 0;
        for (Nodo h : n.hijos.values()) max = Math.max(max, profundidad(h));
        return 1 + max;
    }

    public void recolectar(Nodo n, Predicate<Pelicula> filtro, List<Pelicula> salida) {
        for (Pelicula p : n.peliculas) if (filtro.test(p)) salida.add(p);
        for (Nodo h : n.hijos.values()) recolectar(h, filtro, salida);
    }

    public String buscar(Nodo n, String titulo, String ruta) {
        String aqui = ruta.isEmpty() ? n.nombre : ruta + " > " + n.nombre;
        for (Pelicula p : n.peliculas) {
            if (p.titulo.equalsIgnoreCase(titulo)) return aqui;
        }
        for (Nodo h : n.hijos.values()) {
            String r = buscar(h, titulo, aqui);
            if (r != null) return r;
        }
        return null;
    }

    public void imprimir(Nodo n, int nivel, StringBuilder sb) {
        if (contar(n) == 0) return;
        sb.append(repetir("  ", nivel)).append(n.nombre).append(" (").append(contar(n)).append(")\n");
        for (Nodo h : n.hijos.values()) imprimir(h, nivel + 1, sb);
    }

    public void json(Nodo n, StringBuilder sb) {
        sb.append("{\"n\":\"").append(n.nombre).append("\",\"t\":").append(contar(n));
        if (!n.peliculas.isEmpty()) {
            sb.append(",\"p\":[");
            for (int i = 0; i < n.peliculas.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(n.peliculas.get(i).indice);
            }
            sb.append(']');
        }
        if (!n.hijos.isEmpty()) {
            sb.append(",\"h\":[");
            boolean primero = true;
            for (Nodo h : n.hijos.values()) {
                if (contar(h) == 0) continue;
                if (!primero) sb.append(',');
                json(h, sb);
                primero = false;
            }
            sb.append(']');
        }
        sb.append('}');
    }

    static String repetir(String s, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(s);
        return b.toString();
    }
}
