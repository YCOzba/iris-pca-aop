package com.irispca.aop.validation;

import com.irispca.aop.Pointcut;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bir metod kalıbı için parametre, çapraz ve sonuç doğrulayıcıları.
 * Akıcı (fluent) Builder arayüzüyle bildirimsel olarak tanımlanır:
 *
 * <pre>
 * ValidationRule.forMethod("PCA.fit")
 *     .param("x", Validators.notNull(), Validators.is2dNumeric(), Validators.minSamples(2))
 *     .cross(nComponentsLeFeatures)        // tüm argümanları birlikte gören kural
 *     .result(ratiosValid);                // dönüş değeri (son koşul)
 * </pre>
 */
public final class ValidationRule {

    private final String pattern;
    private final Map<String, List<Validator>> params = new LinkedHashMap<>();
    private final List<Validator> cross = new ArrayList<>();
    private final List<Validator> result = new ArrayList<>();

    private ValidationRule(String pattern) {
        this.pattern = pattern;
    }

    public static ValidationRule forMethod(String pattern) {
        return new ValidationRule(pattern);
    }

    public ValidationRule param(String name, Validator... validators) {
        params.computeIfAbsent(name, k -> new ArrayList<>()).addAll(Arrays.asList(validators));
        return this;
    }

    public ValidationRule cross(Validator... validators) {
        cross.addAll(Arrays.asList(validators));
        return this;
    }

    public ValidationRule result(Validator... validators) {
        result.addAll(Arrays.asList(validators));
        return this;
    }

    public boolean matches(String qualifiedName) {
        return Pointcut.globMatches(pattern, qualifiedName);
    }

    public String getPattern() {
        return pattern;
    }

    public Map<String, List<Validator>> getParams() {
        return params;
    }

    public List<Validator> getCross() {
        return cross;
    }

    public List<Validator> getResult() {
        return result;
    }

    /** Bu kuraldaki toplam doğrulayıcı sayısı. */
    public int size() {
        return params.values().stream().mapToInt(List::size).sum() + cross.size() + result.size();
    }
}
