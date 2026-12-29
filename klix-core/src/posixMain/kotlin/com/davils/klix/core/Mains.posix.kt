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

import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.F_GETFD
import platform.posix.O_RDONLY
import platform.posix.O_WRONLY
import platform.posix.STDERR_FILENO
import platform.posix.STDIN_FILENO
import platform.posix.STDOUT_FILENO
import platform.posix.fcntl
import platform.posix.open

private const val NOWHERE: String = "/dev/null"
private const val CLOSED: Int = -1

private val uselessModes: List<Pair<Int, Int>> =
    listOf(STDIN_FILENO to O_WRONLY, STDOUT_FILENO to O_RDONLY, STDERR_FILENO to O_RDONLY)

internal actual fun occupyStandardStreams() {
    val closed = uselessModes.filter { [descriptor, _] -> fcntl(descriptor, F_GETFD) == CLOSED }
    closed.forEach { [_, mode] -> open(NOWHERE, mode) }
}
