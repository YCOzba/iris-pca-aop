package com.irispca.aop;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * O anda çalışan örülmüş çağrıların yığını (thread başına).
 *
 * <p>İç içe çağrıların derinliğini hesaplamak ve log formatlayıcılarının her
 * satıra {@code call_id} ile metod adını ekleyebilmesi için kullanılır
 * (SLF4J'deki MDC'nin basit bir karşılığı).</p>
 */
public final class CallContext {

    private static final AtomicLong SEQUENCE = new AtomicLong();
    private static final ThreadLocal<Deque<JoinPoint>> STACK = ThreadLocal.withInitial(ArrayDeque::new);

    private CallContext() {
    }

    static long nextCallId() {
        return SEQUENCE.incrementAndGet();
    }

    static int depth() {
        return STACK.get().size();
    }

    static void push(JoinPoint jp) {
        STACK.get().push(jp);
    }

    static void pop() {
        STACK.get().pop();
    }

    /** Şu anda çalışan en içteki çağrı; yoksa null. */
    public static JoinPoint current() {
        return STACK.get().peek();
    }
}
