@file:RequiresExtension(extension = Build.VERSION_CODES.S, version = 7)

package com.hippo.ehviewer.ktor

import android.net.http.HttpEngine
import android.net.http.HttpException
import android.net.http.NetworkException
import android.net.http.UploadDataProvider
import android.net.http.UploadDataSink
import android.net.http.UrlRequest
import android.net.http.UrlResponseInfo
import android.os.Build
import androidx.annotation.RequiresExtension
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.callContext
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.ConnectTimeoutException
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headers
import io.ktor.util.date.GMTDate
import io.ktor.util.flattenForEach
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import io.ktor.utils.io.writeFully
import io.ktor.utils.io.writer
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

internal class CronetRequestCompletion<T>(
    private val continuation: CancellableContinuation<T>,
) {
    companion object {
        private const val WAITING_FOR_RESPONSE = 0
        private const val READING_RESPONSE = 1
        private const val TIMED_OUT = 2
        private const val TERMINAL = 3
        const val CANCELLED_MESSAGE = "Cronet request was cancelled"
    }

    // At most one Cronet read is outstanding; the writer copies the chunk before reading again.
    val chunks = Channel<ByteBuffer>(1)
    private val activity = Channel<Unit>(Channel.CONFLATED)
    private val timeoutPhase = AtomicInteger(WAITING_FOR_RESPONSE)

    fun onResponseStarted(): Boolean {
        if (!timeoutPhase.compareAndSet(WAITING_FOR_RESPONSE, READING_RESPONSE)) return false
        activity.trySend(Unit)
        return true
    }

    fun onReadCompleted(buffer: ByteBuffer): Boolean {
        activity.trySend(Unit)
        return chunks.trySend(buffer).isSuccess
    }

    suspend fun watchTimeout(
        url: String,
        connectTimeout: Long?,
        socketTimeout: Long?,
        cancelRequest: () -> Unit,
    ) {
        while (true) {
            val phase = timeoutPhase.get()
            if (phase == TIMED_OUT || phase == TERMINAL) return
            val timeout = if (phase == WAITING_FOR_RESPONSE) connectTimeout else socketTimeout
            val signalled = if (timeout == null) {
                activity.receive()
                true
            } else {
                withTimeoutOrNull(timeout) { activity.receive() } != null
            }
            if (!signalled) {
                val expectedPhase = if (phase == WAITING_FOR_RESPONSE) WAITING_FOR_RESPONSE else READING_RESPONSE
                if (!timeoutPhase.compareAndSet(expectedPhase, TIMED_OUT)) continue
                val error = if (expectedPhase == WAITING_FOR_RESPONSE) {
                    ConnectTimeoutException(url, timeout)
                } else {
                    SocketTimeoutException("Socket timeout after $timeout ms")
                }
                chunks.close(error)
                if (expectedPhase == WAITING_FOR_RESPONSE) fail(error)
                cancelRequest()
                return
            }
        }
    }

    fun finish(): Boolean {
        while (true) {
            val phase = timeoutPhase.get()
            if (phase == TIMED_OUT || phase == TERMINAL) return false
            if (timeoutPhase.compareAndSet(phase, TERMINAL)) {
                activity.trySend(Unit)
                return true
            }
        }
    }

    fun cancel(cause: CancellationException): Boolean {
        if (!finish()) return false
        chunks.close(cause)
        return continuation.cancel(cause)
    }

    fun onSucceeded(): Boolean {
        if (!finish()) return false
        chunks.close()
        return true
    }

    fun onFailed(error: Throwable): Boolean {
        if (!finish()) return false
        chunks.close(error)
        fail(error)
        return true
    }

    @OptIn(InternalCoroutinesApi::class)
    fun resume(value: T): Boolean {
        val token = continuation.tryResume(value) ?: return false
        continuation.completeResume(token)
        return true
    }

    @OptIn(InternalCoroutinesApi::class)
    fun fail(error: Throwable): Boolean {
        val token = continuation.tryResumeWithException(error) ?: return false
        continuation.completeResume(token)
        return true
    }

    fun onCanceled(cause: CancellationException = CancellationException(CANCELLED_MESSAGE)): Boolean {
        if (!finish()) return false
        chunks.close(cause)
        return continuation.cancel(cause)
    }
}

class CronetEngine(override val config: CronetConfig) : HttpClientEngineBase("Cronet") {
    // Limit thread to 1 since we are async & non-blocking
    // TODO: Investigate https://github.com/FooIbar/EhViewer/issues/2854
    // override val dispatcher = Dispatchers.Default.limitedParallelism(1)

    override val supportedCapabilities = setOf(HttpTimeoutCapability)

    private val executor = dispatcher.limitedParallelism(1).asExecutor()
    private val client = with(config) { HttpEngine.Builder(context).apply(config).build() }

    @InternalAPI
    override suspend fun execute(data: HttpRequestData) = executeHttpRequest(callContext(), data)

