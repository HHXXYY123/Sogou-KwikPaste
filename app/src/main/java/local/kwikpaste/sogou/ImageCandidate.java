package local.kwikpaste.sogou;

import android.content.ClipData;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** Invoke only Sogou's local image interceptor. It checks the URI and size,
 * selects its own candidate source and owns the preview and all user actions. */
final class ImageCandidate {
    private final Constructor<?> create;
    private final Method accept;

    ImageCandidate(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> type = loader.loadClass("com.sogou.clipboard.interceptor.b");
        Class<?> contract = loader.loadClass("com.sogou.bu.system.clipboard.a");
        if (!contract.isInterface() || !contract.isAssignableFrom(type))
            throw new NoSuchMethodException("local image contract");
        create = type.getConstructor();
        accept = type.getDeclaredMethod("a", ClipData.class);
        int flags = accept.getModifiers();
        if (accept.getReturnType() != boolean.class || !Modifier.isPublic(flags)
                || Modifier.isStatic(flags) || Modifier.isAbstract(flags)
                || contract.getMethod("a", ClipData.class).getReturnType() != boolean.class)
            throw new NoSuchMethodException("local image method");
    }

    boolean offer(ClipData clip) throws ReflectiveOperationException {
        return Boolean.TRUE.equals(accept.invoke(create.newInstance(), clip));
    }
}
