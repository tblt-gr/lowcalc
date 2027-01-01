package io.github.tbltgr.lowcalc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import io.github.tbltgr.lowcalc.core.designsystem.component.RowAction
import io.github.tbltgr.lowcalc.core.designsystem.component.SwipeableRow
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/** A page with room beside a row, named after [tab]. */
@Composable
private fun RowPage(
    tab: Tab,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
    hasRow: Boolean = true,
) {
    Column(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(200.dp).testTag("outside $tab")) { Text("Page $tab") }
        if (hasRow) {
            SwipeableRow(
                modifier = Modifier.testTag("row $tab"),
                startAction = RowAction("Modifier", DesignR.drawable.ic_pencil) { onAction("start $tab") },
                endAction = RowAction("Archiver", DesignR.drawable.ic_archive) { onAction("end $tab") },
            ) {
                Text("Ligne $tab")
            }
        }
    }
}

/** The app with a row on each of its pages, for as long as [hasRows] says so. */
@Composable
internal fun RowsApp(
    onAction: (String) -> Unit,
    hasRows: () -> Boolean = { true },
) {
    val navController = rememberNavController()
    LowCalcTheme(darkTheme = false) {
        AppNavHost(navController) { tab ->
            TabPage(
                tab = tab,
                navController = navController,
                day = { RowPage(tab, onAction, hasRow = hasRows()) },
                meals = { RowPage(tab, onAction, hasRow = hasRows()) },
                foods = { RowPage(tab, onAction, hasRow = hasRows()) },
                settings = { RowPage(tab, onAction, hasRow = hasRows()) },
            )
        }
    }
}
