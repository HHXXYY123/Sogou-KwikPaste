# Loaded by name from META-INF/xposed/java_init.list, not a Java call site.
-keep class local.kwikpaste.sogou.ModuleEntry { *; }

# Static JNI export binds to this original class and method name.
-keep class local.kwikpaste.sogou.NativeTransport { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Supplied by LSPosed at runtime; deliberately compileOnly in the APK.
-dontwarn io.github.libxposed.api.**
