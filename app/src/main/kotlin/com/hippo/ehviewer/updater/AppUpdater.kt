package com.hippo.ehviewer.updater

import com.ehviewer.core.files.write
import com.ehviewer.core.util.LogPriority
import com.ehviewer.core.util.logcat
import com.hippo.ehviewer.BuildConfig
import com.hippo.ehviewer.EhApplication.Companion.ktorClient
import com.hippo.ehviewer.EhApplication.Companion.noRedirectKtorClient
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.client.executeAndParseAs
import com.hippo.ehviewer.client.parseAs
import com.hippo.ehviewer.util.AppConfig
import com.hippo.ehviewer.util.bodyAsUtf8Text
import com.hippo.ehviewer.util.copyTo
import com.hippo.ehviewer.util.ensureSuccess
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.onDownload
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.toInputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlinx.io.asSource
import moe.tarsin.coroutines.runSuspendCatching
import okio.Path
import tachiyomi.data.release.GithubArtifacts
import tachiyomi.data.release.GithubCommitComparison
import tachiyomi.data.release.GithubRelease
import tachiyomi.data.release.GithubRepo
import tachiyomi.data.release.GithubWorkflowRuns

private const val LOG_TAG = "AppUpdater"
const val GITHUB_REPO = "DEKU-WOO/EhViewer-Miuix-AI"
private const val API_URL = "https://api.github.com/repos/$GITHUB_REPO"
private const val LATEST_RELEASE_URL = "$API_URL/releases/latest"
private const val LATEST_RELEASE_WEB_URL = "https://github.com/$GITHUB_REPO/releases/latest"
private const val UPDATER_USER_AGENT = "EhViewer-Miuix-AI-Updater"
private const val GITHUB_API_ACCEPT = "application/vnd.github+json"

private val RELEASE_TAG_REGEX = Regex("""/releases/tag/([^/?#"'\s<>]+)""", RegexOption.IGNORE_CASE)
private val EXPANDED_APK_HREF_REGEX = Regex("""href\s*=\s*["']([^"']*?/releases/download/[^"']*?\.apk)["']""", RegexOption.IGNORE_CASE)
private val RUN_NUMBER_REGEX = Regex("""(?:^|[-_.\s])r(\d+)(?:[-_.]ai|\.apk|$)""", RegexOption.IGNORE_CASE)

private data class UpdateCandidate(
    val label: String,
    val urlType: String,
    val url: String,
)

private class RateLimitException(val statusCode: Int) :
    IOException("HTTP $statusCode (GitHub API rate limit)")

object AppUpdater {
    fun currentMirrorConfig(): UpdateMirrorConfig = UpdateMirrorConfig(
        useMirror = Settings.useMirror.value,
        selectedMirror = UpdateMirrorOption.fromId(Settings.selectedMirrorId.value),
        customMirrorPrefix = Settings.customMirrorPrefix.value,
    )

