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
@file:OptIn(ExperimentalForeignApi::class)

package com.davils.klix.core.internal

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import platform.posix.ECHO
import platform.posix.ICANON
import platform.posix.ICRNL
import platform.posix.IEXTEN
import platform.posix.ISIG
import platform.posix.IXON
import platform.posix.O_NOCTTY
import platform.posix.O_RDWR
import platform.posix.TIOCSWINSZ
import platform.posix.VMIN
import platform.posix.VTIME
import platform.posix.close
import platform.posix.grantpt
import platform.posix.ioctl
import platform.posix.open
import platform.posix.pipe
import platform.posix.posix_openpt
import platform.posix.ptsname
import platform.posix.tcgetattr
import platform.posix.termios
import platform.posix.unlockpt
import platform.posix.winsize
import platform.posix.write
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val ECHO_NAME: String = "ECHO"
private const val ICANON_NAME: String = "ICANON"
private const val TYPED: String = "a\u001B[B"
private const val COLUMNS: Int = 100
private const val ROWS: Int = 40

class RawModesTest : FunSpec({
    context("rawModeOf") {
        test("switches echo, lines and signals off and back on") {
            val (raw, restored) = withTerminal { _, follower ->
                val saved = rawModeOf(follower) ?: ByteArray(0)
                val raw = modeOf(follower)
                restoreMode(descriptor = follower, saved = saved)
                raw to modeOf(follower)
            }

            raw shouldBe mapOf(
                ECHO_NAME to false,
                ICANON_NAME to false,
                "ISIG" to false,
                "IEXTEN" to false,
                "IXON" to false,
                "ICRNL" to false,
                "VMIN" to true,
                "VTIME" to true,
            )
            listOf(restored[ECHO_NAME], restored[ICANON_NAME]) shouldBe listOf(true, true)
        }

        test("returns nothing for a descriptor that is no terminal") {
            withPipe { readEnd -> rawModeOf(readEnd) } shouldBe null
        }
    }

    context("readFrom") {
        test("reads what the leader writes") {
            val (typed, idle) = withTerminal { leader, follower ->
                rawModeOf(follower)
                writeTo(descriptor = leader, text = TYPED)
                val typed = readFrom(descriptor = follower, timeout = 1.seconds)?.decodeToString()
                typed to readFrom(descriptor = follower, timeout = 10.milliseconds)
            }

            typed shouldBe TYPED
            idle shouldBe null
        }

        test("reads the end of input") {
            val ended = withTerminal { leader, follower ->
                close(leader)
                readFrom(descriptor = follower, timeout = 1.seconds)?.toList()
            }

            ended shouldBe emptyList()
        }
    }

    context("windowSizeOf") {
        test("reports the window size") {
            val size = withTerminal { leader, follower ->
                resize(descriptor = leader, columns = COLUMNS, rows = ROWS)
                windowSizeOf(follower)
            }

            size?.columns shouldBe COLUMNS
            size?.rows shouldBe ROWS
        }
    }
})

private fun modeOf(descriptor: Int): Map<String, Boolean> = memScoped {
    val mode = alloc<termios>()
    tcgetattr(descriptor, mode.ptr)
    val local = mode.c_lflag.convert<Long>()
    val input = mode.c_iflag.convert<Long>()
    mapOf(
        ECHO_NAME to isSet(flags = local, flag = ECHO.convert()),
        ICANON_NAME to isSet(flags = local, flag = ICANON.convert()),
        "ISIG" to isSet(flags = local, flag = ISIG.convert()),
        "IEXTEN" to isSet(flags = local, flag = IEXTEN.convert()),
        "IXON" to isSet(flags = input, flag = IXON.convert()),
        "ICRNL" to isSet(flags = input, flag = ICRNL.convert()),
        "VMIN" to (mode.c_cc[VMIN].toInt() == 1),
        "VTIME" to (mode.c_cc[VTIME].toInt() == 0),
    )
}

private fun isSet(flags: Long, flag: Long): Boolean = flags and flag != 0L

private fun <T> withTerminal(block: (leader: Int, follower: Int) -> T): T {
    val leader = posix_openpt(O_RDWR or O_NOCTTY)
    grantpt(leader)
    unlockpt(leader)
    val name = ptsname(leader)?.toKString()
    val follower = open(name.orEmpty(), O_RDWR or O_NOCTTY)
    try {
        return block(leader, follower)
    } finally {
        close(follower)
        close(leader)
    }
}

private fun <T> withPipe(block: (readEnd: Int) -> T): T = memScoped {
    val ends = allocArray<IntVar>(2)
    pipe(ends)
    try {
        block(ends[0])
    } finally {
        close(ends[0])
        close(ends[1])
    }
}

private fun writeTo(descriptor: Int, text: String) {
    val bytes = text.encodeToByteArray()
    bytes.usePinned { pinned -> write(descriptor, pinned.addressOf(0), bytes.size.convert()) }
}

private fun resize(descriptor: Int, columns: Int, rows: Int) {
    memScoped {
        val size = alloc<winsize> {
            ws_col = columns.convert()
            ws_row = rows.convert()
            ws_xpixel = 0u
            ws_ypixel = 0u
        }
        ioctl(descriptor, TIOCSWINSZ.convert(), size.ptr)
    }
}
