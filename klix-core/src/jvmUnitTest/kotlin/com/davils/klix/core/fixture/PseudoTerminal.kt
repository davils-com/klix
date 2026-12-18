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
package com.davils.klix.core.fixture

import com.davils.klix.core.internal.ForeignFunction
import com.davils.klix.core.internal.ForeignFunctions
import com.davils.klix.core.internal.PosixConsole
import com.davils.klix.core.internal.TermiosLayout
import com.davils.klix.core.internal.callForNumber
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_BYTE
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.foreign.ValueLayout.JAVA_SHORT
import kotlin.time.Duration

private const val WINDOW_SIZE_BYTES: Long = 8
private const val COLUMNS_OFFSET: Long = 2
private const val ALIGNMENT: Long = 8
private const val IOCTL_FIRST_VARIADIC: Int = 2

private val posixOpenpt: ForeignFunction = ForeignFunction(
    name = "posix_openpt",
    descriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT),
)
private val grantpt: ForeignFunction =
    ForeignFunction(name = "grantpt", descriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT))
private val unlockpt: ForeignFunction =
    ForeignFunction(name = "unlockpt", descriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT))
private val ptsname: ForeignFunction =
    ForeignFunction(name = "ptsname", descriptor = FunctionDescriptor.of(ADDRESS, JAVA_INT))
private val openFunction: ForeignFunction =
    ForeignFunction(name = "open", descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT))
private val closeFunction: ForeignFunction =
    ForeignFunction(name = "close", descriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT))
private val writeFunction: ForeignFunction =
    ForeignFunction(name = "write", descriptor = FunctionDescriptor.of(JAVA_LONG, JAVA_INT, ADDRESS, JAVA_LONG))
private val tcgetattr: ForeignFunction =
    ForeignFunction(name = "tcgetattr", descriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS))
private val ioctl: ForeignFunction = ForeignFunction(
    name = "ioctl",
    descriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_LONG, ADDRESS),
    firstVariadic = IOCTL_FIRST_VARIADIC,
)

internal class PseudoTerminal(private val functions: ForeignFunctions, private val layout: TermiosLayout) :
    AutoCloseable {
    private val openFlags: Int = layout.openReadWrite or layout.openNoControllingTerminal
    private var isLeaderOpen: Boolean = true

    val leader: Int = functions.callForNumber(posixOpenpt, openFlags).toInt()
    val follower: Int = followerOf(leader)

    fun type(text: String) {
        val bytes = text.encodeToByteArray()
        Arena.ofConfined().use { arena ->
            val typed = arena.allocate(bytes.size.toLong())
            typed.copyFrom(MemorySegment.ofArray(bytes))
            functions.callForNumber(writeFunction, leader, typed, bytes.size.toLong())
        }
    }

    fun resize(columns: Int, rows: Int) {
        Arena.ofConfined().use { arena ->
            val size = arena.allocate(WINDOW_SIZE_BYTES, ALIGNMENT)
            size.set(JAVA_SHORT, 0, rows.toShort())
            size.set(JAVA_SHORT, COLUMNS_OFFSET, columns.toShort())
            functions.callForNumber(ioctl, leader, layout.tiocswinsz, size)
        }
    }

    fun echoed(timeout: Duration): String? =
        PosixConsole(functions = functions, layout = layout, input = leader).read(timeout)

    fun mode(): ByteArray = Arena.ofConfined().use { arena ->
        val mode = arena.allocate(layout.size, ALIGNMENT)
        functions.callForNumber(tcgetattr, follower, mode)
        mode.toArray(JAVA_BYTE)
    }

    fun hangUp() {
        if (isLeaderOpen) functions.callForNumber(closeFunction, leader)
        isLeaderOpen = false
    }

    override fun close() {
        functions.callForNumber(closeFunction, follower)
        hangUp()
    }

    private fun followerOf(leader: Int): Int {
        functions.callForNumber(grantpt, leader)
        functions.callForNumber(unlockpt, leader)
        val name = functions.call(ptsname, listOf(leader)) as? MemorySegment ?: MemorySegment.NULL
        return functions.callForNumber(openFunction, name, openFlags).toInt()
    }
}
