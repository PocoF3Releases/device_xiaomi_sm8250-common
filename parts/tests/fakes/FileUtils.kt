/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.utils

object FileUtils {
    val nodes = mutableMapOf<String, String>()
    val failingNodes = mutableSetOf<String>()

    fun isFileReadable(path: String) = path in nodes

    fun isFileWritable(path: String) = isFileReadable(path)

    fun readOneLine(path: String) = nodes[path]

    fun writeLine(path: String, wanted: String): Boolean {
        if (!isFileWritable(path) || path in failingNodes) return false
        nodes[path] = wanted
        return true
    }
}
