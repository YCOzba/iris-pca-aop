package com.irispca.aop;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Bir aspect'in hangi metodlara uygulanacağını seçen ifade.
 *
 * <p>Metodlar {@code "SinifAdi.metodAdi"} biçimindeki tam adlarıyla, joker
 * karakterli kalıplara göre eşleştirilir ({@code *} = herhangi bir dizi,
 * {@code ?} = tek karakter). AspectJ'deki {@code execution(* PCA.fit(..))}
 * ifadesinin sadeleştirilmiş karşılığıdır.</p>
 *
 * <pre>
 * Pointcut.of("PCA.*")                         PCA'nın tüm metodları
 * Pointcut.of("*.load*")                       adı load ile başlayan tüm metodlar
 * Pointcut.all().excluding("*.get*")           getter'lar hariç her şey
 * Pointcut.annotatedWith(Retry.class)          @Retry işaretli metodlar
 * </pre>
 *
 * Nesneler değiştirilemez (immutable); {@link #excluding} yeni bir nesne döndürür.
 */
public final class Pointcut {

    private final List<String> includes;
    private final List<String> excludes;
    private final List<Pattern> includePatterns;
    private final List<Pattern> excludePatterns;
    private final Class<? extends Annotation> annotation;

    private Pointcut(List<String> includes, List<String> excludes, Class<? extends Annotation> annotation) {
        this.includes = List.copyOf(includes);
        this.excludes = List.copyOf(excludes);
        this.includePatterns = compile(includes);
        this.excludePatterns = compile(excludes);
        this.annotation = annotation;
    }

    public static Pointcut all() {
        return new Pointcut(List.of("*"), List.of(), null);
    }

    public static Pointcut of(String... patterns) {
        return new Pointcut(Arrays.asList(patterns), List.of(), null);
    }

    public static Pointcut annotatedWith(Class<? extends Annotation> annotation) {
        return new Pointcut(List.of("*"), List.of(), annotation);
    }

    /** Verilen kalıplara uyan metodları dışarıda bırakan yeni bir pointcut döndürür. */
    public Pointcut excluding(String... patterns) {
        List<String> merged = new ArrayList<>(excludes);
        merged.addAll(Arrays.asList(patterns));
        return new Pointcut(includes, merged, annotation);
    }

    public boolean matches(String className, Method method) {
        if (annotation != null && !method.isAnnotationPresent(annotation)) {
            return false;
        }
        return matches(className + "." + method.getName());
    }

    public boolean matches(String qualifiedName) {
        return anyMatch(includePatterns, qualifiedName) && !anyMatch(excludePatterns, qualifiedName);
    }

    /** {@code *} ve {@code ?} içeren bir kalıbın verilen ada uyup uymadığını söyler. */
    public static boolean globMatches(String glob, String text) {
        return toRegex(glob).matcher(text).matches();
    }

    private static boolean anyMatch(List<Pattern> patterns, String text) {
        for (Pattern p : patterns) {
            if (p.matcher(text).matches()) {
                return true;
            }
        }
        return false;
    }

    private static List<Pattern> compile(List<String> globs) {
        List<Pattern> patterns = new ArrayList<>();
        for (String glob : globs) {
            patterns.add(toRegex(glob));
        }
        return patterns;
    }

    private static Pattern toRegex(String glob) {
        StringBuilder regex = new StringBuilder();
        for (char c : glob.toCharArray()) {
            if (c == '*') {
                regex.append(".*");
            } else if (c == '?') {
                regex.append('.');
            } else {
                regex.append(Pattern.quote(String.valueOf(c)));
            }
        }
        return Pattern.compile(regex.toString());
    }

    @Override
    public String toString() {
        String text = "Pointcut" + includes + (excludes.isEmpty() ? "" : " hariç " + excludes);
        return annotation == null ? text : text + " @" + annotation.getSimpleName();
    }
}