    private suspend fun executeHttpRequest(
        callContext: CoroutineContext,
        data: HttpRequestData,
    ) = suspendCancellableCoroutine { continuation ->
        val completion = CronetRequestCompletion(continuation)
        val requestTime = GMTDate()
        // Detached from callContext.job: a structured child would keep the request job alive while
        // the watchdog waits for its next activity signal.
        val watchdogScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        val callback = object : UrlRequest.Callback {
            override fun onRedirectReceived(request: UrlRequest, info: UrlResponseInfo, newLocationUrl: String) {
                // Redirects belong to Ktor, including cookie processing and policy.
                if (completion.finish()) {
                    completion.resume(
                        info.toHttpResponseData(
                            requestTime = requestTime,
                            callContext = callContext,
                        ),
                    )
                }
                watchdogScope.cancel()
                request.cancel()
            }

            override fun onResponseStarted(request: UrlRequest, info: UrlResponseInfo) {
                if (!completion.onResponseStarted() || !continuation.isActive) {
                    request.cancel()
                    return
                }
                completion.resume(
                    info.toHttpResponseData(
                        requestTime = requestTime,
                        callContext = callContext,
                        responseBody = writer(callContext.job) {
                            // Keep the buffer private to this request. After cancellation Cronet
                            // may still be writing into it until its terminal callback arrives.
                            val buffer = ByteBuffer.allocateDirect(32 * 1024)
                            try {
                                request.read(buffer)
                                completion.chunks.consumeEach { filled ->
                                    filled.flip()
                                    channel.writeFully(filled)
                                    channel.flush()
                                    filled.clear()
                                    request.read(filled)
                                }
                            } catch (t: Throwable) {
                                request.cancel()
                                throw t
                            }
                        }.channel,
                    ),
                )
            }

            override fun onReadCompleted(request: UrlRequest, info: UrlResponseInfo, byteBuffer: ByteBuffer) {
                // Never block a Cronet network thread: if the consumer cannot take the chunk the
                // request is either cancelled or gone, so abort instead of stalling here.
                if (!completion.onReadCompleted(byteBuffer)) {
                    request.cancel()
                }
            }

            override fun onSucceeded(request: UrlRequest, info: UrlResponseInfo) {
                completion.onSucceeded()
                watchdogScope.cancel()
            }

            override fun onFailed(request: UrlRequest, info: UrlResponseInfo?, error: HttpException) {
                val cause = if (info == null && error is NetworkException && error.isImmediatelyRetryable &&
                    error.errorCode in retryableNetworkErrors
                ) {
                    RetryableConnectionFailure(error)
                } else {
                    error
                }
                completion.onFailed(cause)
                watchdogScope.cancel()
            }

            override fun onCanceled(request: UrlRequest, info: UrlResponseInfo?) {
                completion.onCanceled()
                watchdogScope.cancel()
            }
        }

        val request = client.newUrlRequestBuilder(data.url.toString(), executor, callback).apply {
            setHttpMethod(data.method.value)
            data.headers.flattenForEach { key, value -> addHeader(key, value) }
            data.body.contentType?.let { addHeader(HttpHeaders.ContentType, it.toString()) }
            data.body.contentLength?.let { addHeader(HttpHeaders.ContentLength, it.toString()) }
            data.body.toUploadDataProvider()?.let { setUploadDataProvider(it, executor) }
        }.build()

        request.start()
        callContext.job.invokeOnCompletion { cause ->
            watchdogScope.cancel()
            if (cause is CancellationException) completion.cancel(cause)
            request.cancel()
        }

        val timeoutConfig = data.getCapabilityOrNull(HttpTimeoutCapability)
        val connectTimeout = timeoutConfig?.connectTimeoutMillis
            ?.takeUnless { it == Long.MAX_VALUE }
            ?.takeIf { it > 0 }
        val socketTimeout = timeoutConfig?.socketTimeoutMillis
            ?.takeUnless { it == Long.MAX_VALUE }
            ?.takeIf { it > 0 }
        if (connectTimeout != null || socketTimeout != null) {
            watchdogScope.launch {
                completion.watchTimeout(data.url.toString(), connectTimeout, socketTimeout, request::cancel)
            }
        }
    }
}

private val retryableNetworkErrors = setOf(
    NetworkException.ERROR_CONNECTION_CLOSED,
    NetworkException.ERROR_CONNECTION_RESET,
    NetworkException.ERROR_NETWORK_CHANGED,
)

private fun UrlResponseInfo.toHttpResponseData(
    requestTime: GMTDate,
    callContext: CoroutineContext,
    responseBody: ByteReadChannel = ByteReadChannel.Empty,
) = HttpResponseData(
    statusCode = HttpStatusCode.fromValue(httpStatusCode),
    requestTime = requestTime,
    headers = headers {
        headers.asMap.forEach { (key, value) ->
            appendAll(key, value)
        }
    },
    version = when (negotiatedProtocol) {
        "h2" -> HttpProtocolVersion.HTTP_2_0
        "h3" -> HttpProtocolVersion.QUIC
        "quic/1+spdy/3" -> HttpProtocolVersion.SPDY_3
        else -> HttpProtocolVersion.HTTP_1_1
    },
    body = responseBody,
    callContext = callContext,
)

private fun OutgoingContent.toUploadDataProvider() = when (this) {
    is OutgoingContent.NoContent -> null
    is OutgoingContent.ByteArrayContent -> object : UploadDataProvider() {
        val buffer = ByteBuffer.wrap(bytes()).slice()
        override fun getLength() = buffer.limit().toLong()
        override fun read(uploadDataSink: UploadDataSink, byteBuffer: ByteBuffer) {
            byteBuffer.put(buffer)
            uploadDataSink.onReadSucceeded(false)
        }
        override fun rewind(uploadDataSink: UploadDataSink) {
            buffer.position(0)
            uploadDataSink.onRewindSucceeded()
        }
    }
    else -> error("UnsupportedContentType $this")
}
