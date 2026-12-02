# The game's own code is kept whole and unrenamed: saves, assets and a few test hooks reach classes by name, and the crash
# log stays readable. R8 still shrinks and optimises the libraries (Compose, coroutines, serialization, Coil).
-keep class dev.uem.em.** { *; }
-dontobfuscate
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class dev.uem.em.** { *** Companion; }
-keepclasseswithmembers class dev.uem.em.** { kotlinx.serialization.KSerializer serializer(...); }
