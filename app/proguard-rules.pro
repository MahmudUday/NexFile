# NexFile R8 rules for the libraries used by the Tools tab.

# Zip4j (password protected ZIP)
-keep class net.lingala.zip4j.** { *; }
-dontwarn net.lingala.zip4j.**

# Apache Commons Compress (7Z, TAR, GZIP, BZIP2, XZ)
-keep class org.apache.commons.compress.** { *; }
-dontwarn org.apache.commons.compress.**
-dontwarn org.tukaani.xz.**
-dontwarn org.brotli.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.xerial.snappy.**
-dontwarn org.mozilla.javascript.**
-dontwarn org.osgi.**
-dontwarn aQute.**
-dontwarn io.netty.**
-dontwarn org.apache.hadoop.**
-dontwarn javax.annotation.**

# Junrar (RAR, including RAR5)
-keep class com.github.junrar.** { *; }
-dontwarn com.github.junrar.**

# ZXing QR codes
-keep class com.google.zxing.** { *; }

# AndroidX Biometric
-keep class androidx.biometric.** { *; }

# Logging facade used by archive libraries
-dontwarn org.slf4j.**
