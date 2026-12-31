package io.github.tbltgr.lowcalc.core.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

/** The bundled driver, with a hook that runs once, when the first statement holding [after] is done with. */
internal class HookedDriver(
    private val driver: SQLiteDriver = BundledSQLiteDriver(),
) : SQLiteDriver by driver {
    private var hook: Pair<String, () -> Unit>? = null

    fun runAfter(
        after: String,
        block: () -> Unit,
    ) {
        hook = after to block
    }

    override fun open(fileName: String): SQLiteConnection {
        val connection = driver.open(fileName)
        return object : SQLiteConnection by connection {
            override fun prepare(sql: String): SQLiteStatement {
                val statement = connection.prepare(sql)
                return object : SQLiteStatement by statement {
                    // Room caches its statements: it resets them when done, and does not close them.
                    override fun reset() {
                        statement.reset()
                        val (after, block) = hook ?: return
                        if (after in sql) {
                            hook = null
                            block()
                        }
                    }
                }
            }
        }
    }
}
