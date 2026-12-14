package streamflix.exportar;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Json {
    private Json() { }

    public static class Crudo {
        final String texto;
        public Crudo(String t) { texto = t; }
    }

    public static Map<String, Object> obj() {
        return new LinkedHashMap<String, Object>();
    }

    public static String escribir(Object o) {
        StringBuilder sb = new StringBuilder();
        escribir(o, sb);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void escribir(Object o, StringBuilder sb) {
        if (o == null) sb.append("null");
        else if (o instanceof Crudo) sb.append(((Crudo) o).texto);
        else if (o instanceof String) texto((String) o, sb);
        else if (o instanceof Boolean) sb.append(o);
        else if (o instanceof Integer || o instanceof Long) sb.append(o);
        else if (o instanceof Number) numero(((Number) o).doubleValue(), sb);
        else if (o instanceof Map) {
            sb.append('{');
            boolean primero = true;
            for (Map.Entry<String, Object> e : ((Map<String, Object>) o).entrySet()) {
                if (!primero) sb.append(',');
                texto(e.getKey(), sb);
                sb.append(':');
                escribir(e.getValue(), sb);
                primero = false;
            }
            sb.append('}');
        } else if (o instanceof List) {
            sb.append('[');
            List<Object> l = (List<Object>) o;
            for (int i = 0; i < l.size(); i++) {
                if (i > 0) sb.append(',');
                escribir(l.get(i), sb);
            }
            sb.append(']');
        } else if (o instanceof double[]) {
            double[] a = (double[]) o;
            sb.append('[');
            for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(','); numero(a[i], sb); }
            sb.append(']');
        } else if (o instanceof int[]) {
            int[] a = (int[]) o;
            sb.append('[');
            for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(','); sb.append(a[i]); }
            sb.append(']');
        } else if (o instanceof Object[]) {
            Object[] a = (Object[]) o;
            sb.append('[');
            for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(','); escribir(a[i], sb); }
            sb.append(']');
        } else texto(o.toString(), sb);
    }

    private static void numero(double v, StringBuilder sb) {
        if (Double.isNaN(v) || Double.isInfinite(v)) { sb.append("null"); return; }
        if (v == Math.rint(v) && Math.abs(v) < 1e12) sb.append((long) v);
        else {
            String t = String.format(Locale.US, "%.4f", v);
            if (t.indexOf('.') >= 0) t = t.replaceAll("0+$", "").replaceAll("\\.$", "");
            if (t.equals("-0")) t = "0";
            sb.append(t);
        }
    }

    private static void texto(String s, StringBuilder sb) {
        sb.append('"');
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }

    public static double r(double v, int decimales) {
        double f = Math.pow(10, decimales);
        return Math.round(v * f) / f;
    }
}
