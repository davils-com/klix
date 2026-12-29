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

package com.davils.klix.core

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.F_GETFD
import platform.posix.STDIN_FILENO
import platform.posix.close
import platform.posix.dup
import platform.posix.dup2
import platform.posix.fcntl
import platform.posix.read

private fun readsStandardInput(): Boolean {
    val bytes = ByteArray(1)
    return bytes.usePinned { pinned -> read(STDIN_FILENO, pinned.addressOf(0), 1.convert()) >= 0 }
}

class StandardStreamsTest : FunSpec({
    test("a closed standard input is occupied, so nothing else gets its number, and cannot be read") {
        val kept = dup(STDIN_FILENO)
        close(STDIN_FILENO)

        occupyStandardStreams()
        val isOccupied = fcntl(STDIN_FILENO, F_GETFD) >= 0
        val isRead = readsStandardInput()
        dup2(kept, STDIN_FILENO)
        close(kept)

        isOccupied shouldBe true
        isRead shouldBe false
    }

    test("an open standard input stays as it is") {
        val kept = dup(STDIN_FILENO)

        occupyStandardStreams()

        val next = dup(STDIN_FILENO)
        close(next)
        close(kept)
        next shouldBe kept + 1
    }
})
