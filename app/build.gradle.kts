plugins { id("com.android.application") }

android {
    namespace = "local.kwikpaste.sogou"
    compileSdk = 37
    defaultConfig {
        applicationId = "local.kwikpaste.sogou"
        minSdk = 26
        targetSdk = 37
        versionCode = 5
        versionName = "0.2.1"
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols.add("**/libwetype_jni.so")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    compileOnly("io.github.libxposed:api:102.0.0")
    implementation("io.github.libxposed:service:102.0.0")
    compileOnly("androidx.annotation:annotation:1.9.1")
}

val requireWorker by tasks.registering {
    doLast {
        check(file("src/main/jniLibs/arm64-v8a/libwetype_jni.so").isFile) {
            "Run build-worker.sh before building the APK"
        }
    }
}
tasks.named("preBuild").configure { dependsOn(requireWorker) }
