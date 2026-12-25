package com.google.android.datatransport

/*
 * Thư viện đo dáng người của Google có một phần tự gửi số liệu sử dụng về máy chủ của họ, qua gói com.google.android.datatransport.
 * App đã bỏ hẳn gói đó (xem app/build.gradle.kts). Các lớp cùng tên trong thư mục này chỉ để thư viện gọi tới mà không hỏng:
 * nhận vào rồi vứt bỏ, không giữ, không gửi gì. Bước soát APK (ci/scan_apk.py) báo hỏng nếu phần gửi thật quay lại.
 */

interface Transformer<T, U> {
    fun apply(input: T): U
}

interface Transport<T> {
    fun send(event: Event<T>)
}

interface TransportFactory {
    fun <T> getTransport(name: String, type: Class<T>, encoding: Encoding, transformer: Transformer<T, ByteArray>): Transport<T>
}

class Encoding private constructor() {
    companion object {
        private val none = Encoding()

        @JvmStatic
        fun of(name: String): Encoding = none
    }
}

/** Không giữ lại nội dung được đưa vào. */
class Event<T> private constructor() {
    companion object {
        private val empty = Event<Any?>()

        @Suppress("UNCHECKED_CAST")
        @JvmStatic
        fun <T> ofData(data: T): Event<T> = empty as Event<T>
    }
}
