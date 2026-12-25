package com.google.android.datatransport.runtime

import android.content.Context
import com.google.android.datatransport.Encoding
import com.google.android.datatransport.Event
import com.google.android.datatransport.Transformer
import com.google.android.datatransport.Transport
import com.google.android.datatransport.TransportFactory

interface Destination

/** Nơi gửi rỗng: xem giải thích ở com.google.android.datatransport. */
class TransportRuntime private constructor() {
    fun newFactory(destination: Destination): TransportFactory = Nowhere

    private object Nowhere : TransportFactory {
        override fun <T> getTransport(name: String, type: Class<T>, encoding: Encoding, transformer: Transformer<T, ByteArray>): Transport<T> =
            object : Transport<T> {
                override fun send(event: Event<T>) = Unit
            }
    }

    companion object {
        private val only = TransportRuntime()

        @JvmStatic
        fun initialize(context: Context) = Unit

        @JvmStatic
        fun getInstance(): TransportRuntime = only
    }
}
