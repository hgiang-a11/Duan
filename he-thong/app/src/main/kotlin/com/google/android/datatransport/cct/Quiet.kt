package com.google.android.datatransport.cct

import com.google.android.datatransport.runtime.Destination

/** Địa chỉ rỗng: xem giải thích ở com.google.android.datatransport. */
class CCTDestination private constructor() : Destination {
    companion object {
        @JvmField
        val INSTANCE = CCTDestination()
    }
}
