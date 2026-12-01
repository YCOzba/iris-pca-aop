package com.irispca.aop.aspects;

import com.irispca.aop.Aspect;
import com.irispca.aop.JoinPoint;
import com.irispca.aop.Pointcut;
import com.irispca.aop.validation.ValidationRule;
import com.irispca.aop.validation.Validator;
import com.irispca.exception.DataValidationException;
import com.irispca.logging.AopLog;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Kural tabanlı veri doğrulama aspect'i.
 *
 * <p>İş sınıflarının içine {@code if (x == null) throw ...} gibi savunma kodları
 * yazmak yerine kurallar {@link ValidationRule} ile <b>bildirimsel</b> olarak
 * tanımlanır:</p>
 * <ul>
 *   <li>{@code before}         : parametre kuralları ve çapraz kurallar (ön koşul)</li>
 *   <li>{@code afterReturning} : dönüş değeri kuralları (son koşul)</li>
 * </ul>
 *
 * Bir kural ihlal edildiğinde {@link DataValidationException} fırlatılır; hangi
 * metod, hangi parametre ve hangi kural olduğu hata nesnesinde saklanır. Tüm
 * kontroller (başarılı/başarısız) raporlanmak üzere kaydedilir.
 */
public class ValidationAspect extends Aspect {

    public static final int ORDER = 50;
    private static final String PASSED = "validation.passed";

    /** Tek bir kontrolün sonucu. */
    public record CheckResult(String method, String param, String rule, String phase, boolean passed,
                              String message) {
    }

    private final List<ValidationRule> rules = new ArrayList<>();
    private final List<CheckResult> checks = Collections.synchronizedList(new ArrayList<>());
    private final Logger logger = Logger.getLogger("iris.validation");

    public ValidationAspect(List<ValidationRule> rules) {
        super(Pointcut.all());
        this.rules.addAll(rules);
    }

    public ValidationAspect addRule(ValidationRule rule) {
        rules.add(rule);
        return this;
    }

    @Override
    public int order() {
        return ORDER;
    }

    /** Yalnızca en az bir kuralı olan metodlara uygulanır. */
    @Override
    public boolean appliesTo(String className, Method method) {
        String qualified = className + "." + method.getName();
        return rules.stream().anyMatch(r -> r.matches(qualified));
    }

    @Override
    public void before(JoinPoint jp) {
        Map<String, Object> arguments = jp.getArgumentsByName();
        for (ValidationRule rule : rulesFor(jp)) {
            rule.getParams().forEach((param, validators) -> {
                if (arguments.containsKey(param)) {
                    for (Validator validator : validators) {
                        run(jp, validator, arguments.get(param), param, "pre");
                    }
                }
            });
            for (Validator cross : rule.getCross()) {
                run(jp, cross, arguments, "*", "pre");
            }
        }
    }

    @Override
    public void afterReturning(JoinPoint jp) {
        for (ValidationRule rule : rulesFor(jp)) {
            for (Validator validator : rule.getResult()) {
                run(jp, validator, jp.getResult(), "return", "post");
            }
        }
        List<String> passed = jp.attribute(PASSED);
        if (passed != null && !passed.isEmpty()) {
            // Her kural için ayrı satır yerine çağrı başına tek özet satırı:
            // log hacmini ve dosya yazma maliyetini düşürür.
            AopLog.log(logger, Level.FINE, "validation_ok", "Doğrulama OK %s: %d kural geçti %s",
                    jp.getQualifiedName(), passed.size(), passed);
        }
    }

    private List<ValidationRule> rulesFor(JoinPoint jp) {
        List<ValidationRule> matching = new ArrayList<>();
        for (ValidationRule rule : rules) {
            if (rule.matches(jp.getQualifiedName())) {
                matching.add(rule);
            }
        }
        return matching;
    }

    private void run(JoinPoint jp, Validator validator, Object value, String param, String phase) {
        try {
            validator.validate(value, jp);
        } catch (IllegalArgumentException | IllegalStateException e) {
            checks.add(new CheckResult(jp.getQualifiedName(), param, validator.name(), phase, false, e.getMessage()));
            AopLog.log(logger, Level.WARNING, "validation_failed", "Doğrulama BAŞARISIZ %s [%s] %s: %s",
                    jp.getQualifiedName(), param, validator.name(), e.getMessage());
            throw new DataValidationException(
                    "'" + param + "' için '" + validator.name() + "' kuralı ihlal edildi: " + e.getMessage(),
                    jp.getQualifiedName(), param, validator.name(), e);
        }
        checks.add(new CheckResult(jp.getQualifiedName(), param, validator.name(), phase, true, ""));
        List<String> passed = jp.attribute(PASSED);
        if (passed == null) {
            passed = new ArrayList<>();
            jp.getAttributes().put(PASSED, passed);
        }
        passed.add(param + ":" + validator.name());
    }

    public List<CheckResult> getChecks() {
        synchronized (checks) {
            return List.copyOf(checks);
        }
    }

    public int ruleCount() {
        return rules.stream().mapToInt(ValidationRule::size).sum();
    }

    public Map<String, Object> report() {
        List<CheckResult> all = getChecks();
        long passed = all.stream().filter(CheckResult::passed).count();
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("rule_count", ruleCount());
        report.put("total_checks", all.size());
        report.put("passed", passed);
        report.put("failed", all.size() - passed);
        report.put("failures", all.stream().filter(c -> !c.passed()).toList());
        return report;
    }
}
