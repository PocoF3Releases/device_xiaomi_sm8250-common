/* SPDX-License-Identifier: Apache-2.0 */
package android.content

import android.media.AudioManager

open class Context {
    val contentResolver = ContentResolver()
    val resources = Resources()
    val packageName = "org.lineageos.settings"
    val audio = AudioManager()
    val applicationContext: Context
        get() = this

    private val prefs = mutableMapOf<String, SharedPreferences>()

    fun getSharedPreferences(name: String, mode: Int) = prefs.getOrPut(name) { SharedPreferences() }

    fun startService(intent: Intent) = Unit

    fun <T> getSystemService(type: Class<T>): T? = type.cast(audio)

    companion object {
        const val MODE_PRIVATE = 0
    }
}

class ContentResolver {
    val rates = mutableMapOf<String, String>()
    var failOnce: String? = null
}

class Resources {
    fun openRawResourceFd(id: Int) = ResourceFd()
}

class ResourceFd : AutoCloseable {
    override fun close() {}
}

class Intent(context: Context, cls: Class<*>)

class SharedPreferences {
    val all = mutableMapOf<String, Any>()

    fun contains(k: String) = k in all

    fun getInt(k: String, d: Int) = all[k] as Int? ?: d

    fun getFloat(k: String, d: Float) = all[k] as Float? ?: d

    fun getBoolean(k: String, d: Boolean) = all[k] as Boolean? ?: d

    fun getString(k: String, d: String?) = all[k] as String? ?: d

    fun edit() = Editor()

    inner class Editor {
        val writes = mutableMapOf<String, Any?>()

        fun putBoolean(k: String, v: Boolean) = apply { writes[k] = v }

        fun putString(k: String, v: String?) = apply { writes[k] = v }

        fun putInt(k: String, v: Int) = apply { writes[k] = v }

        fun putFloat(k: String, v: Float) = apply { writes[k] = v }

        fun remove(k: String) = apply { writes[k] = null }

        fun apply() {
            writes.forEach { (k, v) -> if (v == null) all.remove(k) else all[k] = v }
        }
    }
}
