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

import com.davils.klix.core.Shell

internal class CommandLine(
    val path: List<CommandSpec>,
    val chained: List<CommandSpec>,
    given: GivenValues,
    val request: Request,
    val problems: List<String>,
    val information: InformationSpec? = null,
    val shell: Shell? = null,
    val isUnread: Boolean = false,
) {
    val raw: Map<ValueSpec<*, *>, List<String>> = given.raw
    val implied: Set<ValueSpec<*, *>> = given.implied
    val concealed: Set<ValueSpec<*, *>> = given.concealed
    val command: CommandSpec get() = path.last()
    val running: List<CommandSpec> get() = chained.ifEmpty { listOf(command) }
    val leading: List<CommandSpec> get() = path - running.toSet()
}
