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

import com.davils.klix.core.internal.Table
import com.davils.klix.core.internal.TableColumn
import com.davils.klix.core.internal.declared
import com.davils.klix.core.internal.whole
import com.davils.kore.core.annotation.DavilsDsl

/**
 * Collects the columns and rows of a table, inside [RunScope.table].
 *
 * @since 1.1.0
 */
@DavilsDsl
public class TableScope internal constructor() {
    private val columns: MutableList<TableColumn> = mutableListOf()
    private val rows: MutableList<List<String>> = mutableListOf()

    /**
     * Adds a column, before the first row.
     *
     * @param title the heading of the column.
     * @param alignment the side its cells are written at.
     * @throws IllegalArgumentException if the table has [Limits.MAX_TABLE_COLUMNS] columns or a row already.
     * @since 1.1.0
     */
    public fun column(title: String, alignment: Alignment = Alignment.START) {
        require(rows.isEmpty()) { "A table declares its columns before its rows" }
        require(columns.size < Limits.MAX_TABLE_COLUMNS) {
            "A table has at most ${Limits.MAX_TABLE_COLUMNS} columns"
        }
        columns += TableColumn(title = declared(title), alignment = alignment)
    }

    /**
     * Adds a row. klix escapes every cell, so a cell never moves another one or adds a line.
     *
     * @param cells the text of every column, in their order.
     * @throws IllegalArgumentException if there is not one cell for every column, or if the table has
     * [Limits.MAX_TABLE_ROWS] rows already.
     * @since 1.1.0
     */
    public fun row(vararg cells: String) {
        row(cells.asList())
    }

    /**
     * Adds a row, as `row` with single cells does.
     *
     * @param cells the text of every column, in their order.
     * @throws IllegalArgumentException if there is not one cell for every column, or if the table has
     * [Limits.MAX_TABLE_ROWS] rows already.
     * @since 1.1.0
     */
    public fun row(cells: List<String>) {
        require(cells.size == columns.size) { "A row needs ${columns.size} cells, but has ${cells.size}" }
        require(rows.size < Limits.MAX_TABLE_ROWS) { "A table has at most ${Limits.MAX_TABLE_ROWS} rows" }
        rows += cells.map(::whole)
    }

    internal fun build(): Table {
        require(columns.isNotEmpty()) { "A table needs at least one column" }
        return Table(columns = columns.toList(), rows = rows.toList())
    }
}
