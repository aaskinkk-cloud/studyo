# 4.63+ (R8 kod küçültme): yalnız kullanılmayan kod atılır; adlar değiştirilmez (yerel kitaplıklar ve JNA adla erişir).
-dontobfuscate
# Eksik isteğe bağlı bağımlılıklar (commons-compress: xz/zstd/brotli/asm/osgi, JNA: java.awt) derlemeyi durdurmasın
-ignorewarnings

# Sesli okuyucu — sherpa-onnx: C++ tarafı sınıf ve alanlara adla erişir
-keep class com.k2fsa.sherpa.onnx.** { *; }
# Otomatik altyazı — Vosk + JNA: yerel kitaplık arayüzleri ve yapı alanları adla eşlenir
-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
# Ses modeli arşivini açma (commons-compress)
-keep class org.apache.commons.compress.** { *; }
# Televizyonda izle — Cast ayar sınıfı manifestte adla verilir
-keep class app.studyo.android.CastAyar { *; }
# Yerel (native) yöntemli bütün sınıflar
-keepclasseswithmembernames,includedescriptorclasses class * { native <methods>; }
# Kayıtlı proje/ayar verisi (kotlinx.serialization)
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers @kotlinx.serialization.Serializable class ** { *** Companion; *; }
-keepclassmembers enum * { *; }
# 4.67 KÖK NEDEN (Seslendirme olarak ekle / Dinle'de çökme): sherpa-onnx C++ tarafı geri çağrının "invoke([F)Ljava/lang/Integer;"
# yöntemini adla arıyor; R8 bu yöntemi köprüye gömüp sildiği için yerel kod yöntemi bulamayıp uygulamayı kapatıyordu.
-keep class app.studyo.android.GeriCagri { *; }
-keepclassmembers class * implements kotlin.jvm.functions.Function1 { public java.lang.Integer invoke(float[]); }
# 5.62 kişi kesme motoru — ONNX Runtime: yerel köprü Java sınıflarını ve kurucularını adla arar
-keep class ai.onnxruntime.** { *; }
