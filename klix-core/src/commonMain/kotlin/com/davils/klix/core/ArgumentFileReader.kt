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
 * Reads the argument files of a tool, the files behind `@path` on its command line.
 *
 * A tool declares it with `argumentFiles` on its root command. `klix-files` offers one over the disk of
 * `katalog-files`.
 *
 * @since 1.1.0
 */
public fun interface ArgumentFileReader {
    /**
     * Returns the text of an argument file.
     *
     * An implementation reads no more than [limit] characters and one more, so a file beyond the limit costs no more
     * memory than one at it; klix refuses a longer text. An exception becomes a problem of the command line that names
     * the file, never the message of the exception.
     *
     * @param path the path behind the `@`, untrusted text.
     * @param limit the most characters klix accepts, [Limits.MAX_ARGUMENT_FILE_LENGTH].
     * @return the text of the file.
     * @since 1.1.0
     */
    public suspend fun read(path: String, limit: Int): String
}
