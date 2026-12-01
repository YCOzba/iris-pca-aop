package com.irispca.aop;

import java.lang.reflect.Method;

/**
 * Tüm aspect'lerin taban sınıfı (Template Method tasarım deseni).
 *
 * <p>Bir aspect, kesişen bir ilgiyi (loglama, zamanlama, doğrulama...) tek bir
 * sınıfta toplar. Hangi metodlara uygulanacağını {@link Pointcut} belirler.
 * Alt sınıflar yalnızca ihtiyaç duydukları advice metodlarını override eder:</p>
 *
 * <pre>
 * around ─┬─ before            (metoddan önce)
 *         ├─ &lt;hedef metod&gt;
 *         ├─ afterReturning    (başarılı dönüşte)
 *         ├─ afterThrowing     (hata fırlatıldığında)
 *         └─ after             (her durumda, finally)
 * </pre>
 *
 * <p>Varsayılan {@link #around} bu dört advice'ı doğru sırada çağırır. Akışı
 * tamamen kontrol etmesi gereken aspect'ler (zamanlama, yeniden deneme)
 * {@code around}'u doğrudan override eder.</p>
 */
public abstract class Aspect {

    private final Pointcut pointcut;

    protected Aspect(Pointcut pointcut) {
        this.pointcut = pointcut == null ? Pointcut.all() : pointcut;
    }

    /** Zincirdeki sıra: küçük değer = daha dışta (önce başlar, en son biter). */
    public abstract int order();

    public String name() {
        return getClass().getSimpleName();
    }

    public Pointcut getPointcut() {
        return pointcut;
    }

    /** Bu aspect verilen metoda uygulanacak mı? */
    public boolean appliesTo(String className, Method method) {
        return pointcut.matches(className, method);
    }

    // ------------------------------------------------------------ advice'lar
    public void before(JoinPoint jp) {
    }

    public void afterReturning(JoinPoint jp) {
    }

    public void afterThrowing(JoinPoint jp) {
    }

    public void after(JoinPoint jp) {
    }

    /** Varsayılan around: before → metod → afterReturning/afterThrowing → after. */
    public Object around(JoinPoint jp, Invocation next) throws Throwable {
        before(jp);
        try {
            Object result = next.proceed();
            jp.setResult(result);
            afterReturning(jp);
            return result;
        } catch (Throwable error) {
            jp.setException(error);
            afterThrowing(jp);
            throw error;
        } finally {
            after(jp);
        }
    }

    @Override
    public String toString() {
        return name() + "(order=" + order() + ", " + pointcut + ")";
    }
}
