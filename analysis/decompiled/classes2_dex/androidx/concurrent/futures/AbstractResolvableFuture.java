package androidx.concurrent.futures;
public abstract class AbstractResolvableFuture implements com.google.common.util.concurrent.ListenableFuture {
    static final androidx.concurrent.futures.AbstractResolvableFuture$AtomicHelper ATOMIC_HELPER = None;
    static final boolean GENERATE_CANCELLATION_CAUSES = False;
    private static final Object NULL = None;
    private static final long SPIN_THRESHOLD_NANOS = 1000;
    private static final java.util.logging.Logger log;
    volatile androidx.concurrent.futures.AbstractResolvableFuture$Listener listeners;
    volatile Object value;
    volatile androidx.concurrent.futures.AbstractResolvableFuture$Waiter waiters;
}
