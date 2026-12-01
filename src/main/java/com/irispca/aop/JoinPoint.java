package com.irispca.aop;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bir metod çağrısının o anki durumunu taşıyan nesne (AspectJ'deki JoinPoint karşılığı).
 *
 * <p>Advice'lar bu nesne üzerinden hedef nesneye, metoda, argümanlara, dönüş
 * değerine ve fırlatılan hataya erişir. Aynı çağrıdaki tüm aspect'ler aynı
 * JoinPoint örneğini paylaşır; {@link #getAttributes()} haritası sayesinde bir
 * aspect'in ölçtüğü değeri (ör. süre) diğeri de kullanabilir.</p>
 */
public final class JoinPoint {

    private final Object proxy;
    private final Object target;
    private final String className;
    private final Method method;
    private final Object[] args;
    private final long callId;
    private final int depth;
    private final Map<String, Object> attributes = new HashMap<>();
    private Object result;
    private Throwable exception;

    JoinPoint(Object proxy, Object target, String className, Method method, Object[] args,
              long callId, int depth) {
        this.proxy = proxy;
        this.target = target;
        this.className = className;
        this.method = method;
        this.args = args;
        this.callId = callId;
        this.depth = depth;
    }

    /** Test ve benchmark'lar için elle JoinPoint üretir. */
    public static JoinPoint of(Object target, Method method, Object... args) {
        return new JoinPoint(target, target, target.getClass().getSimpleName(), method, args, 0, 0);
    }

    /** Örülmüş (proxy) nesne: bu nesne üzerinden yapılan çağrılar da aspect'lerden geçer. */
    public Object getProxy() {
        return proxy;
    }

    /** Asıl iş nesnesi (aspect'siz). */
    public Object getTarget() {
        return target;
    }

    public String getClassName() {
        return className;
    }

    public Method getMethod() {
        return method;
    }

    public String getMethodName() {
        return method.getName();
    }

    /** "SinifAdi.metodAdi" biçiminde tam ad; pointcut'lar bu ada göre eşleşir. */
    public String getQualifiedName() {
        return className + "." + method.getName();
    }

    public Object[] getArgs() {
        return args;
    }

    /**
     * Argümanları parametre adlarıyla döndürür. Parametre adlarının okunabilmesi
     * için kod {@code -parameters} seçeneğiyle derlenir (bkz. run.bat / pom.xml).
     */
    public Map<String, Object> getArgumentsByName() {
        Parameter[] parameters = method.getParameters();
        Map<String, Object> named = new LinkedHashMap<>();
        for (int i = 0; i < parameters.length && i < args.length; i++) {
            named.put(parameters[i].getName(), args[i]);
        }
        return named;
    }

    public long getCallId() {
        return callId;
    }

    /** İç içe çağrı derinliği (0 = en dıştaki çağrı). */
    public int getDepth() {
        return depth;
    }

    public Object getResult() {
        return result;
    }

    public void setResult(Object result) {
        this.result = result;
    }

    public Throwable getException() {
        return exception;
    }

    public void setException(Throwable exception) {
        this.exception = exception;
    }

    /** Aspect'lerin birbirine bilgi aktardığı ortak alan. */
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    @SuppressWarnings("unchecked")
    public <T> T attribute(String key) {
        return (T) attributes.get(key);
    }

    @Override
    public String toString() {
        return "JoinPoint[" + getQualifiedName() + ", callId=" + callId + ", depth=" + depth + "]";
    }
}
