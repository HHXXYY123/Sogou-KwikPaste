package local.kwikpaste.sogou;

import io.github.libxposed.api.XposedModule;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Match the repository and panel contract instead of rejecting every IME update. */
final class SogouClipboard {
    private final Class<?> callbackType;
    private final Method getRepository;
    private final Method insert;
    private final Field panelCallback;
    private final ThreadLocal<Boolean> remoteInsert = new ThreadLocal<>();
    private volatile WeakReference<Object> openPanel = new WeakReference<>(null);

    SogouClipboard(XposedModule module, ClassLoader loader, BooleanSupplier capture,
                   Consumer<String> committed) throws ReflectiveOperationException {
        Class<?> repository = loader.loadClass("com.sogou.clipboard.repository.utils.j");
        callbackType = loader.loadClass("com.sogou.clipboard.api.a");
        Class<?> panel = loader.loadClass("com.sogou.clipboard.viewmodel.ClipboardViewModel");
        getRepository = repository.getDeclaredMethod("y");
        insert = repository.getDeclaredMethod("z", String.class, callbackType);
        panelCallback = panel.getDeclaredField("e");
        panelCallback.setAccessible(true);
        Method enter = panel.getDeclaredMethod("v");
        Method exit = panel.getDeclaredMethod("x");
        verifyContract(repository, loader, enter, exit);
        module.hook(insert).setId("sogou_clipboard_entries")
                .setExceptionMode(XposedModule.ExceptionMode.PROTECTIVE).intercept(chain -> {
                    String text = (String) chain.getArg(0);
                    if (Boolean.TRUE.equals(remoteInsert.get()) || !capture.getAsBoolean()
                            || !ClipboardRules.eligible(text, false, false)) return chain.proceed();
                    return chain.proceed(new Object[]{text, callback(chain.getArg(1), success -> {
                        if (success) committed.accept(text);
                    })});
                });
        module.hook(enter).setId("sogou_clipboard_panel_open")
                .setExceptionMode(XposedModule.ExceptionMode.PROTECTIVE).intercept(chain -> {
                    openPanel = new WeakReference<>(chain.getThisObject());
                    return chain.proceed();
                });
        module.hook(exit).setId("sogou_clipboard_panel_close")
                .setExceptionMode(XposedModule.ExceptionMode.PROTECTIVE).intercept(chain -> {
                    if (openPanel.get() == chain.getThisObject()) openPanel.clear();
                    return chain.proceed();
                });
    }

    private void verifyContract(Class<?> repository, ClassLoader loader, Method enter, Method exit)
            throws ReflectiveOperationException {
        Class<?> item = loader.loadClass("com.sogou.clipboard.api.bean.a");
        Method completion = callbackType.getDeclaredMethod("b", item);
        if (!callbackType.isInterface() || !callbackType.isAssignableFrom(panelCallback.getType())
                || Modifier.isStatic(panelCallback.getModifiers())
                || !Modifier.isStatic(getRepository.getModifiers())
                || getRepository.getReturnType() != repository) {
            throw new NoSuchMethodException("incompatible Sogou clipboard repository");
        }
        for (Method method : new Method[]{insert, completion, enter, exit}) {
            if (Modifier.isStatic(method.getModifiers()) || method.getReturnType() != void.class) {
                throw new NoSuchMethodException("incompatible Sogou clipboard method");
            }
        }
    }

    void put(String text, Consumer<Boolean> completion) throws ReflectiveOperationException {
        Object panel = openPanel.get();
        Object delegate = panel == null ? null : panelCallback.get(panel);
        remoteInsert.set(true);
        try {
            insert.invoke(getRepository.invoke(null), text, callback(delegate, completion));
        } finally {
            remoteInsert.remove();
        }
    }

    private Object callback(Object delegate, Consumer<Boolean> completion) {
        return Proxy.newProxyInstance(callbackType.getClassLoader(), new Class<?>[]{callbackType},
                (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (method.getName()) {
                            case "hashCode" -> System.identityHashCode(proxy);
                            case "equals" -> proxy == args[0];
                            default -> "KwikPasteClipboardCallback";
                        };
                    }
                    if (delegate != null) {
                        try {
                            method.invoke(delegate, args);
                        } catch (InvocationTargetException error) {
                            throw error.getCause();
                        }
                    }
                    if (method.getName().equals("b")) completion.accept(args[0] != null);
                    return null;
                });
    }
}
