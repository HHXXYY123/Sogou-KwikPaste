package local.kwikpaste.sogou;

import io.github.libxposed.api.XposedModule;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Adapter for Sogou 20.21.1 (2661). All repository writes use Sogou's own API. */
final class SogouClipboard {
    static final long VERSION = 2661;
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
