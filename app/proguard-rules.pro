# Hearth R8/ProGuard rules.
# Keep reflection-based Room, Hilt, serialization, Firebase, and WorkManager APIs.
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes *Annotation*

-keep class androidx.room.** { *; }
-keep class androidx.sqlite.** { *; }
-keep class androidx.work.** { *; }
-keep class com.hearth.core.database.** { *; }
-keep class com.hearth.domain.model.** { *; }
-keep class com.hearth.di.** { *; }

# Kotlin serialization reflects on model constructors and serializers.
-keep @kotlinx.serialization.Serializable class ** { *; }
-keepclassmembers class ** {
    @kotlinx.serialization.* *;
}
-keep class kotlinx.serialization.** { *; }

# Hilt generates factories/members injectors and reflects at runtime.
-keep class dagger.** { *; }
-keep class javax.inject.** { *; }
-keep class dagger.hilt.** { *; }
-keep class **_*Factory { *; }
-keep class **_*MembersInjector { *; }
-keep class **_HiltModules { *; }

# Firebase and Play services use reflection and generated APIs.
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
