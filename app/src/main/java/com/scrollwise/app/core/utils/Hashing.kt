package com.scrollwise.app.core.utils

/** Small non-cryptographic hash used to turn visible text into opaque identity keys. */
object Hashing {
    private const val OFFSET = -3750763034362895579L // FNV-1a 64-bit offset basis
    private const val PRIME = 1099511628211L

    fun fnv1a64(text: String): Long {
        var h = OFFSET
        for (b in text.toByteArray(Charsets.UTF_8)) {
            h = h xor (b.toLong() and 0xff)
            h *= PRIME
        }
        return h
    }

    fun hex(value: Long): String = java.lang.Long.toHexString(value)
}
