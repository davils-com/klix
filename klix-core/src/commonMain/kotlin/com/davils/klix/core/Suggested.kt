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
 * What a shell itself suggests for a value when it completes a command line.
 *
 * @since 1.1.0
 */
public enum class Suggested {
    /**
     * The files and directories below what is typed so far.
     *
     * @since 1.1.0
     */
    FILES,

    /**
     * The directories below what is typed so far.
     *
     * @since 1.1.0
     */
    DIRECTORIES,

    /**
     * The hosts the shell knows.
     *
     * @since 1.1.0
     */
    HOSTS,

    /**
     * The users of the machine.
     *
     * @since 1.1.0
     */
    USERS,
}
