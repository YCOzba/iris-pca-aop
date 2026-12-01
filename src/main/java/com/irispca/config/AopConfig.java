package com.irispca.config;

import com.irispca.aop.AspectWeaver;
import com.irispca.aop.Pointcut;
import com.irispca.aop.aspects.ErrorHandlingAspect;
import com.irispca.aop.aspects.LoggingAspect;
import com.irispca.aop.aspects.PerformanceAspect;
import com.irispca.aop.aspects.TimingAspect;
import com.irispca.aop.aspects.ValidationAspect;

import java.util.List;
import java.util.logging.Logger;

/**
 * AOP yapılandırması: hangi aspect hangi metodlara, hangi kurallarla uygulanacak.
 *
 * <p>Spring'deki {@code @Configuration} sınıfının karşılığıdır. Kesişen
 * ilgilere dair TÜM kararlar burada toplanır; iş sınıflarına tek satır bile
 * eklenmez. Bir aspect'i kapatmak veya bir pointcut'ı değiştirmek için
 * yalnızca bu dosyayı düzenlemek yeterlidir.</p>
 *
 * <pre>
 * Aspect sırası (dıştan içe):
 * ErrorHandling(10) → Logging(20) → Performance(30) → Timing(40) → Validation(50) → METOD
 * </pre>
 */
public final class AopConfig {

    private static final Logger LOG = Logger.getLogger("iris.config");

    /** Getter'lar ve toString çok sık çağrıldığı için izlenmez (log gürültüsü olmasın). */
    public static final Pointcut BUSINESS_METHODS = Pointcut.all().excluding("*.get*", "*.is*", "*.toString");

    private AopConfig() {
    }

    public static AopContext configure(double slowThresholdMs, boolean trackMemory) {
        ErrorHandlingAspect errors = new ErrorHandlingAspect(BUSINESS_METHODS);
        LoggingAspect logging = new LoggingAspect(BUSINESS_METHODS);
        PerformanceAspect performance = new PerformanceAspect(BUSINESS_METHODS, trackMemory);
        TimingAspect timing = new TimingAspect(BUSINESS_METHODS, slowThresholdMs);
        ValidationAspect validation = new ValidationAspect(ValidationRules.build());

        AspectWeaver weaver = new AspectWeaver(List.of(errors, logging, performance, timing, validation));
        LOG.fine(() -> "AOP yapılandırıldı: " + weaver.getAspects().size() + " aspect, "
                + validation.ruleCount() + " doğrulama kuralı");
        return new AopContext(weaver, errors, logging, performance, timing, validation);
    }
}
