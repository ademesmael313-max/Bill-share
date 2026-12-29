# Hearth ProGuard rules.
# Keep Room, Hilt, and serialization models.
-keep class androidx.room.** { *; }
-keep class com.hearth.core.database.** { *; }
-keep class com.hearth.domain.model.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes *Annotation*
