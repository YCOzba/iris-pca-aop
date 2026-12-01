package com.irispca;

import com.irispca.aop.Aspect;
import com.irispca.aop.AspectWeaver;
import com.irispca.aop.Invocation;
import com.irispca.aop.JoinPoint;
import com.irispca.aop.Pointcut;
import com.irispca.testing.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.irispca.testing.Assert.assertEquals;
import static com.irispca.testing.Assert.assertFalse;
import static com.irispca.testing.Assert.assertThrows;
import static com.irispca.testing.Assert.assertTrue;

/** AOP çatısının (Pointcut, Aspect, AspectWeaver, JoinPoint) testleri. */
public class AopCoreTest {

    /** Test için basit bir iş arayüzü. */
    public interface Calculator {
        int add(int a, int b);

        int fail();

        Calculator self();

        int nested();

        int getValue();
    }

    /** Arayüzün aspect'siz uygulaması. */
    public static class SimpleCalculator implements Calculator {
        Calculator inner;

        @Override
        public int add(int a, int b) {
            return a + b;
        }

        @Override
        public int fail() {
            throw new IllegalStateException("bilerek");
        }

        @Override
        public Calculator self() {
            return this;
        }

        @Override
        public int nested() {
            return inner.add(1, 1);
        }

        @Override
        public int getValue() {
            return 7;
        }
    }

    /** Çağrıları bir listeye yazan aspect. */
    static class RecordingAspect extends Aspect {
        private final int order;
        private final List<String> events;

        RecordingAspect(int order, List<String> events, Pointcut pointcut) {
            super(pointcut);
            this.order = order;
            this.events = events;
        }

        @Override
        public int order() {
            return order;
        }

        @Override
        public void before(JoinPoint jp) {
            events.add("before" + order + ":" + jp.getMethodName() + "@" + jp.getDepth());
        }

        @Override
        public void afterReturning(JoinPoint jp) {
            events.add("return" + order);
        }

        @Override
        public void afterThrowing(JoinPoint jp) {
            events.add("throw" + order + ":" + jp.getException().getMessage());
        }

        @Override
        public void after(JoinPoint jp) {
            events.add("after" + order);
        }
    }

    @Test
    public void pointcutMatchesGlobPatterns() {
        assertTrue(Pointcut.of("PCA.*").matches("PCA.fit"), "PCA.* PCA.fit'i seçmeli");
        assertFalse(Pointcut.of("PCA.*").matches("IrisDataLoader.load"), "başka sınıf seçilmemeli");
        assertTrue(Pointcut.of("*.load*").matches("IrisDataLoader.loadBuiltin"), "load* öneki eşleşmeli");
        Pointcut noGetters = Pointcut.all().excluding("*.get*");
        assertFalse(noGetters.matches("PCA.getMean"), "getter hariç tutulmalı");
        assertTrue(noGetters.matches("PCA.fit"), "diğer metodlar seçilmeli");
    }

    @Test
    public void aspectsRunInOrderAndUnwindInReverse() {
        List<String> events = new ArrayList<>();
        AspectWeaver weaver = new AspectWeaver(List.of(
                new RecordingAspect(30, events, null), new RecordingAspect(10, events, null),
                new RecordingAspect(20, events, null)));
        Calculator calc = weaver.weave(new SimpleCalculator(), Calculator.class);
        assertEquals(5, calc.add(2, 3));
        assertEquals(List.of("before10:add@0", "before20:add@0", "before30:add@0",
                "return30", "after30", "return20", "after20", "return10", "after10"), events);
    }

    @Test
    public void afterThrowingRunsAndExceptionPropagates() {
        List<String> events = new ArrayList<>();
        AspectWeaver weaver = new AspectWeaver(List.of(new RecordingAspect(10, events, null)));
        Calculator calc = weaver.weave(new SimpleCalculator(), Calculator.class);
        IllegalStateException error = assertThrows(IllegalStateException.class, calc::fail);
        assertEquals("bilerek", error.getMessage());
        assertEquals(List.of("before10:fail@0", "throw10:bilerek", "after10"), events);
    }

    @Test
    public void aroundAdviceCanChangeResult() {
        Aspect doubler = new Aspect(Pointcut.of("*.add")) {
            @Override
            public int order() {
                return 1;
            }

            @Override
            public Object around(JoinPoint jp, Invocation next) throws Throwable {
                return (Integer) next.proceed() * 2;
            }
        };
        Calculator calc = new AspectWeaver(List.of(doubler)).weave(new SimpleCalculator(), Calculator.class);
        assertEquals(10, calc.add(2, 3));
    }

    @Test
    public void pointcutLimitsWhichMethodsAreIntercepted() {
        List<String> events = new ArrayList<>();
        AspectWeaver weaver = new AspectWeaver(List.of(
                new RecordingAspect(10, events, Pointcut.all().excluding("*.get*"))));
        Calculator calc = weaver.weave(new SimpleCalculator(), Calculator.class);
        assertEquals(7, calc.getValue());
        assertTrue(events.isEmpty(), "getter yakalanmamalı");
        calc.toString();
        assertTrue(events.isEmpty(), "Object metodları yakalanmamalı");
    }

    @Test
    public void methodReturningThisReturnsProxy() {
        Calculator calc = new AspectWeaver(List.of()).weave(new SimpleCalculator(), Calculator.class);
        assertTrue(AspectWeaver.isWoven(calc.self()), "zincirleme çağrılar da proxy üzerinden gitmeli");
    }

    @Test
    public void unwrapReturnsOriginalTarget() {
        SimpleCalculator target = new SimpleCalculator();
        Calculator calc = new AspectWeaver(List.of()).weave(target, Calculator.class);
        assertTrue(AspectWeaver.isWoven(calc), "proxy olmalı");
        assertTrue(AspectWeaver.unwrap(calc) == target, "asıl nesne dönmeli");
        assertFalse(AspectWeaver.isWoven(target), "asıl nesne proxy değil");
    }

    @Test
    public void weavingRequiresInterface() {
        assertThrows(IllegalArgumentException.class,
                () -> new AspectWeaver(List.of()).weave(new SimpleCalculator(), SimpleCalculator.class));
    }

    @Test
    public void joinPointExposesArgumentNames() {
        List<Map<String, Object>> captured = new ArrayList<>();
        Aspect capture = new Aspect(null) {
            @Override
            public int order() {
                return 1;
            }

            @Override
            public void before(JoinPoint jp) {
                captured.add(jp.getArgumentsByName());
            }
        };
        Calculator calc = new AspectWeaver(List.of(capture)).weave(new SimpleCalculator(), Calculator.class);
        calc.add(4, 5);
        assertEquals(Map.of("a", 4, "b", 5), captured.get(0));
    }

    @Test
    public void nestedWovenCallsHaveIncreasingDepth() {
        List<String> events = new ArrayList<>();
        AspectWeaver weaver = new AspectWeaver(List.of(new RecordingAspect(10, events, null)));
        SimpleCalculator outer = new SimpleCalculator();
        outer.inner = weaver.weave(new SimpleCalculator(), Calculator.class);
        Calculator proxy = weaver.weave(outer, Calculator.class);
        assertEquals(2, proxy.nested());
        assertEquals("before10:nested@0", events.get(0));
        assertEquals("before10:add@1", events.get(1));
    }
}
