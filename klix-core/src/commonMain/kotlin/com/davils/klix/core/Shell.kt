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

/**
 * A shell klix writes a completion script for.
 *
 * @property label the name of the shell on the command line, such as `bash`.
 * @since 1.1.0
 */
public enum class Shell(public val label: String) {
    /**
     * Bash, from version 3.2.
     *
     * @since 1.1.0
     */
    BASH("bash"),

    /**
     * Zsh, from version 5.
     *
     * @since 1.1.0
     */
    ZSH("zsh"),

    /**
     * Fish, from version 3.
     *
     * @since 1.1.0
     */
    FISH("fish"),
}
