# R8 规则（release 构建）
# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.xiaoya.growth.**$$serializer { *; }
-keep class com.xiaoya.growth.**$Companion { *; }

# Room
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * { @androidx.room.* <methods>; }

# 引擎与数据层反射入口
-keep class com.xiaoya.growth.engine.** { *; }

# 枚举 valueOf
-keepclassmembers enum * { *; }

# 保留行号，便于定位崩溃
-keepattributes SourceFile,LineNumberTable
