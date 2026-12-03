/* SPDX-License-Identifier: Apache-2.0 */
package android.provider

import android.content.ContentResolver

class Settings {
    object System {
        const val SCREEN_BRIGHTNESS = "screen_brightness"
        const val MIN_REFRESH_RATE = "min"

        fun getInt(resolver: ContentResolver, key: String, fallback: Int) =
            resolver.rates[key]?.toIntOrNull() ?: fallback

        fun putInt(resolver: ContentResolver, key: String, value: Int) =
            putString(resolver, key, value.toString())

        const val PEAK_REFRESH_RATE = "peak"

        fun getFloat(c: ContentResolver, k: String, d: Float) = c.rates[k]?.toFloat() ?: d

        fun putFloat(c: ContentResolver, k: String, v: Float) = putString(c, k, v.toString())

        fun getString(c: ContentResolver, k: String) = c.rates[k]

        fun putString(c: ContentResolver, k: String, v: String?): Boolean {
            if (c.failOnce == k) {
                c.failOnce = null
                return false
            }
            if (v == null) c.rates.remove(k) else c.rates[k] = v
            return true
        }
    }
}
