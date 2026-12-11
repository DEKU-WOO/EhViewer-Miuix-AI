package com.hippo.ehviewer.gallery

import androidx.collection.SieveCache
import androidx.collection.mutableIntObjectMapOf
import arrow.fx.coroutines.ExitCase
import arrow.fx.coroutines.bracketCase
import com.ehviewer.core.model.GalleryInfo
import com.ehviewer.core.util.isAtLeastO
import com.ehviewer.core.util.withNonCancellableContext
import com.hippo.ehviewer.EhDB
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.image.Image
import com.hippo.ehviewer.image.ImageSource
import com.hippo.ehviewer.util.FileUtils
import com.hippo.ehviewer.util.OSUtils
import com.hippo.ehviewer.util.detectAds
import com.hippo.ehviewer.util.displayString
import java.util.WeakHashMap
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.atomics.AtomicInt
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import moe.tarsin.coroutines.NamedMutex
import moe.tarsin.coroutines.withLock
import okio.Path

private val progressScope = CoroutineScope(Dispatchers.IO)
private const val MAX_CACHE_SIZE = 320 * 1024 * 1024
private const val MIN_CACHE_SIZE = 256 * 1024 * 1024
private val activeLoaders = WeakHashMap<PageLoader, Unit>()

internal fun trimReaderMemory() {
    val loaders = synchronized(activeLoaders) { activeLoaders.keys.toList() }
    loaders.forEach { it.trimIdleImages() }
}

abstract class PageLoader(val scope: CoroutineScope, val info: GalleryInfo?, startPage: Int, val size: Int, val hasAds: Boolean = false) : AutoCloseable {
    var startPage = startPage.coerceIn(0, size - 1)

    private val jobs = mutableIntObjectMapOf<Job>()
    private val mutex = NamedMutex<Int>()
    private val semaphore = Semaphore(4)

    private val cache = SieveCache<Int, Image>(
        maxSize = if (isAtLeastO) {
            (OSUtils.totalMemory / 8).toInt().coerceIn(MIN_CACHE_SIZE, MAX_CACHE_SIZE)
        } else {
            (OSUtils.appMaxMemory / 3 * 2).toInt()
        },
        sizeOf = { _, v -> v.allocationSize.toInt() },
        onEntryRemoved = { k, o, n, _ -> if (o.unpin()) n ?: notifyPageWait(k) },
    )

    private suspend fun atomicallyDecodeAndUpdate(index: Int) {
        bracketCase(
            { openSource(index) },
            { src ->
                withNonCancellableContext {
                    notifyPageSucceed(index, Image.decode(src, hasAds && detectAds(index, size)))
                }
            },
            { src, case -> if (case !is ExitCase.Completed) src.close() },
        )
    }

    private val lock = ReentrantReadWriteLock()

    private inline fun <T> withReadLock(action: () -> T): T {
        val readLock = lock.readLock()
        readLock.lock()
        return try {
            action()
        } finally {
            if (lock.readHoldCount > 0) {
                readLock.unlock()
            }
        }
    }

    private inline fun <T> withWriteLock(action: () -> T): T {
        val writeLock = lock.writeLock()
        writeLock.lock()
        return try {
            action()
        } finally {
            if (writeLock.isHeldByCurrentThread) {
                writeLock.unlock()
            }
        }
    }

    val pages = (0 until size).map { Page(it) }

    private val prefetchPageCount = Settings.preloadImage.value

    fun restart() {
        synchronized(jobs) {
            jobs.forEach { _, job -> job.cancel() }
            jobs.clear()
        }
        withWriteLock { cache.evictAll() }
        pages.forEach(Page::reset)
    }

    private val prevIndex = AtomicInt(-1)

    init {
        synchronized(activeLoaders) { activeLoaders[this] = Unit }
    }

    internal fun trimIdleImages() = withWriteLock {
        val current = prevIndex.load()
        val candidates = mutableListOf<Int>()
        cache.forEach { index, image ->
            if (index != current && image.refcnt.load() == 1) candidates += index
        }
        candidates.forEach { cache.remove(it) }
    }

    fun retryPage(index: Int, orgImg: Boolean = false) {
        notifyPageWait(index)
        withWriteLock { cache.remove(index) }
        onRequest(index, true, orgImg)
    }

    protected abstract fun prefetchPages(pages: List<Int>, bounds: IntRange)

    protected abstract fun onRequest(index: Int, force: Boolean = false, orgImg: Boolean = false)

    fun notifyPageWait(index: Int) {
        pages[index].reset()
    }

    fun notifyPagePercent(index: Int, percent: Float) {
        pages[index].statusFlow.update {
            when (it) {
                is PageStatus.Loading -> it.apply { progress.update { percent } }
                else -> PageStatus.Loading(MutableStateFlow(percent))
            }
        }
    }

