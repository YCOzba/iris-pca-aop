package com.irispca.report;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Harici kütüphane gerektirmeyen küçük bir JSON yazıcı.
 *
 * <p>Desteklenen tipler: null, String, Number, Boolean, Map, Iterable, diziler
 * (double[], int[], double[][] ...), enum ve Java record'ları. Record'lar
 * bileşen adlarıyla (snake_case) nesneye çevrilir (reflection ile), böylece
 * rapor sınıfları için ayrıca dönüştürme kodu yazmak gerekmez.</p>
 */
public final class Json {

    private Json() {
    }

    public static String write(Object value) {
        StringBuilder sb = new StringBuilder();
        write(sb, value, 0);
        return sb.toString();
    }

    public static Path writeFile(Path path, Object value) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(path, write(value) + System.lineSeparator(), StandardCharsets.UTF_8);
        return path;
    }

    /** Tek satırlık (girintisiz) JSON; JSON Lines log formatı için. */
    public static String quote(String text) {
        StringBuilder sb = new StringBuilder();
        writeString(sb, text);
        return sb.toString();
    }

    private static void write(StringBuilder sb, Object value, int indent) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof String) {
            writeString(sb, (String) value);
        } else if (value instanceof Double || value instanceof Float) {
            double d = ((Number) value).doubleValue();
            sb.append(Double.isFinite(d) ? formatDouble(d) : "null");
        } else if (value instanceof Number || value instanceof Boolean) {
            sb.append(value);
        } else if (value instanceof Map) {
            writeMap(sb, (Map<?, ?>) value, indent);
        } else if (value instanceof Iterable) {
            writeIterable(sb, (Iterable<?>) value, indent);
        } else if (value.getClass().isArray()) {
            writeArray(sb, value, indent);
        } else if (value.getClass().isRecord()) {
            writeRecord(sb, value, indent);
        } else {
            writeString(sb, value.toString()); // enum, Path vb.
        }
    }

    private static void writeMap(StringBuilder sb, Map<?, ?> map, int indent) {
        if (map.isEmpty()) {
            sb.append("{}");
            return;
        }
        sb.append("{\n");
        int i = 0;
        for (Map.Entry<?, ?> e : map.entrySet()) {
            pad(sb, indent + 1);
            writeString(sb, String.valueOf(e.getKey()));
            sb.append(": ");
            write(sb, e.getValue(), indent + 1);
            sb.append(++i < map.size() ? ",\n" : "\n");
        }
        pad(sb, indent);
        sb.append('}');
    }

    private static void writeRecord(StringBuilder sb, Object record, int indent) {
        RecordComponent[] components = record.getClass().getRecordComponents();
        sb.append("{\n");
        for (int i = 0; i < components.length; i++) {
            pad(sb, indent + 1);
            writeString(sb, snakeCase(components[i].getName()));
            sb.append(": ");
            try {
                write(sb, components[i].getAccessor().invoke(record), indent + 1);
            } catch (ReflectiveOperationException e) {
                sb.append("null");
            }
            sb.append(i + 1 < components.length ? ",\n" : "\n");
        }
        pad(sb, indent);
        sb.append('}');
    }

    private static void writeIterable(StringBuilder sb, Iterable<?> items, int indent) {
        if (!items.iterator().hasNext()) {
            sb.append("[]");
            return;
        }
        sb.append("[\n");
        boolean first = true;
        for (Object item : items) {
            if (!first) {
                sb.append(",\n");
            }
            first = false;
            pad(sb, indent + 1);
            write(sb, item, indent + 1);
        }
        sb.append('\n');
        pad(sb, indent);
        sb.append(']');
    }

    private static void writeArray(StringBuilder sb, Object array, int indent) {
        int length = Array.getLength(array);
        boolean primitive = array.getClass().getComponentType().isPrimitive();
        if (primitive) { // sayı dizileri tek satırda: [1.0, 2.0, 3.0]
            sb.append('[');
            for (int i = 0; i < length; i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                write(sb, Array.get(array, i), indent);
            }
            sb.append(']');
            return;
        }
        if (length == 0) {
            sb.append("[]");
            return;
        }
        sb.append("[\n");
        for (int i = 0; i < length; i++) {
            pad(sb, indent + 1);
            write(sb, Array.get(array, i), indent + 1);
            sb.append(i + 1 < length ? ",\n" : "\n");
        }
        pad(sb, indent);
        sb.append(']');
    }

    /** Record alan adlarını JSON'da yaygın olan snake_case biçimine çevirir: nSamples → n_samples. */
    static String snakeCase(String name) {
        StringBuilder sb = new StringBuilder();
        for (char c : name.toCharArray()) {
            if (Character.isUpperCase(c)) {
                sb.append('_').append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String formatDouble(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) {
            return String.valueOf((long) d) + ".0";
        }
        return Double.toString(d);
    }

    private static void writeString(StringBuilder sb, String text) {
        sb.append('"');
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }

    private static void pad(StringBuilder sb, int indent) {
        sb.append("  ".repeat(indent));
    }
}