    suspend fun checkForUpdate(
        forceCheck: Boolean = false,
        returnLatestIfNoUpdate: Boolean = false,
    ): Release? {
        val now = Clock.System.now()
        val interval = Settings.updateIntervalDays.value
        if (!UpdateCheckGate.shouldCheck(forceCheck, Settings.lastUpdateTime, interval, now.epochSeconds)) {
            return null
        }

        if (Settings.useCIUpdateChannel.value) {
            val curSha = BuildConfig.COMMIT_SHA
            val branch = runSuspendCatching {
                ghStatement(API_URL).executeAndParseAs<GithubRepo>().defaultBranch
            }.getOrDefault("main")
            val workflowRunsUrl = "$API_URL/actions/workflows/ci.yml/runs?branch=$branch&event=push&status=success&per_page=1"
            val workflowRun = runSuspendCatching {
                ghStatement(workflowRunsUrl).executeAndParseAs<GithubWorkflowRuns>().workflowRuns.firstOrNull()
            }.getOrNull()
            if (workflowRun != null) {
                val shortSha = workflowRun.headSha.take(7)
                val hasCIUpdate = shortSha != curSha
                if (hasCIUpdate || returnLatestIfNoUpdate) {
                    val archiveUrl = runSuspendCatching {
                        ghStatement(workflowRun.artifactsUrl)
                            .executeAndParseAs<GithubArtifacts>()
                            .getDownloadLink()
                    }.getOrDefault("")
                    // A successful workflow may publish no artifact. Let the release
                    // channel fallback handle that case instead of returning a broken URL.
                    if (archiveUrl.isNotBlank()) {
                        // A successful check is throttled; failed checks remain retryable.
                        Settings.lastUpdateTime = now.epochSeconds
                        val changelog = runSuspendCatching {
                            val commitComparisonUrl = "$API_URL/compare/$curSha...$shortSha"
                            val result = ghStatement(commitComparisonUrl).executeAndParseAs<GithubCommitComparison>()
                            result.commits.joinToString("\n") { commit ->
                                "- ${commit.commit.message.takeWhile { it != '\n' }} (@${commit.commit.author.name})"
                            }
                        }.getOrDefault(workflowRun.title)
                        return Release(
                            version = shortSha,
                            changelog = changelog,
                            downloadLink = archiveUrl,
                            releaseTitle = workflowRun.title,
                            releaseUrl = workflowRun.htmlUrl
                                ?: "https://github.com/$GITHUB_REPO/actions/runs/${workflowRun.id}",
                            apkSize = 0L,
                            publishedAt = "",
                            isCI = true,
                            hasUpdate = hasCIUpdate,
                        )
                    }
                }
            }
        }

        val curVersion = BuildConfig.RAW_VERSION_NAME
        val mirrorConfig = currentMirrorConfig()
        val apiCandidates = buildMetadataCandidates(mirrorConfig)
        var lastError: Throwable? = null
        var webFallbackAttempted = false

        for (candidate in apiCandidates) {
            val attempt = runSuspendCatching {
                fetchGithubReleaseApi(candidate.url)
            }
            if (attempt.isSuccess) {
                val release = attempt.getOrThrow()
                Settings.lastUpdateTime = now.epochSeconds
                val resolved = resolveRelease(release, curVersion, returnLatestIfNoUpdate)
                logcat(LOG_TAG, LogPriority.INFO) {
                    "检查更新成功 (${candidate.label} [${candidate.urlType}]): 当前=$curVersion, 最新=${release.version}, 有更新=${compareVersions(release.version, curVersion) > 0}"
                }
                return resolved
            } else {
                val err = attempt.exceptionOrNull()
                if (err is CancellationException) throw err
                lastError = err
                logcat(LOG_TAG, LogPriority.INFO) {
                    "检查更新通道失败 (${candidate.label} [${candidate.urlType}]): ${err?.message ?: err?.javaClass?.simpleName}"
                }
                if (err is RateLimitException && !webFallbackAttempted) {
                    webFallbackAttempted = true
                    logcat(LOG_TAG, LogPriority.INFO) {
                        "检测到 GitHub API 匿名限流 (HTTP ${err.statusCode})，立即切换 releases/latest 网页重定向解析"
                    }
                    val webFallback = runSuspendCatching {
                        fetchLatestReleaseViaWebRedirect(mirrorConfig)
                    }
                    if (webFallback.isSuccess) {
                        val (label, release) = webFallback.getOrThrow()
                        Settings.lastUpdateTime = now.epochSeconds
                        val resolved = resolveRelease(release, curVersion, returnLatestIfNoUpdate)
                        logcat(LOG_TAG, LogPriority.INFO) {
                            "检查更新网页兜底成功 ($label [web-redirect]): 当前=$curVersion, 最新=${release.version}, 有更新=${compareVersions(release.version, curVersion) > 0}"
                        }
                        return resolved
                    } else {
                        val webErr = webFallback.exceptionOrNull()
                        if (webErr is CancellationException) throw webErr
                        logcat(LOG_TAG, LogPriority.INFO) {
                            "检查更新网页兜底失败 [web-redirect]: ${webErr?.message ?: webErr?.javaClass?.simpleName}"
                        }
                        lastError = webErr ?: lastError
                    }
                }
            }
        }

        // 所有 API 通道失败时，回退到 GitHub 网页 releases/latest 重定向解析（禁止自动重定向）
        if (!webFallbackAttempted) {
            val webFallback = runSuspendCatching {
                fetchLatestReleaseViaWebRedirect(mirrorConfig)
            }
            if (webFallback.isSuccess) {
                val (label, release) = webFallback.getOrThrow()
                Settings.lastUpdateTime = now.epochSeconds
                val resolved = resolveRelease(release, curVersion, returnLatestIfNoUpdate)
                logcat(LOG_TAG, LogPriority.INFO) {
                    "检查更新网页兜底成功 ($label [web-redirect]): 当前=$curVersion, 最新=${release.version}, 有更新=${compareVersions(release.version, curVersion) > 0}"
                }
                return resolved
            } else {
                val webErr = webFallback.exceptionOrNull()
                if (webErr is CancellationException) throw webErr
                logcat(LOG_TAG, LogPriority.INFO) {
                    "检查更新网页兜底失败 [web-redirect]: ${webErr?.message ?: webErr?.javaClass?.simpleName}"
                }
                lastError = webErr ?: lastError
            }
        }

        throw lastError ?: IOException("无法获取最新版本信息，请稍后重试")
    }

