package local.kwikpaste.sogou;

import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Optional UI notification only; never reads or writes the system clipboard or repository. */
final class SogouCandidate {
    private final Method singleton, timestamp, factory, notify;
    private final Field bound;
    private final Consumer<Runnable> dispatch;
    private final LongSupplier clock;
    private final BooleanSupplier gate;
    private final Consumer<String> log;
    // Accessed exclusively through the main-thread dispatcher.
    private String pending;

    SogouCandidate(XposedModule module, ClassLoader loader, Consumer<Runnable> dispatch,
                   LongSupplier clock, BooleanSupplier gate, Consumer<String> log)
            throws ReflectiveOperationException {
        this.dispatch = dispatch;
        this.clock = clock;
        this.gate = gate;
        this.log = log;
        Class<?> controller = loader.loadClass("com.sogou.clipboard.candidate.a");
        Class<?> view = loader.loadClass("com.sohu.inputmethod.sogou.clipboard.c");
        Class<?> viewApi = loader.loadClass("com.sogou.clipboard.api.b");
        Class<?> api = loader.loadClass("com.sogou.clipboard.api.d");
        Class<?> implementation = loader.loadClass("com.sogou.clipboard.candidate.b");
        singleton = controller.getDeclaredMethod("h");
        timestamp = controller.getDeclaredMethod("u", long.class);
        factory = loader.loadClass("com.caverock.androidsvg.c").getDeclaredMethod("a");
        notify = api.getDeclaredMethod("b9", int.class, int.class, String.class);
        Method binding = controller.getDeclaredMethod("a", view);
        Method nativeNotify = implementation.getDeclaredMethod("b9", int.class, int.class, String.class);
        bound = controller.getDeclaredField("b");
        require(api.isInterface() && viewApi.isInterface() && api.isAssignableFrom(implementation));
        require(viewApi.isAssignableFrom(view));
        check(singleton, true, controller);
        check(timestamp, false, void.class);
        check(factory, true, api);
        check(notify, false, void.class);
        check(binding, false, void.class);
        check(nativeNotify, false, void.class);
        require(!Modifier.isStatic(bound.getModifiers()) && bound.getType() == viewApi);
        singleton.setAccessible(true);
        timestamp.setAccessible(true);
        factory.setAccessible(true);
        notify.setAccessible(true);
        bound.setAccessible(true);
        // Resolve every contract before installing either optional hook.
        module.hook(nativeNotify).setId("sogou_candidate_native")
                .setExceptionMode(XposedModule.ExceptionMode.PROTECTIVE).intercept(chain -> {
                    // Enqueue before proceed so a native notification wins over an older remote pending.
                    dispatch.accept(() -> pending = null);
                    return chain.proceed();
                });
        module.hook(binding).setId("sogou_candidate_bound")
                .setExceptionMode(XposedModule.ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Object result = chain.proceed();
                    dispatch.accept(this::replay);
                    return result;
                });
    }

    void committed(String text) {
        dispatch.accept(() -> {
            try {
                if (!gate.getAsBoolean()) { pending = null; return; }
                pending = text;
                replay();
            } catch (Exception | LinkageError failure) { failed(failure); }
        });
    }

    void discard() { dispatch.accept(() -> pending = null); }

    private void replay() {
        try {
            if (!gate.getAsBoolean()) { pending = null; return; }
            if (pending == null) return;
            Object controller = singleton.invoke(null);
            if (bound.get(controller) == null) return;
            String text = pending;
            pending = null; // Consume before notifying: rebinds and our own hook cannot resurrect it.
            Object service = factory.invoke(null);
            if (service == null) throw new IllegalStateException();
            timestamp.invoke(controller, clock.getAsLong());
            notify.invoke(service, 1, 4, text);
        } catch (Exception | LinkageError failure) { failed(failure); }
    }

    private void failed(Throwable failure) {
        pending = null;
        log.accept("Sogou candidate notification failed: " + failure.getClass().getSimpleName());
    }

    private static void check(Method method, boolean isStatic, Class<?> result)
            throws NoSuchMethodException {
        require(Modifier.isStatic(method.getModifiers()) == isStatic && method.getReturnType() == result);
    }

    private static void require(boolean valid) throws NoSuchMethodException {
        if (!valid) throw new NoSuchMethodException("candidate contract");
    }
}
