# MobileHub Android SDK ProGuard rules
# These rules are applied to apps that consume this SDK (consumerProguardFiles)

# Keep all public SDK API classes
-keep public class dev.mobilehub.sdk.MobileHub { *; }
-keep public class dev.mobilehub.sdk.crashes.Crashes { *; }
-keep public class dev.mobilehub.sdk.analytics.Analytics { *; }
-keep public class dev.mobilehub.sdk.core.Config { *; }
-keep public class dev.mobilehub.sdk.core.Config$Builder { *; }
-keep public abstract class dev.mobilehub.sdk.services.MobileHubService { *; }

# Keep exception class names for readable crash reports
-keepnames class * extends java.lang.Exception
-keepnames class * extends java.lang.RuntimeException
-keepnames class * extends java.lang.Error

# Keep stack trace line numbers
-keepattributes SourceFile,LineNumberTable

# OkHttp (must not be obfuscated for network diagnostics)
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
