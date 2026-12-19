-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

-dontwarn androidx.compose.ui.tooling.**

# Coroutines: fully keep the ServiceLoader-registered factory & handler interfaces.
-keep class kotlinx.coroutines.internal.MainDispatcherFactory { *; }
-keep class kotlinx.coroutines.CoroutineExceptionHandler { *; }
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-keepclassmembers class kotlin.coroutines.SafeContinuation {
    volatile <fields>;
}
-dontwarn java.lang.instrument.ClassFileTransformer
-dontwarn sun.misc.SignalHandler
-dontwarn java.lang.management.**

# DataStore Preferences (protobuf-lite)
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# kotlinx.serialization
-keepclassmembers @kotlinx.serialization.Serializable class com.tasri.calculator.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
    static ** INSTANCE;
}
-keep,includedescriptorclasses class com.tasri.calculator.**$$serializer { *; }
-dontwarn kotlinx.serialization.**

# Enums persisted by name
-keepclassmembers enum com.tasri.calculator.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}