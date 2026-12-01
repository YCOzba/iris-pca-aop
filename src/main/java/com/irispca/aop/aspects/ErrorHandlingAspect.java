package com.irispca.aop.aspects;

import com.irispca.aop.Aspect;
import com.irispca.aop.Fallback;
import com.irispca.aop.Invocation;
import com.irispca.aop.JoinPoint;
import com.irispca.aop.Pointcut;
import com.irispca.aop.Retry;
import com.irispca.exception.IrisPcaException;
import com.irispca.exception.PipelineException;
import com.irispca.logging.AopLog;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Merkezi hata yönetimi aspect'i (zincirin en dışında çalışır).
 *
 * <ol>
 *   <li><b>Yeniden deneme</b> : metod {@link Retry} ile işaretliyse ve hata tipi
 *       uygunsa, artan bekleme süreleriyle (exponential backoff) tekrar denenir.</li>
 *   <li><b>Yedek plan</b>     : metod {@link Fallback} ile işaretliyse, tüm denemeler
 *       başarısız olduğunda belirtilen yedek metod çağrılır ve program durmaz.</li>
 *   <li><b>Sarmalama</b>      : alan dışı beklenmedik hatalar (NullPointerException vb.)
 *       {@link PipelineException}'a çevrilir; böylece üst katman tek bir taban
 *       sınıfı ({@link IrisPcaException}) yakalayarak tüm hataları ele alabilir.</li>
 *   <li><b>Kayıt</b>          : her hata zaman, metod, tip, mesaj ve nasıl ele
 *       alındığı bilgisiyle saklanır ve SEVERE seviyesinde loglanır.</li>
 * </ol>
 */
public class ErrorHandlingAspect extends Aspect {

    public static final int ORDER = 10;

    /** Kaydedilen bir hata. */
    public record ErrorRecord(String time, String method, String type, String message, String handling,
                              int attempts) {
    }

    private final Logger logger = Logger.getLogger("iris.errors");
    private final List<ErrorRecord> errors = Collections.synchronizedList(new ArrayList<>());

    public ErrorHandlingAspect(Pointcut pointcut) {
        super(pointcut);
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public Object around(JoinPoint jp, Invocation next) throws Throwable {
        Retry retry = jp.getMethod().getAnnotation(Retry.class);
        int maxAttempts = retry == null ? 1 : Math.max(1, retry.maxAttempts());
        long delay = retry == null ? 0 : retry.delayMs();
        int attempt = 0;
        while (true) {
            attempt++;
            try {
                return next.proceed();
            } catch (Throwable error) {
                if (attempt < maxAttempts && isRetryable(retry, error)) {
                    AopLog.log(logger, Level.WARNING, "retry", "%s başarısız (%d/%d. deneme): %s -> %d ms sonra tekrar",
                            jp.getQualifiedName(), attempt, maxAttempts, error.getMessage(), delay);
                    Thread.sleep(delay);
                    delay = Math.round(delay * retry.backoff());
                    continue;
                }
                return handleFailure(jp, error, attempt);
            }
        }
    }

    private Object handleFailure(JoinPoint jp, Throwable error, int attempts) throws Throwable {
        Fallback fallback = jp.getMethod().getAnnotation(Fallback.class);
        if (fallback != null) {
            record(jp, error, "fallback:" + fallback.value(), attempts);
            AopLog.log(logger, Level.WARNING, "fallback", "%s başarısız (%s) -> yedek plan: %s()",
                    jp.getQualifiedName(), error.getMessage(), fallback.value());
            return invokeFallback(jp, fallback.value());
        }
        if (error instanceof IrisPcaException) {
            IrisPcaException domainError = (IrisPcaException) error;
            domainError.setMethodIfAbsent(jp.getQualifiedName());
            if (!domainError.isRecorded()) {       // iç içe çağrılarda tek kayıt
                domainError.markRecorded();
                record(jp, error, "propagated", attempts);
                AopLog.log(logger, Level.SEVERE, "exception", error, "HATA %s: %s: %s",
                        jp.getQualifiedName(), error.getClass().getSimpleName(), domainError.getRawMessage());
            }
            throw error;
        }
        if (error instanceof Error) {
            throw error; // OutOfMemoryError gibi JVM hataları sarmalanmaz
        }
        PipelineException wrapped = new PipelineException(
                "beklenmedik hata: " + error.getClass().getSimpleName() + ": " + error.getMessage(),
                jp.getQualifiedName(), error);
        wrapped.markRecorded();
        record(jp, error, "wrapped:PipelineException", attempts);
        AopLog.log(logger, Level.SEVERE, "exception", error, "BEKLENMEDİK HATA %s: %s",
                jp.getQualifiedName(), error);
        throw wrapped;
    }

    private static boolean isRetryable(Retry retry, Throwable error) {
        if (retry == null) {
            return false;
        }
        for (Class<? extends Throwable> type : retry.on()) {
            if (type.isInstance(error)) {
                return true;
            }
        }
        return false;
    }

    /** Yedek metodu proxy üzerinden çağırır; böylece yedek çağrı da loglanır ve ölçülür. */
    private static Object invokeFallback(JoinPoint jp, String methodName) throws Throwable {
        Method method = jp.getMethod().getDeclaringClass().getMethod(methodName);
        try {
            return method.invoke(jp.getProxy());
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private void record(JoinPoint jp, Throwable error, String handling, int attempts) {
        String message = error instanceof IrisPcaException
                ? ((IrisPcaException) error).getRawMessage() : error.getMessage();
        errors.add(new ErrorRecord(LocalDateTime.now().toString(), jp.getQualifiedName(),
                error.getClass().getSimpleName(), message, handling, attempts));
    }

    public List<ErrorRecord> getErrors() {
        synchronized (errors) {
            return List.copyOf(errors);
        }
    }

    public Map<String, Object> report() {
        List<ErrorRecord> all = getErrors();
        Map<String, Integer> byType = new TreeMap<>();
        all.forEach(e -> byType.merge(e.type(), 1, Integer::sum));
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("total_errors", all.size());
        report.put("by_type", byType);
        report.put("records", all);
        return report;
    }
}
