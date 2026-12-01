package com.irispca.aop;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Proxy'ye gelen her çağrıyı yakalayıp aspect zincirinden geçiren sınıf.
 *
 * <p>Zincir Chain of Responsibility deseniyle kurulur: her aspect'in
 * {@code around} metoduna "bir sonraki adım" ({@link Invocation}) verilir;
 * en sondaki adım asıl metodu reflection ile çağırır.</p>
 */
final class AopInvocationHandler implements InvocationHandler {

    private final Object target;
    private final AspectWeaver weaver;
    private final String className;
    /** Her metod için eşleşen aspect listesi bir kez hesaplanıp saklanır (performans). */
    private final Map<Method, List<Aspect>> chainCache = new ConcurrentHashMap<>();

    AopInvocationHandler(Object target, AspectWeaver weaver) {
        this.target = target;
        this.weaver = weaver;
        this.className = target.getClass().getSimpleName();
    }

    Object getTarget() {
        return target;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if (method.getDeclaringClass() == Object.class) {
            return invokeObjectMethod(proxy, method, args);
        }
        Object[] arguments = args == null ? new Object[0] : args;
        List<Aspect> chain = chainCache.computeIfAbsent(method, m -> weaver.aspectsFor(className, m));
        if (chain.isEmpty()) {
            return invokeTarget(proxy, method, arguments);
        }
        JoinPoint jp = new JoinPoint(proxy, target, className, method, arguments,
                CallContext.nextCallId(), CallContext.depth());
        CallContext.push(jp);
        try {
            return proceed(jp, chain, 0);
        } finally {
            CallContext.pop();
        }
    }

    /** index. aspect'i çalıştırır; ona "devam et" adımı olarak index+1'i verir. */
    private Object proceed(JoinPoint jp, List<Aspect> chain, int index) throws Throwable {
        if (index == chain.size()) {
            return invokeTarget(jp.getProxy(), jp.getMethod(), jp.getArgs());
        }
        return chain.get(index).around(jp, () -> proceed(jp, chain, index + 1));
    }

    private Object invokeTarget(Object proxy, Method method, Object[] args) throws Throwable {
        try {
            Object result = method.invoke(target, args);
            // Metod "this" döndürüyorsa (ör. fit) zincirleme çağrılar da
            // aspect'lerden geçsin diye proxy'nin kendisi döndürülür.
            return result == target ? proxy : result;
        } catch (InvocationTargetException e) {
            throw e.getCause(); // reflection sarmalayıcısını kaldır, asıl hatayı fırlat
        }
    }

    private Object invokeObjectMethod(Object proxy, Method method, Object[] args) throws Throwable {
        switch (method.getName()) {
            case "equals":
                return proxy == args[0];
            case "hashCode":
                return System.identityHashCode(proxy);
            case "toString":
                return target.toString();
            default:
                return invokeTarget(proxy, method, args);
        }
    }
}
