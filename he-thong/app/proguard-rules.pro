# Dữ liệu lưu bằng kotlinx.serialization: giữ bộ đọc/ghi của các lớp trong gói luật chơi.
-keepattributes *Annotation*, InnerClasses, Signature
-if @kotlinx.serialization.Serializable class vn.hethong.core.**
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class vn.hethong.core.** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class vn.hethong.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# Tên các giá trị liệt kê được ghi vào file dữ liệu và dùng làm mã lời nhắc, không được đổi.
-keepclassmembers enum vn.hethong.core.** { *; }

# Thư viện Claude: các lớp chỉ có trên máy chủ hoặc chỉ dùng lúc biên dịch, trên điện thoại không gọi tới.
-dontwarn com.google.auto.value.**
-dontwarn java.beans.**
-dontwarn java.lang.management.**
-dontwarn javax.management.**
-dontwarn javax.naming.**
-dontwarn org.slf4j.impl.**

# Đo dáng người: mã máy gọi ngược lại các lớp này bằng tên, dữ liệu qua lại được đọc theo tên trường.
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { <fields>; }
-keep class com.google.common.flogger.** { *; }
# Các lớp chỉ dùng lúc biên dịch hoặc thuộc phần app không dùng tới.
-dontwarn com.google.mediapipe.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.checkerframework.**
-dontwarn javax.lang.model.**
-dontwarn autovalue.shaded.**
-dontwarn sun.misc.**

# Giữ số dòng để đọc được báo lỗi.
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
