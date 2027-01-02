package io.github.tbltgr.lowcalc.core.data

import androidx.room3.executeSQL
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase

/** A write that no DAO of the app has yet. */
internal suspend fun LowCalcDatabase.write(sql: String) = useWriterConnection { it.executeSQL(sql) }

/** Every row read, as text. */
internal suspend fun LowCalcDatabase.rows(sql: String): List<List<String?>> =
    useReaderConnection { connection ->
        connection.usePrepared(sql) { statement ->
            buildList {
                while (statement.step()) {
                    add(List(statement.getColumnCount()) { if (statement.isNull(it)) null else statement.getText(it) })
                }
            }
        }
    }