    /**
     * 把远端 Release 与当前版本解析为待展示的 [Release]。
     *
     * [returnLatestIfNoUpdate] 为 true 时，即使已是最新版本也回传当前版本说明，供更新页常驻展示；
     * 为 false 时没有新版本就返回 null。
     */
    fun resolveRelease(
        release: GithubRelease,
        curVersion: String,
        returnLatestIfNoUpdate: Boolean,
    ): Release? {
        val latestVersion = release.version
        val hasUpdate = compareVersions(latestVersion, curVersion) > 0
        if (!hasUpdate && !returnLatestIfNoUpdate) return null
        val downloadLink = release.getDownloadLink()
        val matchedAsset = release.getMatchedAsset()
        // 有更新但缺少安装包时仍然返回，由弹窗引导用户去发布页，而不是把更新整个吞掉。
        return Release(
            version = latestVersion,
            changelog = release.info,
            downloadLink = downloadLink,
            releaseTitle = release.name ?: latestVersion,
            releaseUrl = release.releaseLink,
            apkSize = matchedAsset?.size ?: 0L,
            apkDigest = matchedAsset?.digest,
            publishedAt = release.publishedAt?.take(10).orEmpty(),
            isCI = false,
            hasUpdate = hasUpdate,
        )
    }

    fun compareVersions(v1: String, v2: String): Int {
        val clean1 = v1.trim().removePrefix("v").removePrefix("V")
        val clean2 = v2.trim().removePrefix("v").removePrefix("V")

        val base1 = clean1.substringBefore("-").substringBefore("_")
        val base2 = clean2.substringBefore("-").substringBefore("_")
        val hasPre1 = clean1.contains("-") || clean1.contains("_")
        val hasPre2 = clean2.contains("-") || clean2.contains("_")

        val parts1 = base1.split(".").mapNotNull { it.toIntOrNull() }
        val parts2 = base2.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(parts1.size, parts2.size)

        for (i in 0 until maxLen) {
            val num1 = parts1.getOrElse(i) { 0 }
            val num2 = parts2.getOrElse(i) { 0 }
            if (num1 != num2) {
                return num1.compareTo(num2)
            }
        }

        // 同主版本号下优先按 CI 构建号 r<N> 数值比较（避免 r10 < r2）
        val run1 = RUN_NUMBER_REGEX.find(clean1)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val run2 = RUN_NUMBER_REGEX.find(clean2)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (run1 != null && run2 != null) {
            return run1.compareTo(run2)
        }
        if (run1 != null && clean2.contains("local", ignoreCase = true)) return 1
        if (run2 != null && clean1.contains("local", ignoreCase = true)) return -1

        if (!hasPre1 && hasPre2) return 1
        if (hasPre1 && !hasPre2) return -1

        return clean1.compareTo(clean2)
    }

