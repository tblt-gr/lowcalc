package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.useWriterConnection

/** The AUTOINCREMENT high-water mark, read inside the insertion's write transaction. */
internal suspend fun LowCalcDatabase.idSequence(table: String): Long =
    useWriterConnection { connection ->
        connection.usePrepared("SELECT seq FROM sqlite_sequence WHERE name = ?") { statement ->
            statement.bindText(1, table)
            if (statement.step()) statement.getLong(0) else 0L
        }
    }
