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

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_BYTE
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.foreign.ValueLayout.JAVA_SHORT
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration

private const val END_OF_INPUT: String = "\u0004"
private const val SUCCEEDED: Long = 0
private const val TCSANOW: Int = 0
private const val READ_SIZE: Long = 256
private const val ALIGNMENT: Long = 8
private const val POLL_REQUEST_SIZE: Long = 8
private const val POLL_EVENTS_OFFSET: Long = 4
private const val WINDOW_SIZE_BYTES: Long = 8
private const val WINDOW_COLUMNS_OFFSET: Long = 2
private const val IOCTL_FIRST_VARIADIC: Int = 2
private const val RAW_MINIMUM: Byte = 1
private const val RAW_TIME: Byte = 0

private val tcgetattr: ForeignFunction =
    ForeignFunction(name = "tcgetattr", descriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS))
private val tcsetattr: ForeignFunction =
    ForeignFunction(name = "tcsetattr", descriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_INT, ADDRESS))
private val readFunction: ForeignFunction =
    ForeignFunction(name = "read", descriptor = FunctionDescriptor.of(JAVA_LONG, JAVA_INT, ADDRESS, JAVA_LONG))
private val ioctl: ForeignFunction = ForeignFunction(
    name = "ioctl",
    descriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_LONG, ADDRESS),
    firstVariadic = IOCTL_FIRST_VARIADIC,
)

internal class PosixConsole(
    private val functions: ForeignFunctions,
    private val layout: TermiosLayout,
    private val input: Int = 0,
    private val output: Int = 1,
) : Console {
    private val poll: ForeignFunction =
        ForeignFunction(name = "poll", descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, layout.nfds, JAVA_INT))
    private val savedMode: AtomicReference<ByteArray?> = AtomicReference(null)
    private val decoder: Utf8Decoder = Utf8Decoder()

    override val hasInput: Boolean = true

    override fun enableVirtualTerminal(): Boolean = true

    override fun enterRawMode(): Boolean {
        val saved = rawMode() ?: return false
        savedMode.compareAndSet(null, saved)
        return true
    }

    override fun leaveRawMode() {
        savedMode.getAndSet(null)?.let(::restore)
    }

    override fun read(timeout: Duration): String? {
        val bytes = readBytes(timeout) ?: return null
        return textOf(bytes)
    }

    override fun windowSize(): WindowSize? = Arena.ofConfined().use { arena ->
        val size = arena.allocate(WINDOW_SIZE_BYTES, ALIGNMENT)
        val result = functions.callForNumber(ioctl, output, layout.tiocgwinsz, size)
        val columns = size.get(JAVA_SHORT, WINDOW_COLUMNS_OFFSET).toInt()
        val rows = size.get(JAVA_SHORT, 0).toInt()
        WindowSize(columns = columns, rows = rows).takeIf { result == SUCCEEDED && columns > 0 }
    }

    private fun rawMode(): ByteArray? = Arena.ofConfined().use { arena ->
        val mode = arena.allocate(layout.size, ALIGNMENT)
        if (functions.callForNumber(tcgetattr, input, mode) != SUCCEEDED) return null
        val saved = mode.toArray(JAVA_BYTE)
        val localFlags = layout.echo or layout.icanon or layout.isig or layout.iexten
        clearFlags(mode = mode, offset = layout.localFlagsOffset, flags = localFlags)
        clearFlags(mode = mode, offset = layout.inputFlagsOffset, flags = layout.ixon or layout.icrnl)
        mode.set(JAVA_BYTE, layout.controlCharactersOffset + layout.vmin, RAW_MINIMUM)
        mode.set(JAVA_BYTE, layout.controlCharactersOffset + layout.vtime, RAW_TIME)
        val isRaw = functions.callForNumber(tcsetattr, input, layout.tcsaflush, mode) == SUCCEEDED
        saved.takeIf { isRaw }
    }

    private fun clearFlags(mode: MemorySegment, offset: Long, flags: Long) {
        if (layout.flagSize == Int.SIZE_BYTES.toLong()) {
            mode.set(JAVA_INT, offset, mode.get(JAVA_INT, offset) and flags.toInt().inv())
            return
        }
        mode.set(JAVA_LONG, offset, mode.get(JAVA_LONG, offset) and flags.inv())
    }

    private fun restore(saved: ByteArray) {
        Arena.ofConfined().use { arena ->
            val mode = arena.allocate(layout.size, ALIGNMENT)
            MemorySegment.copy(MemorySegment.ofArray(saved), 0, mode, 0, saved.size.toLong().coerceAtMost(layout.size))
            functions.callForNumber(tcsetattr, input, TCSANOW, mode)
        }
    }

    private fun readBytes(timeout: Duration): ByteArray? = Arena.ofConfined().use { arena ->
        val request = arena.allocate(POLL_REQUEST_SIZE, ALIGNMENT)
        request.set(JAVA_INT, 0, input)
        request.set(JAVA_SHORT, POLL_EVENTS_OFFSET, layout.pollin)
        val milliseconds = timeout.inWholeMilliseconds.coerceIn(minimumValue = 0, maximumValue = Int.MAX_VALUE.toLong())
        if (functions.callForNumber(poll, request, requestCount(), milliseconds.toInt()) <= 0) return null
        val buffer = arena.allocate(READ_SIZE)
        val count = functions.callForNumber(readFunction, input, buffer, READ_SIZE)
        buffer.asSlice(0, count.coerceIn(minimumValue = 0, maximumValue = READ_SIZE)).toArray(JAVA_BYTE)
    }

    private fun requestCount(): Any {
        if (layout.nfds == JAVA_INT) return 1
        return 1L
    }

    private fun textOf(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return END_OF_INPUT
        return decoder.decoded(bytes).takeIf { text -> text.isNotEmpty() }
    }
}
