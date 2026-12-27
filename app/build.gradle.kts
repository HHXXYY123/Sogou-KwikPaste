plugins { id("com.android.application") }

android {
    namespace = "local.kwikpaste.sogou"
    compileSdk = 37
    defaultConfig {
        applicationId = "local.kwikpaste.sogou"
        minSdk = 26
        targetSdk = 37
        versionCode = 10
        versionName = "0.2.6"
    }
    buildTypes {
        getByName("release") {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            // Preserve cover-install compatibility with the existing private distribution.
            // Release optimization and certificate identity are independent decisions.
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    sourceSets.getByName("main").assets.directories.add(layout.buildDirectory.dir("generated/legalAssets").get().asFile.absolutePath)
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
val syncLegalNotices by tasks.registering(Sync::class) {
    from(rootProject.layout.projectDirectory) {
        include("LICENSE", "THIRD_PARTY_NOTICES.md", "licenses/**")
    }
    into(layout.buildDirectory.dir("generated/legalAssets/legal"))
}
tasks.named("preBuild").configure { dependsOn(requireWorker, syncLegalNotices) }
