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

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import platform.posix.ECHO
import platform.posix.ICANON
import platform.posix.ICRNL
import platform.posix.IEXTEN
import platform.posix.ISIG
import platform.posix.IXON
import platform.posix.POLLIN
import platform.posix.STDIN_FILENO
import platform.posix.STDOUT_FILENO
import platform.posix.TCSAFLUSH
import platform.posix.TCSANOW
import platform.posix.TIOCGWINSZ
import platform.posix.VMIN
import platform.posix.VTIME
import platform.posix.ioctl
import platform.posix.memcpy
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.read
import platform.posix.tcflag_t
import platform.posix.tcgetattr
import platform.posix.tcsetattr
import platform.posix.termios
import platform.posix.winsize
import kotlin.time.Duration

private const val READ_SIZE: Int = 256

internal actual fun enterStandardRawMode(): ByteArray? = rawModeOf(STDIN_FILENO)

internal actual fun leaveStandardRawMode(saved: ByteArray) {
    restoreMode(descriptor = STDIN_FILENO, saved = saved)
}

internal actual fun readStandardInput(timeout: Duration): ByteArray? =
    readFrom(descriptor = STDIN_FILENO, timeout = timeout)

internal actual fun standardWindowSize(): WindowSize? = windowSizeOf(STDOUT_FILENO)

internal fun rawModeOf(descriptor: Int): ByteArray? = memScoped {
    val mode = alloc<termios>()
    if (tcgetattr(descriptor, mode.ptr) != 0) return null
    val saved = mode.ptr.reinterpret<ByteVar>().readBytes(sizeOf<termios>().toInt())
    val localFlags: tcflag_t = (ECHO or ICANON or ISIG or IEXTEN).convert()
    val inputFlags: tcflag_t = (IXON or ICRNL).convert()
    mode.c_lflag = mode.c_lflag and localFlags.inv()
    mode.c_iflag = mode.c_iflag and inputFlags.inv()
    mode.c_cc[VMIN] = 1u
    mode.c_cc[VTIME] = 0u
    val isRaw = tcsetattr(descriptor, TCSAFLUSH, mode.ptr) == 0
    saved.takeIf { isRaw }
}

internal fun restoreMode(descriptor: Int, saved: ByteArray) {
    memScoped {
        val mode = alloc<termios>()
        val length = saved.size.coerceAtMost(sizeOf<termios>().toInt())
        saved.usePinned { pinned -> memcpy(mode.ptr, pinned.addressOf(0), length.convert()) }
        tcsetattr(descriptor, TCSANOW, mode.ptr)
    }
}

internal fun readFrom(descriptor: Int, timeout: Duration): ByteArray? = memScoped {
    val request = alloc<pollfd> {
        fd = descriptor
        events = POLLIN.convert()
        revents = 0
    }
    val milliseconds = timeout.inWholeMilliseconds.coerceIn(minimumValue = 0, maximumValue = Int.MAX_VALUE.toLong())
    if (poll(request.ptr, 1.convert(), milliseconds.toInt()) <= 0) return null
    val buffer = ByteArray(READ_SIZE)
    val count = buffer.usePinned { pinned -> read(descriptor, pinned.addressOf(0), READ_SIZE.convert()) }
    buffer.copyOf(count.toInt().coerceAtLeast(0))
}

internal fun windowSizeOf(descriptor: Int): WindowSize? = memScoped {
    val size = alloc<winsize>()
    val isKnown = ioctl(descriptor, TIOCGWINSZ.convert(), size.ptr) == 0 && size.ws_col.toInt() > 0
    WindowSize(columns = size.ws_col.toInt(), rows = size.ws_row.toInt()).takeIf { isKnown }
}
