plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "app.studyo.android"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.studyo.android"   // 2.x (TWA) ile aynı: üstüne güncelleme olarak kurulur
        minSdk = 26
        targetSdk = 35
        versionCode = 1000 + (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "5.68." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
        ndk { abiFilters += listOf("arm64-v8a") }   // telefon arm64; Vosk/JNA yerel kitaplıkları yalnız bu mimaride (APK küçük kalır)
    }
    signingConfigs {
        create("okur") {
            storeFile = file("../okur.jks"); storePassword = "okurokur"; keyAlias = "okur"; keyPassword = "okurokur"
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true   // 4.64: R8 — kullanılmayan kod atılır (adlar korunur, kurallar proguard-rules.pro)
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("okur")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    lint { checkReleaseBuilds = false; abortOnError = false }
    packaging {
        resources { excludes += setOf("META-INF/*.kotlin_module", "META-INF/AL2.0", "META-INF/LGPL2.1") }
        jniLibs { pickFirsts += "**/libonnxruntime.so"; useLegacyPackaging = true }   // 4.63: yerel kitaplıklar (sesli okuyucu, silüet, altyazı) APK'da sıkıştırılır → APK ~75 MB'tan ~36 MB'a
    }
}

/* 3.x: yerel (native) uygulama. Video: Kotlin + Compose + Media3 (ExoPlayer önizleme, Transformer dışa aktarma).
   Fotoğraf ve önceki Stüdyo: aynı uygulamanın içinden Trusted Web Activity ile (Chrome) açılır. */
dependencies {
    val media3 = "1.8.1"
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.media3:media3-common:$media3")
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-transformer:$media3")
    implementation("androidx.media3:media3-effect:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.androidbrowserhelper:androidbrowserhelper:2.5.0")
    // Nesne kesme: Google ML Kit Subject Segmentation (ücretsiz, cihaz içinde; model Play Hizmetleri ile bir kez iner)
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    // 3.61: konuya göre müzik — ML Kit görüntü etiketleme (ücretsiz, cihaz içinde; model Play Hizmetleri ile)
    implementation("com.google.android.gms:play-services-mlkit-image-labeling:16.0.8")
    // 3.74: yüz turu — yüz algılama (Google Play hizmetleri, ücretsiz, cihaz içinde)
    implementation("com.google.android.gms:play-services-mlkit-face-detection:17.1.0")
    // 3.87: yüz turu ışığı için kişi silüeti (ücretsiz, model uygulamanın içinde, cihazda çalışır)
    implementation("com.google.mlkit:segmentation-selfie:16.0.0-beta6")
    // 3.93: kamerayla prompter çekimi (ücretsiz, Android Jetpack)
    val camerax = "1.4.1"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-video:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    // Otomatik altyazı: Vosk (Apache-2.0), çevrimdışı konuşma tanıma; Türkçe model uygulama içinden bir kez iner
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    implementation("com.alphacephei:vosk-android:0.3.47@aar")
    // 3.73: Televizyonda izle — Google Cast (ücretsiz Varsayılan medya alıcısı; Google TV / Chromecast)
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    // 4.02: sesli okuyucu — sherpa-onnx v1.12.40 (Apache-2.0) yerel kitaplıkları derlemede indirilir (jniLibs), ses modelinin arşivini açmak için:
    implementation("org.apache.commons:commons-compress:1.27.1")
    // 5.62: video kişi kesme modeli (assets/model/kisi.onnx) — ONNX Runtime (MIT, ücretsiz, cihaz içinde). SÜRÜM, sherpa-onnx'in getirdiği libonnxruntime.so ile AYNI olmalı
    // (v1.12.40 → 1.24.3): kitaplık tek kopya paketlenir (pickFirsts), Java köprüsü yalnız aynı sürümü yükler.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.24.3")
    // 5.64: film seslerinin derleme sırasındaki sınaması (bilgisayarda gerçek ses üretir; APK'ya girmez)
    testImplementation("com.microsoft.onnxruntime:onnxruntime:1.24.3")
    testImplementation("junit:junit:4.13.2")
}
