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
 * A style of text on a terminal that shows ANSI styles, applied with [RunScope.styled].
 *
 * A style is written only when [Terminal.hasStyles] holds; on every other terminal the text stays plain.
 *
 * @since 1.1.0
 */
public enum class Style(internal val code: Int) {
    /**
     * Bold or bright text.
     *
     * @since 1.1.0
     */
    BOLD(code = 1),

    /**
     * Dimmed text.
     *
     * @since 1.1.0
     */
    DIM(code = 2),

    /**
     * Italic text.
     *
     * @since 1.1.0
     */
    ITALIC(code = 3),

    /**
     * Underlined text.
     *
     * @since 1.1.0
     */
    UNDERLINE(code = 4),

    /**
     * Red text.
     *
     * @since 1.1.0
     */
    RED(code = 31),

    /**
     * Green text.
     *
     * @since 1.1.0
     */
    GREEN(code = 32),

    /**
     * Yellow text.
     *
     * @since 1.1.0
     */
    YELLOW(code = 33),

    /**
     * Blue text.
     *
     * @since 1.1.0
     */
    BLUE(code = 34),

    /**
     * Magenta text.
     *
     * @since 1.1.0
     */
    MAGENTA(code = 35),

    /**
     * Cyan text.
     *
     * @since 1.1.0
     */
    CYAN(code = 36),

    /**
     * White text.
     *
     * @since 1.1.0
     */
    WHITE(code = 37),
}
