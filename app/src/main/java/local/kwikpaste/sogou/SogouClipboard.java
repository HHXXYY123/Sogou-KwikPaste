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
        Contract contract = verifyContract(loader);
        callbackType = contract.callbackType();
        getRepository = contract.getRepository();
        insert = contract.insert();
        panelCallback = contract.panelCallback();
        Method enter = contract.enter();
        Method exit = contract.exit();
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

    private record Contract(Class<?> callbackType, Method getRepository, Method insert,
                            Field panelCallback, Method enter, Method exit) {}

    private static Contract verifyContract(ClassLoader loader) throws ReflectiveOperationException {
        NoSuchMethodException unavailable = new NoSuchMethodException(
                "incompatible Sogou clipboard repositories: utils.j, utils.i");
        // Both names are confirmed layouts, not a heuristic scan of obfuscated classes.
        for (String name : new String[]{"com.sogou.clipboard.repository.utils.j",
                "com.sogou.clipboard.repository.utils.i"}) {
            try {
                Class<?> repository = loader.loadClass(name);
                Class<?> callbackType = loader.loadClass("com.sogou.clipboard.api.a");
                Class<?> panel = loader.loadClass("com.sogou.clipboard.viewmodel.ClipboardViewModel");
                Method getRepository = repository.getDeclaredMethod("y");
                Method insert = repository.getDeclaredMethod("z", String.class, callbackType);
                Field panelCallback = panel.getDeclaredField("e");
                Method enter = panel.getDeclaredMethod("v");
                Method exit = panel.getDeclaredMethod("x");
                Class<?> item = loader.loadClass("com.sogou.clipboard.api.bean.a");
                Method failure = callbackType.getDeclaredMethod("a", int.class);
                Method completion = callbackType.getDeclaredMethod("b", item);
                Method listing = callbackType.getDeclaredMethod("c", int.class, java.util.List.class);
                if (!callbackType.isInterface() || !callbackType.isAssignableFrom(panelCallback.getType())
                        || Modifier.isStatic(panelCallback.getModifiers())
                        || !Modifier.isStatic(getRepository.getModifiers())
                        || getRepository.getReturnType() != repository) {
                    throw new NoSuchMethodException("incompatible Sogou clipboard repository: " + name);
                }
                for (Method method : new Method[]{insert, failure, completion, listing, enter, exit}) {
                    if (Modifier.isStatic(method.getModifiers()) || method.getReturnType() != void.class) {
                        throw new NoSuchMethodException("incompatible Sogou clipboard method: " + method);
                    }
                }
                panelCallback.setAccessible(true);
                return new Contract(callbackType, getRepository, insert, panelCallback, enter, exit);
            } catch (ReflectiveOperationException error) {
                unavailable.addSuppressed(error);
            }
        }
        throw unavailable;
    }

    String repositoryClassName() {
        return getRepository.getDeclaringClass().getName();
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
