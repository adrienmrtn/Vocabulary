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

# WorkManager (used by the Home Screen widget) keeps its jobs in a Room
# database that Room creates by reflection from the generated "_Impl" class.
# R8 removed that class's constructor, and the release build crashed at
# launch ("Failed to create an instance of androidx.work.impl.WorkDatabase").
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
