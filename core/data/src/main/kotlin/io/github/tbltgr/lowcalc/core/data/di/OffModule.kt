package io.github.tbltgr.lowcalc.core.data.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tbltgr.lowcalc.core.data.off.OpenFoodFactsCatalog
import io.github.tbltgr.lowcalc.core.data.off.openFoodFactsClient
import io.github.tbltgr.lowcalc.core.domain.scan.ProductCatalog
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object OffModule {
    @Provides
    @Singleton
    fun productCatalog(
        @ApplicationContext context: Context,
    ): ProductCatalog = OpenFoodFactsCatalog(openFoodFactsClient(), userAgent(context))
}

/** The version of the installed app, which this module cannot read from `app`. */
internal fun userAgent(context: Context): String =
    "LowCalc/" +
        context.packageManager
            .getPackageInfo(context.packageName, 0)
            .versionName
            .orEmpty()
