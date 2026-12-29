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
    @FunctionalInterface interface ImageAction { boolean show() throws ReflectiveOperationException; }
    private record Pending(String text, ImageAction image, long createdAt) {}
    private Pending pending;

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
        // 2680: a()/b9(...); 2682: b()/c9(...). Both old names were reused.
        factory = findFactory(loader, api);
        notify = uniqueMethod(api, false, void.class, int.class, int.class, String.class);
        Method binding = controller.getDeclaredMethod("a", view);
        Method nativeNotify = implementation.getDeclaredMethod(notify.getName(), notify.getParameterTypes());
        bound = controller.getDeclaredField("b");
        require(api.isInterface() && viewApi.isInterface() && api.isAssignableFrom(implementation));
        require(viewApi.isAssignableFrom(view));
        check(singleton, true, controller);
        check(timestamp, false, void.class);
        check(binding, false, void.class);
        check(nativeNotify, false, void.class);
        require(Modifier.isPublic(nativeNotify.getModifiers()) && !Modifier.isAbstract(nativeNotify.getModifiers()));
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

    void committed(String text) { enqueue(new Pending(text, null, clock.getAsLong())); }

    void image(ImageAction action) { enqueue(new Pending(null, action, clock.getAsLong())); }

    void discardImage() {
        dispatch.accept(() -> { if (pending != null && pending.image() != null) pending = null; });
    }

    private void enqueue(Pending item) {
        dispatch.accept(() -> {
            try {
                if (!gate.getAsBoolean()) { pending = null; return; }
                pending = item;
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
            Pending item = pending;
            pending = null; // Consume before notifying: rebinds and our own hook cannot resurrect it.
            if (item.image() != null) {
                long age = clock.getAsLong() - item.createdAt();
                if (age >= 0 && age < 120_000 && !item.image().show())
                    log.accept("Sogou local image declined");
                return;
            }
            Object service = factory.invoke(null);
            if (service == null) throw new IllegalStateException();
            timestamp.invoke(controller, clock.getAsLong());
            notify.invoke(service, 1, 4, item.text());
        } catch (Exception | LinkageError failure) { failed(failure); }
    }

    private void failed(Throwable failure) {
        pending = null;
        log.accept("Sogou candidate notification failed: " + failure.getClass().getSimpleName());
    }

    // 2683 moved the singleton accessor to another generated class.
    private static Method findFactory(ClassLoader loader, Class<?> api) throws NoSuchMethodException {
        Method found = null;
        for (String owner : new String[]{"com.caverock.androidsvg.c", "com.bumptech.glide.load.engine.g"}) {
            Class<?> type;
            try { type = loader.loadClass(owner); }
            catch (ClassNotFoundException absent) { continue; }
            for (Method method : type.getDeclaredMethods()) {
                if (method.getReturnType() != api || method.getParameterCount() != 0
                        || !Modifier.isStatic(method.getModifiers()) || !Modifier.isPublic(method.getModifiers())) continue;
                require(found == null);
                found = method;
            }
        }
        if (found == null) throw new NoSuchMethodException("clipboard factory");
        return found;
    }

    private static Method uniqueMethod(Class<?> owner, boolean isStatic, Class<?> result,
                                       Class<?>... parameters) throws NoSuchMethodException {
        Method match = null;
        for (Method method : owner.getDeclaredMethods()) {
            int flags = method.getModifiers();
            if (!Modifier.isPublic(flags) || Modifier.isStatic(flags) != isStatic
                    || method.getReturnType() != result
                    || !java.util.Arrays.equals(method.getParameterTypes(), parameters)) continue;
            require(match == null); // Ambiguous: leave native suggestions untouched.
            match = method;
        }
        if (match == null) throw new NoSuchMethodException(owner.getName());
        return match;
    }

    private static void check(Method method, boolean isStatic, Class<?> result)
            throws NoSuchMethodException {
        require(Modifier.isStatic(method.getModifiers()) == isStatic && method.getReturnType() == result);
    }

    private static void require(boolean valid) throws NoSuchMethodException {
        if (!valid) throw new NoSuchMethodException("candidate contract");
    }
}
