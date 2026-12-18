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

import java.lang.foreign.ValueLayout

internal data class TermiosLayout(
    val size: Long,
    val flagSize: Long,
    val inputFlagsOffset: Long,
    val localFlagsOffset: Long,
    val controlCharactersOffset: Long,
    val echo: Long,
    val icanon: Long,
    val isig: Long,
    val iexten: Long,
    val ixon: Long,
    val icrnl: Long,
    val vmin: Long,
    val vtime: Long,
    val tcsaflush: Int,
    val tiocgwinsz: Long,
    val tiocswinsz: Long,
    val nfds: ValueLayout,
    val openReadWrite: Int,
    val openNoControllingTerminal: Int,
    val pollin: Short,
) {
    companion object {
        val LINUX: TermiosLayout = TermiosLayout(
            size = 60,
            flagSize = 4,
            inputFlagsOffset = 0,
            localFlagsOffset = 12,
            controlCharactersOffset = 17,
            echo = 0x8,
            icanon = 0x2,
            isig = 0x1,
            iexten = 0x8000,
            ixon = 0x400,
            icrnl = 0x100,
            vmin = 6,
            vtime = 5,
            tcsaflush = 2,
            tiocgwinsz = 0x5413,
            tiocswinsz = 0x5414,
            nfds = ValueLayout.JAVA_LONG,
            openReadWrite = 0x2,
            openNoControllingTerminal = 0x100,
            pollin = 1,
        )

        val MACOS: TermiosLayout = TermiosLayout(
            size = 72,
            flagSize = 8,
            inputFlagsOffset = 0,
            localFlagsOffset = 24,
            controlCharactersOffset = 32,
            echo = 0x8,
            icanon = 0x100,
            isig = 0x80,
            iexten = 0x400,
            ixon = 0x200,
            icrnl = 0x100,
            vmin = 16,
            vtime = 17,
            tcsaflush = 2,
            tiocgwinsz = 0x40087468,
            tiocswinsz = 0x80087467,
            nfds = ValueLayout.JAVA_INT,
            openReadWrite = 0x2,
            openNoControllingTerminal = 0x20000,
            pollin = 1,
        )
    }
}
