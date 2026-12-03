# The app's models are read from and written to JSON (the catalogues, the
# member's state, Supabase): their generated serializers must stay.
-keepattributes *Annotation*, InnerClasses, Signature
-keepclassmembers @kotlinx.serialization.Serializable class com.vikstudios.bovary.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.vikstudios.bovary.**$$serializer { *; }

# Optional logging that Ktor refers to but the app does not ship.
-dontwarn org.slf4j.**
