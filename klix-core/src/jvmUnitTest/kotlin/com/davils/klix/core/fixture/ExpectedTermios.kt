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

import com.davils.klix.core.internal.TermiosLayout

internal data class ExpectedTermios(
    val name: String,
    val layout: TermiosLayout,
    val size: Int,
    val flagSize: Int,
    val inputOffset: Int,
    val localOffset: Int,
    val controlOffset: Int,
    val localFlags: Long,
    val inputFlags: Long,
    val vmin: Int,
    val vtime: Int,
    val nfds: Any,
    val windowRequest: Long,
) {
    companion object {
        val LINUX: ExpectedTermios = ExpectedTermios(
            name = "LINUX",
            layout = TermiosLayout.LINUX,
            size = 60,
            flagSize = Int.SIZE_BYTES,
            inputOffset = 0,
            localOffset = 12,
            controlOffset = 17,
            localFlags = 0x8L or 0x2L or 0x1L or 0x8000L,
            inputFlags = 0x400L or 0x100L,
            vmin = 6,
            vtime = 5,
            nfds = 1L,
            windowRequest = 0x5413L,
        )

        val MACOS: ExpectedTermios = ExpectedTermios(
            name = "MACOS",
            layout = TermiosLayout.MACOS,
            size = 72,
            flagSize = Long.SIZE_BYTES,
            inputOffset = 0,
            localOffset = 24,
            controlOffset = 32,
            localFlags = 0x8L or 0x100L or 0x80L or 0x400L,
            inputFlags = 0x200L or 0x100L,
            vmin = 16,
            vtime = 17,
            nfds = 1,
            windowRequest = 0x40087468L,
        )
    }
}
