# Keep protobuf generated classes
-keep class com.google.protobuf.** { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
# MapLibre
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
# Retrofit/OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
# Keep data models
-keep class com.dda.livetransit.core.transit.model.** { *; }
