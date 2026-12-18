/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.davils.klix.core.internal

private const val BYTE_MASK: Int = 0xFF
private const val CONTINUATION_MASK: Int = 0xC0
private const val CONTINUATION_MARK: Int = 0x80
private const val TWO_BYTE_LEAD: Int = 0xC2
private const val THREE_BYTE_LEAD: Int = 0xE0
private const val FOUR_BYTE_LEAD: Int = 0xF0
private const val LAST_LEAD: Int = 0xF4
private const val MAX_UNFINISHED_BYTES: Int = 3

private val leadThresholds: List<Int> = listOf(TWO_BYTE_LEAD, THREE_BYTE_LEAD, FOUR_BYTE_LEAD)

internal class Utf8Decoder {
    private var unfinished: ByteArray = ByteArray(0)

    fun decoded(bytes: ByteArray): String {
        val all = unfinished + bytes
        val complete = unfinishedStart(all)
        unfinished = all.copyOfRange(fromIndex = complete, toIndex = all.size)
        return all.decodeToString(startIndex = 0, endIndex = complete)
    }
}

private fun unfinishedStart(bytes: ByteArray): Int {
    val searched = bytes.size.coerceAtMost(MAX_UNFINISHED_BYTES)
    for (back in 1..searched) {
        val value = bytes[bytes.size - back].toInt() and BYTE_MASK
        if (!isContinuation(value)) {
            return startIfUnfinished(size = bytes.size, back = back, length = sequenceLength(value))
        }
    }
    return bytes.size
}

private fun isContinuation(value: Int): Boolean = value and CONTINUATION_MASK == CONTINUATION_MARK

private fun startIfUnfinished(size: Int, back: Int, length: Int): Int {
    if (length > back) return size - back
    return size
}

private fun sequenceLength(lead: Int): Int {
    if (lead > LAST_LEAD) return 1
    return 1 + leadThresholds.count { threshold -> lead >= threshold }
}