    suspend fun downloadUpdate(
        url: String,
        path: Path,
        onProgress: ((progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit)? = null,
    ) {
        val isZip = url.endsWith("zip", ignoreCase = true)
        val isGhApi = url.startsWith("https://api.github.com", ignoreCase = true)
        val mirrorConfig = currentMirrorConfig()
        val candidates = if (isGhApi) {
            listOf(UpdateCandidate("GitHub API 直连", "direct-api", url))
        } else {
            buildDownloadCandidates(url, mirrorConfig)
        }

        var lastError: Throwable? = null
        for (candidate in candidates) {
            val attempt = runSuspendCatching {
                logcat(LOG_TAG, LogPriority.INFO) {
                    "开始下载更新 (${candidate.label} [${candidate.urlType}]): ${candidate.url}"
                }
                val statement = ktorClient.prepareGet(candidate.url) {
                    header(HttpHeaders.UserAgent, UPDATER_USER_AGENT)
                    if (isGhApi && !isZip) {
                        headers.remove(HttpHeaders.Accept)
                        header(HttpHeaders.Accept, ContentType.Application.OctetStream.toString())
                    }
                    timeout {
                        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                        connectTimeoutMillis = 30_000
                        socketTimeoutMillis = 30_000
                    }
                    if (onProgress != null) {
                        onDownload { done, total ->
                            val progress = if (total != null && total > 0L) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                            onProgress(progress, done, total ?: 0L)
                        }
                    }
                }
                statement.execute { response ->
                    response.status.ensureSuccess()
                    if (isZip) {
                        response.bodyAsChannel().toInputStream().use { stream ->
                            ZipInputStream(stream).use { zip ->
                                zip.nextEntry
                                path.write { transferFrom(zip.asSource()) }
                            }
                        }
                    } else {
                        response.bodyAsChannel().copyTo(path)
                    }
                }
            }
            if (attempt.isSuccess) {
                logcat(LOG_TAG, LogPriority.INFO) {
                    "下载更新完成 (${candidate.label} [${candidate.urlType}])"
                }
                return
            } else {
                val err = attempt.exceptionOrNull()
                if (err is CancellationException) throw err
                lastError = err
                logcat(LOG_TAG, LogPriority.INFO) {
                    "下载通道失败 (${candidate.label} [${candidate.urlType}]): ${err?.message ?: err?.javaClass?.simpleName}"
                }
                runCatching { path.toFile().delete() }
            }
        }

        throw lastError ?: IOException("安装包下载失败，请检查网络或切换镜像源")
    }

    private suspend fun fetchGithubReleaseApi(url: String): GithubRelease =
        ghStatement(url).execute { response ->
            val code = response.status.value
            if (code == 403 || code == 429) {
                throw RateLimitException(code)
            }
            response.status.ensureSuccess()
            response.bodyAsUtf8Text().parseAs<GithubRelease>()
        }

    private fun buildMetadataCandidates(config: UpdateMirrorConfig): List<UpdateCandidate> =
        buildCandidates(config, LATEST_RELEASE_URL, api = true)

    private fun buildWebCandidates(config: UpdateMirrorConfig): List<UpdateCandidate> =
        buildCandidates(config, LATEST_RELEASE_WEB_URL, api = false)

    private fun buildDownloadCandidates(rawUrl: String, config: UpdateMirrorConfig): List<UpdateCandidate> =
        buildCandidates(config, rawUrl, api = false)

    private fun buildCandidates(
        config: UpdateMirrorConfig,
        targetUrl: String,
        api: Boolean,
    ): List<UpdateCandidate> {
        val list = mutableListOf<UpdateCandidate>()
        if (config.useMirror) {
            val selectedPrefix = config.effectiveMirrorPrefix()
            if (selectedPrefix.isNotBlank()) {
                list += UpdateCandidate(
                    label = "${config.selectedMirror.label} 镜像",
                    urlType = if (api) "mirror-api" else "mirror",
                    url = "$selectedPrefix$targetUrl",
                )
            }
            UpdateMirrorOption.entries
                .filter { it != UpdateMirrorOption.CUSTOM && it != config.selectedMirror }
                .forEach { fallback ->
                    list += UpdateCandidate(
                        label = "${fallback.label} (备用)",
                        urlType = if (api) "mirror-api" else "mirror",
                        url = "${fallback.defaultPrefix}$targetUrl",
                    )
                }
        }
        list += UpdateCandidate(
            label = "GitHub 直连",
            urlType = if (api) "direct-api" else "direct",
            url = targetUrl,
        )
        return list
    }

    private suspend fun fetchLatestReleaseViaWebRedirect(
        config: UpdateMirrorConfig,
    ): Pair<String, GithubRelease> {
        val webCandidates = buildWebCandidates(config)
        var lastError: Throwable? = null

        for (candidate in webCandidates) {
            val attempt = runSuspendCatching {
                val tagName = noRedirectKtorClient.prepareGet(candidate.url) {
                    header(HttpHeaders.UserAgent, UPDATER_USER_AGENT)
                    timeout {
                        requestTimeoutMillis = 15_000
                        connectTimeoutMillis = 12_000
                        socketTimeoutMillis = 15_000
                    }
                }.execute { resp ->
                    val location = resp.headers[HttpHeaders.Location].orEmpty()
                    val tagFromLocation = RELEASE_TAG_REGEX.find(location)?.groupValues?.getOrNull(1)
                    if (!tagFromLocation.isNullOrBlank()) {
                        tagFromLocation
                    } else if (resp.status.value in 300..399) {
                        throw IOException("HTTP ${resp.status.value} 重定向未指向 /releases/tag/ (Location=${location.ifBlank { "<empty>" }})")
                    } else if (resp.status.isSuccess()) {
                        val body = resp.bodyAsText()
                        RELEASE_TAG_REGEX.find(body)?.groupValues?.getOrNull(1)
                            ?: throw IOException("网页未返回 /releases/tag/<tag> (HTTP ${resp.status.value})")
                    } else {
                        throw IOException("HTTP ${resp.status.value}")
                    }
                }

                val apkUrl = resolveApkDownloadUrlFromExpandedPage(tagName, config)
                val apkName = apkUrl.substringAfterLast('/')
                val release = GithubRelease(
                    version = tagName,
                    name = tagName,
                    info = "通过 ${candidate.label} 检测到新版本 $tagName。",
                    releaseLink = "https://github.com/$GITHUB_REPO/releases/tag/$tagName",
                    publishedAt = null,
                    assets = listOf(
                        tachiyomi.data.release.GitHubAssets(
                            url = apkUrl,
                            name = apkName,
                            size = 0L,
                            browserDownloadUrl = apkUrl,
                        ),
                    ),
                )
                candidate.label to release
            }

            if (attempt.isSuccess) {
                return attempt.getOrThrow()
            } else {
                val err = attempt.exceptionOrNull()
                if (err is CancellationException) throw err
                lastError = err
                logcat(LOG_TAG, LogPriority.INFO) {
                    "网页重定向兜底失败 (${candidate.label} [web-redirect]): ${err?.message ?: err?.javaClass?.simpleName}"
                }
            }
        }

        throw lastError ?: IOException("GitHub releases/latest 网页重定向解析失败")
    }

    private suspend fun resolveApkDownloadUrlFromExpandedPage(
        tagName: String,
        config: UpdateMirrorConfig,
    ): String {
        val rawExpandedUrl = "https://github.com/$GITHUB_REPO/releases/expanded_assets/$tagName"
        val candidates = buildCandidates(config, rawExpandedUrl, api = false)

        for (candidate in candidates) {
            val found = runSuspendCatching {
                ktorClient.prepareGet(candidate.url) {
                    header(HttpHeaders.UserAgent, UPDATER_USER_AGENT)
                    timeout {
                        requestTimeoutMillis = 15_000
                        connectTimeoutMillis = 12_000
                        socketTimeoutMillis = 15_000
                    }
                }.execute { resp ->
                    if (!resp.status.isSuccess()) return@execute null
                    val html = resp.bodyAsText()
                    val links = EXPANDED_APK_HREF_REGEX.findAll(html)
                        .map { it.groupValues[1].trim() }
                        .map { href ->
                            when {
                                href.startsWith("http://", ignoreCase = true) ||
                                    href.startsWith("https://", ignoreCase = true) -> href
                                href.startsWith("/") -> "https://github.com$href"
                                else -> "https://github.com/$href"
                            }
                        }
                        .distinct()
                        .toList()
                    links.firstOrNull { AppConfig.matchVariant(it.substringAfterLast('/')) }
                        ?: links.firstOrNull { it.contains("release", ignoreCase = true) }
                        ?: links.firstOrNull()
                }
            }.getOrNull()
            if (!found.isNullOrBlank()) return found
        }

        // 兜底按 CI 发布命名规则构造生产 APK 下载地址
        val fallbackName = "EhViewer-AI-$tagName-release.apk"
        return "https://github.com/$GITHUB_REPO/releases/download/$tagName/$fallbackName"
    }
}

private suspend inline fun ghStatement(
    url: String,
    builder: HttpRequestBuilder.() -> Unit = {},
) = ktorClient.prepareGet(url) {
    headers.remove(HttpHeaders.Accept)
    header(HttpHeaders.Accept, GITHUB_API_ACCEPT)
    header(HttpHeaders.UserAgent, UPDATER_USER_AGENT)
    apply(builder)
}

data class Release(
    val version: String,
    val changelog: String,
    val downloadLink: String,
    val releaseTitle: String = "",
    val releaseUrl: String = "",
    val apkSize: Long = 0L,
    val apkDigest: String? = null,
    val publishedAt: String = "",
    val isCI: Boolean = false,
    val hasUpdate: Boolean,
)
