/* SPDX-License-Identifier: Apache-2.0 */
package androidx.compose.runtime
annotation class Composable

class State<T>(var value: T)

fun <T> mutableStateOf(v: T) = State(v)

operator fun <T> State<T>.getValue(o: Any?, p: kotlin.reflect.KProperty<*>) = value

operator fun <T> State<T>.setValue(o: Any?, p: kotlin.reflect.KProperty<*>, v: T) {
    value = v
}
