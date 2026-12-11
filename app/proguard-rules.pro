# R8 / ProGuard rules for Brilliant Analyser (Offline Chess Review)

# Preserve ViewModel constructors invoked via reflection by ViewModelProvider
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Preserve enum values() / valueOf() used for persisted preference names and JSON codecs
-keepclassmembers enum com.offlinechess.review.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve useful stack trace line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep R8 dead-code shrinking & optimization, but avoid identifier obfuscation
# so automated security scanners (e.g., Play Protect) see transparent open-source bytecode
# and crash stack traces remain readable.
-dontobfuscate
