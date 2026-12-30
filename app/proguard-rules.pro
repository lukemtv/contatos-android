# Orion Contacts — keep rules.

# kotlinx.serialization: keep generated serializers for our @Serializable models.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.orion.contacts.** {
    *** Companion;
}
-keepclasseswithmembers class com.orion.contacts.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room generated implementations are referenced by reflection through Room.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# ZXing core (QR generation) uses optional AWT classes that are absent on Android.
-dontwarn java.awt.**
-dontwarn javax.imageio.**
