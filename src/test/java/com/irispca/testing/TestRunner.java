package com.irispca.testing;

import com.irispca.AopCoreTest;
import com.irispca.AspectsTest;
import com.irispca.DataLoaderTest;
import com.irispca.PcaTest;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Harici kütüphane gerektirmeyen basit test çalıştırıcı.
 *
 * <p>Verilen sınıflardaki {@link Test} işaretli metodları reflection ile bulur,
 * her test için sınıfın yeni bir örneğini oluşturur ve metodu çağırır. Hata
 * fırlatmayan test başarılı sayılır. Herhangi bir test başarısızsa çıkış kodu 1 olur.</p>
 */
public final class TestRunner {

    private static final List<Class<?>> TEST_CLASSES =
            List.of(AopCoreTest.class, PcaTest.class, DataLoaderTest.class, AspectsTest.class);

    private TestRunner() {
    }

    public static void main(String[] args) {
        // Testler sırasında aspect logları konsolu doldurmasın.
        Logger root = Logger.getLogger("iris");
        root.setUseParentHandlers(false);
        root.setLevel(Level.OFF);

        int passed = 0;
        List<String> failures = new ArrayList<>();
        long start = System.nanoTime();
        for (Class<?> testClass : TEST_CLASSES) {
            System.out.println(testClass.getSimpleName());
            Method[] methods = testClass.getDeclaredMethods();
            Arrays.sort(methods, Comparator.comparing(Method::getName));
            for (Method method : methods) {
                if (!method.isAnnotationPresent(Test.class)) {
                    continue;
                }
                try {
                    Object instance = testClass.getDeclaredConstructor().newInstance();
                    method.invoke(instance);
                    passed++;
                    System.out.println("  [OK]    " + method.getName());
                } catch (InvocationTargetException e) {
                    Throwable cause = e.getCause();
                    failures.add(testClass.getSimpleName() + "." + method.getName() + ": " + cause);
                    System.out.println("  [HATA]  " + method.getName() + " -> " + cause);
                } catch (ReflectiveOperationException e) {
                    failures.add(testClass.getSimpleName() + "." + method.getName() + ": " + e);
                    System.out.println("  [HATA]  " + method.getName() + " -> " + e);
                }
            }
        }
        double seconds = (System.nanoTime() - start) / 1e9;
        System.out.printf("%n%d test, %d başarılı, %d başarısız (%.2f sn)%n",
                passed + failures.size(), passed, failures.size(), seconds);
        failures.forEach(f -> System.out.println("  - " + f));
        System.exit(failures.isEmpty() ? 0 : 1);
    }
}
