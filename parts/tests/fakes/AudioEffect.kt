/* SPDX-License-Identifier: Apache-2.0 */
package android.media.audiofx

import java.util.UUID

open class AudioEffect(type: UUID, uuid: UUID, priority: Int, audioSession: Int) {
    companion object {
        val EFFECT_TYPE_NULL = UUID(0, 0)
        const val SUCCESS = 0
    }

    val parameters = mutableMapOf<Int, Int>()
    var lastKey = intArrayOf()
    var lastPayload = byteArrayOf()
    var reply = byteArrayOf()
    var frameworkEnableStatus = SUCCESS
    private var enabled = false

    open fun hasControl() = true

    open fun setEnabled(enabled: Boolean): Int {
        if (frameworkEnableStatus == SUCCESS) this.enabled = enabled
        return frameworkEnableStatus
    }

    open fun getEnabled() = enabled

    fun checkStatus(status: Int) {
        check(status >= 0) { "Native status $status" }
    }

    fun setParameter(parameter: Int, value: Int): Int {
        parameters[parameter] = value
        return SUCCESS
    }

    fun setParameter(key: IntArray, payload: ByteArray): Int {
        lastKey = key.copyOf()
        lastPayload = payload.copyOf()
        return SUCCESS
    }

    fun getParameter(parameter: Int, value: IntArray): Int {
        value[0] = parameters[parameter] ?: 0
        return 1
    }

    fun getParameter(parameter: Int, value: ByteArray): Int {
        reply.copyInto(value, endIndex = minOf(reply.size, value.size))
        return reply.size
    }
}
