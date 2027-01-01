package io.github.tbltgr.lowcalc

import androidx.sqlite.execSQL

private val Columns =
    listOf(
        "id",
        "name",
        "normalized_name",
        "base",
        "barcode",
        "energy",
        "protein",
        "carbs",
        "fat",
        "fiber",
        "salt",
        "sugar",
        "free_sugar",
        "origin",
        "created_at",
        "updated_at",
        "archived_at",
    )

/** A stored food, column by column: a number as its bits, so that no two values read as one. */
internal fun foodRow(id: Long): Map<String, Any?> =
    database { connection ->
        connection.prepare("SELECT ${Columns.joinToString()} FROM food WHERE id = $id").use { row ->
            check(row.step()) { "No food $id" }
            Columns
                .mapIndexed { index, column ->
                    column to
                        when {
                            row.isNull(index) -> null
                            column in NUMBERS -> row.getDouble(index).toRawBits()
                            else -> row.getText(index)
                        }
                }.toMap()
        }
    }

private val NUMBERS = listOf("energy", "protein", "carbs", "fat", "fiber", "salt", "sugar", "free_sugar")

internal fun foodCount(): Long =
    database { connection ->
        connection.prepare("SELECT COUNT(*) FROM food").use {
            it.step()
            it.getLong(0)
        }
    }

/** A food as another screen would have stored it: [values] are the eight numbers, in the order of the columns. */
internal fun insertFood(
    id: Long,
    name: String,
    values: List<Double?>,
    barcode: String? = null,
    archived: Boolean = false,
) = database { connection ->
    val marks = List(Columns.size) { "?" }.joinToString()
    connection.prepare("INSERT INTO food (${Columns.joinToString()}) VALUES ($marks)").use { insert ->
        val cells =
            listOf(id, name, name.lowercase(), "G100", barcode) + values +
                listOf("IMPORT", 1L, 2L, if (archived) 3L else null)
        cells.forEachIndexed { index, cell ->
            when (cell) {
                null -> insert.bindNull(index + 1)
                is Long -> insert.bindLong(index + 1, cell)
                is Double -> insert.bindDouble(index + 1, cell)
                else -> insert.bindText(index + 1, cell.toString())
            }
        }
        insert.step()
    }
}

/** A saved meal of one ingredient, the food [foodId]. */
internal fun insertMealOf(foodId: Long) =
    database { connection ->
        connection.execSQL(
            "INSERT INTO saved_meal (id, name, normalized_name, created_at, updated_at) " +
                "VALUES (1, 'Midi', 'midi', 1, 1)",
        )
        connection.execSQL(
            "INSERT INTO saved_meal_item (meal_id, food_id, quantity, position) VALUES (1, $foodId, 100.0, 0)",
        )
    }
