# Add project specific ProGuard rules here.
# Keep Compose reflection and stability
-keepclassmembers class * extends androidx.compose.ui.node.LayoutNode { *; }

# Keep Room entities and DAOs
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Modelos y entidades: se leen por reflexión/JSON en algunos puntos
-keep class com.example.data.model.** { *; }
-keep class com.example.data.local.*Entity { *; }
-keep class com.example.data.local.*EntitiesKt { *; }

# Keep JSch SSH classes
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**

# Jsoup: solo avisos, R8 puede reducirlo
-dontwarn org.jsoup.**

# Optimize R8
-repackageclasses ''
-allowaccessmodification
-dontwarn java.lang.invoke.**


