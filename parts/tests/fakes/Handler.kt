/* SPDX-License-Identifier: Apache-2.0 */
package android.os

class Looper {
    companion object {
        fun getMainLooper() = Looper()
    }
}

class Handler(looper: Looper) {
    fun post(runnable: Runnable) = postDelayed(runnable, 0)

    fun postDelayed(runnable: Runnable, delay: Long): Boolean {
        jobs.add(Job(this, runnable, delay))
        return true
    }

    fun removeCallbacks(runnable: Runnable) {
        jobs.removeAll { it.handler === this && it.runnable === runnable }
    }

    fun removeCallbacksAndMessages(token: Any?) {
        jobs.removeAll { it.handler === this }
    }

    data class Job(val handler: Handler, val runnable: Runnable, val delay: Long)

    companion object {
        val jobs = mutableListOf<Job>()

        fun drain() {
            repeat(30) {
                if (jobs.isEmpty()) return
                val next = jobs.indices.minBy { jobs[it].delay }
                jobs.removeAt(next).runnable.run()
            }
            error("Runaway callbacks")
        }
    }
}
