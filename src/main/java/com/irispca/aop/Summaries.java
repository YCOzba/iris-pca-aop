package com.irispca.aop;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Değerleri log'a yazılabilecek kısa özetlere çevirir.
 * Büyük diziler log'u şişirmesin diye yalnızca boyut bilgisi yazılır.
 */
public final class Summaries {

    private static final int MAX_LENGTH = 60;

    private Summaries() {
    }

    public static String of(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof double[][]) {
            double[][] m = (double[][]) value;
            return "double[" + m.length + "][" + (m.length == 0 ? 0 : m[0].length) + "]";
        }
        if (value instanceof double[]) {
            return "double[" + ((double[]) value).length + "]";
        }
        if (value instanceof int[]) {
            return "int[" + ((int[]) value).length + "]";
        }
        if (value instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) value;
            return "Map(" + map.size() + " anahtar)";
        }
        if (value instanceof Collection) {
            return value.getClass().getSimpleName() + "(" + ((Collection<?>) value).size() + " eleman)";
        }
        if (value instanceof java.nio.file.Path) {
            java.nio.file.Path path = (java.nio.file.Path) value;
            java.nio.file.Path parent = path.getParent();
            String name = String.valueOf(path.getFileName());
            return parent == null || parent.getFileName() == null ? name : parent.getFileName() + "/" + name;
        }
        if (value instanceof String) {
            return shorten("\"" + value + "\"");
        }
        if (value instanceof Number || value instanceof Boolean || value instanceof Enum) {
            return String.valueOf(value);
        }
        if (value.getClass().isRecord()) {
            return "<" + value.getClass().getSimpleName() + ">";
        }
        return shorten(String.valueOf(value));
    }

    /** "ad=değer, ad=değer" biçiminde argüman özeti. */
    public static String ofArguments(Map<String, Object> arguments) {
        StringJoiner joiner = new StringJoiner(", ");
        arguments.forEach((name, value) -> joiner.add(name + "=" + of(value)));
        return joiner.toString();
    }

    public static String formatBytes(double bytes) {
        String[] units = {"B", "KB", "MB", "GB"};
        int i = 0;
        while (Math.abs(bytes) >= 1024 && i < units.length - 1) {
            bytes /= 1024;
            i++;
        }
        return String.format(Locale.ROOT, "%.1f %s", bytes, units[i]);
    }

    private static String shorten(String text) {
        return text.length() <= MAX_LENGTH ? text : text.substring(0, MAX_LENGTH - 3) + "...";
    }
}
