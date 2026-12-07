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
package com.davils.klix.core

import com.davils.klix.core.declaration.CommandBuilder

/**
 * Declares the command line program [name] with its root command in [block].
 *
 * The declaration is checked at once: every broken rule of the whole tree of commands, such as a name that is not
 * kebab case, a reserved option name or a command without an action, is collected and refused together. [block] runs
 * again for every execution, so it must declare the same commands every time and do nothing else.
 *
 * @param name the name of the program, in kebab case, such as `davils`.
 * @param block the declaration of the root command.
 * @return the program.
 * @throws IllegalArgumentException if the declaration breaks a rule of [CommandBuilder]; the message lists every
 * broken rule.
 * @since 1.0.0
 */
public fun cli(name: String, block: CommandBuilder.() -> Unit): Cli = Cli(name = name, declaration = block)
