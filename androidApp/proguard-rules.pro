# JSch loads ciphers, key exchanges and signatures by class name.
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**
-dontwarn org.ietf.jgss.**
-dontwarn org.newsclub.net.unix.**
-dontwarn com.sun.jna.**
-dontwarn org.apache.logging.log4j.**
-dontwarn org.slf4j.**

# BouncyCastle provides the modern SSH algorithms on older Android versions.
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# Ktor and OkHttp optional dependencies.
-dontwarn io.ktor.**
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn java.lang.management.**
