package io.github.tbltgr.lowcalc.core.data.off

import io.github.tbltgr.lowcalc.core.domain.scan.ProductCatalog
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import io.github.tbltgr.lowcalc.core.domain.food.isBarcode
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.IOException
import java.io.InterruptedIOException
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_OK
import java.net.SocketException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

internal val OPEN_FOOD_FACTS = "https://world.openfoodfacts.org/".toHttpUrl()

private const val FIELDS = "code,product_name,product_name_fr,product_quantity_unit,nutriments"

/** The fields asked for hold a few thousand bytes. */
private const val MAX_ANSWER_BYTES = 1L shl 20

/** The whole lookup, name resolution and body included. */
private val TIMEOUT = 10.seconds

/** A client that sends nothing about the phone, keeps nothing and never asks twice. */
internal fun openFoodFactsClient(): OkHttpClient =
    OkHttpClient
        .Builder()
        // No cleartext.
        .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
        .followRedirects(false)
        .followSslRedirects(false)
        // The service allows 15 reads a minute per address.
        .retryOnConnectionFailure(false)
        // OkHttp asks again after a 503 with "Retry-After: 0", whatever the setting above.
        .addNetworkInterceptor { chain ->
            chain
                .proceed(chain.request())
                .newBuilder()
                .removeHeader("Retry-After")
                .build()
        }
        // No connection is kept: one gone stale would fail the next lookup, which is not retried.
        .connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
        .build()

internal class OpenFoodFactsCatalog(
    private val client: OkHttpClient,
    private val userAgent: String,
    private val server: HttpUrl = OPEN_FOOD_FACTS,
) : ProductCatalog {
    override suspend fun lookUp(barcode: String): ProductLookup {
        if (!isBarcode(barcode)) return ProductLookup.NotFound
        // The timeout of OkHttp cannot interrupt a name resolution, this one can.
        return withTimeoutOrNull(TIMEOUT) { client.newCall(request(barcode)).answer(barcode) }
            ?: ProductLookup.TimedOut
    }

    private fun request(barcode: String): Request {
        val url =
            server
                .newBuilder()
                .addPathSegments("api/v2/product")
                .addPathSegment("$barcode.json")
                // Encoded, to keep the commas.
                .addEncodedQueryParameter("fields", FIELDS)
                .build()
        return Request
            .Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()
    }
}

/** Runs the call and reads its answer. Cancelling the coroutine cancels the call at any stage. */
private suspend fun Call.answer(barcode: String): ProductLookup =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException,
                ) = continuation.resume(e.toLookup())

                override fun onResponse(
                    call: Call,
                    response: Response,
                ) = continuation.resume(response.use { it.toLookup(barcode) })
            },
        )
    }

/** Why no answer came. */
private fun IOException.toLookup(): ProductLookup =
    when (this) {
        is InterruptedIOException -> ProductLookup.TimedOut

        // No name resolution, no route, no network or nothing listening.
        is UnknownHostException, is SocketException -> ProductLookup.Offline

        // TLS, the protocol, or a connection closed without an answer.
        else -> ProductLookup.Unavailable
    }

private fun Response.toLookup(barcode: String): ProductLookup =
    when (code) {
        HTTP_OK -> {
            body.readAnswer()?.toLookup(barcode) ?: ProductLookup.InvalidResponse
        }

        HTTP_NOT_FOUND -> {
            if (body.readAnswer()?.isNotFound == true) ProductLookup.NotFound else ProductLookup.Unavailable
        }

        else -> {
            ProductLookup.Unavailable
        }
    }

/** Null when the body is cut short, too large or not the expected JSON. */
private fun ResponseBody.readAnswer(): OffAnswer? =
    try {
        val source = source()
        // The size after decompression, read no further than the bound.
        if (source.request(MAX_ANSWER_BYTES + 1)) null else parseAnswer(source.buffer.readUtf8())
    } catch (_: IOException) {
        null
    }
