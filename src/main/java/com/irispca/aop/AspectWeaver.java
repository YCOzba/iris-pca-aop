package com.irispca.aop;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Aspect'leri iş nesnelerine "ören" (weaving) sınıf.
 *
 * <p>Java'nın {@link Proxy} (JDK Dynamic Proxy) mekanizmasını kullanır: hedef
 * nesnenin arayüzünü uygulayan bir vekil nesne üretilir ve bu vekile gelen
 * her çağrı {@link AopInvocationHandler} üzerinden aspect zincirine yönlendirilir.
 * Spring AOP de arayüzü olan sınıflar için aynı yöntemi kullanır.</p>
 *
 * <pre>
 * DataLoader loader = weaver.weave(new IrisDataLoader(), DataLoader.class);
 * loader.load("data/iris.csv");   // → ErrorHandling → Logging → ... → IrisDataLoader.load
 * </pre>
 *
 * İş sınıflarının kaynak kodunda hiçbir değişiklik yapılmaz.
 */
public final class AspectWeaver {

    private final List<Aspect> aspects = new ArrayList<>();

    public AspectWeaver(List<? extends Aspect> aspects) {
        aspects.forEach(this::register);
    }

    /** Yeni bir aspect ekler; liste {@link Aspect#order()} değerine göre sıralı tutulur. */
    public AspectWeaver register(Aspect aspect) {
        aspects.add(aspect);
        aspects.sort(Comparator.comparingInt(Aspect::order));
        return this;
    }

    public List<Aspect> getAspects() {
        return List.copyOf(aspects);
    }

    /**
     * Hedef nesneyi aspect'lerle sarar ve verilen arayüz tipinde bir proxy döndürür.
     *
     * @param target        asıl iş nesnesi
     * @param interfaceType nesnenin uyguladığı arayüz (proxy bu tipte olur)
     */
    @SuppressWarnings("unchecked")
    public <T> T weave(T target, Class<T> interfaceType) {
        if (!interfaceType.isInterface()) {
            throw new IllegalArgumentException(interfaceType.getName() + " bir arayüz (interface) olmalı");
        }
        if (isWoven(target)) {
            return target; // çift örmeyi önler
        }
        InvocationHandler handler = new AopInvocationHandler(target, this);
        return (T) Proxy.newProxyInstance(interfaceType.getClassLoader(),
                new Class<?>[]{interfaceType}, handler);
    }

    /** Verilen metoda uygulanacak aspect'ler, dıştan içe sıralı. */
    List<Aspect> aspectsFor(String className, Method method) {
        List<Aspect> matching = new ArrayList<>();
        for (Aspect aspect : aspects) {
            if (aspect.appliesTo(className, method)) {
                matching.add(aspect);
            }
        }
        return matching;
    }

    /** Nesne bu çatı tarafından örülmüş bir proxy mi? */
    public static boolean isWoven(Object object) {
        return object != null && Proxy.isProxyClass(object.getClass())
                && Proxy.getInvocationHandler(object) instanceof AopInvocationHandler;
    }

    /** Proxy'nin arkasındaki asıl nesneyi döndürür (aspect'siz çağrı için; ör. benchmark). */
    @SuppressWarnings("unchecked")
    public static <T> T unwrap(T object) {
        if (!isWoven(object)) {
            return object;
        }
        return (T) ((AopInvocationHandler) Proxy.getInvocationHandler(object)).getTarget();
    }
}