    fun notifyPageSucceed(index: Int, image: Image, replaceCache: Boolean = true) {
        if (replaceCache) withWriteLock { cache[index] = image }
        pages[index].statusFlow.update { if (image.hasQrCode) PageStatus.Blocked(image) else PageStatus.Ready(image) }
    }

    fun notifyPageFailed(index: Int, error: String?) {
        pages[index].statusFlow.update { PageStatus.Error(error) }
    }

    override fun close() {
        synchronized(activeLoaders) { activeLoaders.remove(this) }
        synchronized(jobs) {
            jobs.forEach { _, job -> job.cancel() }
            jobs.clear()
        }
        withWriteLock { cache.evictAll() }
        info?.run {
            progressScope.launch {
                EhDB.putReadProgress(gid, startPage)
            }
        }
    }

    abstract val title: String

    protected abstract fun getImageExtension(index: Int): String?

    fun getImageFilename(index: Int): String? = getImageExtension(index)?.let {
        FileUtils.sanitizeFilename("$title - ${index + 1}.${it.lowercase()}")
    }

    fun request(index: Int) {
        val activeWindow = prefetchPageCount + 4
        synchronized(jobs) {
            jobs.removeIf { k, job ->
                if (!job.isActive) {
                    true
                } else if (abs(k - index) > activeWindow) {
                    job.cancel()
                    true
                } else {
                    false
                }
            }
        }

        val prefetchRange = if (index >= prevIndex.load()) {
            index + 1..(index + prefetchPageCount).coerceAtMost(size - 1)
        } else {
            index - 1 downTo (index - prefetchPageCount).coerceAtLeast(0)
        }
        prevIndex.store(index)
        val image = withReadLock { cache[index] }
        if (image != null) {
            notifyPageSucceed(index, image, false)
        } else {
            notifyPageWait(index)
            onRequest(index)
        }

        // Prefetch to disk
        val pagesAbsent = prefetchRange.filter {
            when (pages[it].status) {
                PageStatus.Queued, is PageStatus.Error -> true
                else -> false
            }
        }
        val start = if (prefetchRange.step > 0) prefetchRange.first else prefetchRange.last
        val end = if (prefetchRange.step > 0) prefetchRange.last else prefetchRange.first
        prefetchPages(pagesAbsent, start - 5..end + 5)

        triggerPreDecode(index)
    }

    open fun isSourceAvailable(index: Int): Boolean = false

    fun triggerPreDecode(currentIndex: Int) {
        val targets = calculatePreDecodeRange(currentIndex, windowSize = 2, totalPages = size)
        targets.forEach { targetIndex ->
            if (isSourceAvailable(targetIndex)) {
                val cached = withReadLock { cache[targetIndex] }
                if (cached == null && pages[targetIndex].status is PageStatus.Queued) {
                    notifySourceReady(targetIndex)
                }
            }
        }
    }

    fun notifyPageFinished(index: Int) {
        val current = prevIndex.load()
        if (isWithinPreDecodeWindow(index, current, windowSize = 2)) {
            val cached = withReadLock { cache[index] }
            if (cached == null && pages[index].status is PageStatus.Queued) {
                notifySourceReady(index)
            }
        }
    }

    fun cancelRequest(index: Int) = synchronized(jobs) {
        jobs.remove(index)?.cancel()
    }

    abstract fun save(index: Int, file: Path): Boolean

    fun notifySourceReady(index: Int) = synchronized(jobs) {
        if (jobs[index]?.isActive != true) {
            val newJob = scope.launch {
                try {
                    mutex.withLock(index) {
                        semaphore.withPermit {
                            atomicallyDecodeAndUpdate(index)
                        }
                    }
                } catch (e: Throwable) {
                    if (e is CancellationException) {
                        notifyPageWait(index)
                        throw e
                    } else {
                        notifyPageFailed(index, e.displayString())
                    }
                }
            }
            jobs[index] = newJob
            newJob.invokeOnCompletion {
                synchronized(jobs) {
                    if (jobs[index] === newJob) {
                        jobs.remove(index)
                    }
                }
            }
        }
    }

    abstract fun openSource(index: Int): ImageSource
}

fun calculatePreDecodeRange(currentIndex: Int, windowSize: Int = 2, totalPages: Int): List<Int> {
    if (currentIndex !in 0 until totalPages || windowSize <= 0) return emptyList()
    val start = currentIndex + 1
    val end = (currentIndex + windowSize).coerceAtMost(totalPages - 1)
    return if (start <= end) (start..end).toList() else emptyList()
}

fun isWithinPreDecodeWindow(pageIndex: Int, currentIndex: Int, windowSize: Int = 2): Boolean {
    if (pageIndex < 0 || currentIndex < 0 || windowSize <= 0) return false
    return pageIndex in (currentIndex + 1)..(currentIndex + windowSize)
}
