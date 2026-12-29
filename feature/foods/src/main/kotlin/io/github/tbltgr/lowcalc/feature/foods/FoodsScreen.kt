package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.component.EmptyState
import io.github.tbltgr.lowcalc.core.designsystem.component.ScreenHeader

@Composable
fun FoodsScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.foods_title))
        EmptyState(
            title = stringResource(R.string.foods_empty_title),
            message = stringResource(R.string.foods_empty_message),
            modifier = Modifier.verticalScroll(rememberScrollState()),
        )
    }
}
