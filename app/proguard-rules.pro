-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
-dontwarn com.android.org.conscrypt.**
-dontwarn org.apache.harmony.xnet.provider.jsse.**

# 스택 트레이스의 줄 번호는 유지하고 소스 파일명은 일반 이름으로 바꾼다.
-renamesourcefileattribute SourceFile
