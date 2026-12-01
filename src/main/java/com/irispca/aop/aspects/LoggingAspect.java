package com.irispca.aop.aspects;

import com.irispca.aop.Aspect;
import com.irispca.aop.JoinPoint;
import com.irispca.aop.Pointcut;
import com.irispca.aop.Summaries;
import com.irispca.logging.AopLog;

import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * İşlem adımlarını loglayan aspect.
 *
 * <ul>
 *   <li>Giriş  (before)         : {@code --> PCA.fit(x=double[150][4])}</li>
 *   <li>Çıkış  (afterReturning) : {@code <-- PCA.fit OK 0.412 ms -> PCA(...)}</li>
 *   <li>Hata   (afterThrowing)  : {@code x PCA.fit başarısız: DataValidationException: ...}</li>
 * </ul>
 *
 * İç içe çağrılar girintili yazılır; böylece log dosyasında çağrı ağacı
 * okunabilir. Her satıra {@code call_id} eklendiği için (bkz. formatlayıcılar)
 * aynı çağrının giriş ve çıkışı eşleştirilebilir.
 */
public class LoggingAspect extends Aspect {

    public static final int ORDER = 20;

    private final Logger logger;
    private final Level level;

    public LoggingAspect(Pointcut pointcut) {
        this(pointcut, Logger.getLogger("iris.trace"), Level.INFO);
    }

    public LoggingAspect(Pointcut pointcut, Logger logger, Level level) {
        super(pointcut);
        this.logger = logger;
        this.level = level;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void before(JoinPoint jp) {
        AopLog.log(logger, level, "enter", "%s--> %s(%s)", indent(jp), jp.getQualifiedName(),
                Summaries.ofArguments(jp.getArgumentsByName()));
    }

    @Override
    public void afterReturning(JoinPoint jp) {
        Double wallMs = jp.attribute(TimingAspect.WALL_MS);
        String timing = wallMs == null ? "" : String.format(Locale.ROOT, " %.3f ms", wallMs);
        boolean isVoid = jp.getMethod().getReturnType() == void.class;
        String result = isVoid ? "" : " -> " + Summaries.of(jp.getResult());
        AopLog.log(logger, level, "exit", "%s<-- %s OK%s%s", indent(jp), jp.getQualifiedName(), timing, result);
    }

    @Override
    public void afterThrowing(JoinPoint jp) {
        // Seviye bilinçli olarak WARNING: hatanın kendisini ERROR (SEVERE) seviyesinde
        // ErrorHandlingAspect loglar; burada yalnızca adımın başarısız bittiği izlenir.
        Throwable error = jp.getException();
        AopLog.log(logger, Level.WARNING, "error", "%sx %s başarısız: %s: %s", indent(jp),
                jp.getQualifiedName(), error.getClass().getSimpleName(), error.getMessage());
    }

    private static String indent(JoinPoint jp) {
        return "  ".repeat(jp.getDepth());
    }
}
