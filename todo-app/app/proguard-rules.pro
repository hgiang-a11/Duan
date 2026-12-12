# Giu lai ten lop cua app de crash log de doc
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Compose runtime da co rule rieng trong AAR, khong can them.
# Chi giu cac lop du lieu duoc doc/ghi bang org.json (dung reflection = khong)
-keep class com.dgnl.taskflow.data.** { *; }

# Kotlin metadata
-dontwarn kotlinx.coroutines.**

# ---------------------------------------------------------------------------
# Thu vien Anthropic (anthropic-java) va Jackson da kem rule R8 rieng trong file jar.
# Cac lop duoi day chi co tren Java may tinh, khong co tren Android. Thu vien tham chieu toi
# chung o nhung cho app khong bao gio chay toi, nen chi can tat canh bao "thieu lop".
# ---------------------------------------------------------------------------
-dontwarn java.beans.**
-dontwarn org.w3c.dom.bootstrap.**
-dontwarn javax.annotation.**
-dontwarn javax.lang.model.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn io.swagger.v3.oas.annotations.**
-dontwarn com.google.auto.value.**
-dontwarn org.slf4j.**
