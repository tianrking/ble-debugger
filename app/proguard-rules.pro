# Preserve annotations and generic signatures
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Keep all BLE Debugger model classes
-keep class eu.w0x7ce.bledebugger.core.model.** { *; }

# kotlinx.serialization keep rules (required for R8 minified release builds)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class eu.w0x7ce.bledebugger.**$$serializer { *; }
-keepclassmembers class eu.w0x7ce.bledebugger.** {
    *** Companion;
}
-keepclasseswithmembers class eu.w0x7ce.bledebugger.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve enum values() / valueOf() for @Serializable enums and lookups
-keepclassmembers enum eu.w0x7ce.bledebugger.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve reflection target for BluetoothGatt.refresh()
-keepclassmembers class android.bluetooth.BluetoothGatt {
    public boolean refresh();
}
