package io.github.tbltgr.lowcalc.feature.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider

/** Stands for the file picker of the system: it notes what is asked, and answers when told to. */
internal class FakePicker : ActivityResultRegistryOwner {
    private var request = 0

    /** What each launch asked, as the system would get it. */
    val asked = mutableListOf<Intent>()
    var missing = false

    override val activityResultRegistry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                if (missing) throw ActivityNotFoundException("No picker")
                request = requestCode
                asked += contract.createIntent(ApplicationProvider.getApplicationContext(), input)
            }
        }

    fun pick(document: Uri = PICKED_DOCUMENT) {
        activityResultRegistry.dispatchResult(request, Activity.RESULT_OK, Intent().setData(document))
    }

    fun cancel() {
        activityResultRegistry.dispatchResult(request, Activity.RESULT_CANCELED, null)
    }

    @Composable
    fun Hosting(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides this, content = content)
    }
}
