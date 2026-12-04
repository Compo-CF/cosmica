# kotlinx.serialization: keep generated serializers for the save file (GameState and friends).
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.compofelice.cosmica.** { *** Companion; }
-keepclasseswithmembers class com.compofelice.cosmica.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.compofelice.cosmica.**$$serializer { *; }
