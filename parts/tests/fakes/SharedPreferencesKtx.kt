/* SPDX-License-Identifier: Apache-2.0 */
package androidx.core.content

import android.content.SharedPreferences

// Host tests exercise the same asynchronous edit contract as the AndroidX extension.
inline fun SharedPreferences.edit(action: SharedPreferences.Editor.() -> Unit) {
    val editor = edit()
    editor.action()
    editor.apply()
}
