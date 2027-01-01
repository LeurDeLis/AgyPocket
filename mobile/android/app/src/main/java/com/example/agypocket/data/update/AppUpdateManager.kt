package com.example.agypocket.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.agypocket.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

enum class UpdateChannel(val wireValue: String, val label: String) {
    LAN("lan", "局域网本地更新"),
    GITHUB("github", "GitHub Releases"),
    STORE("store", "应用商店");

    companion object {
        fun fromWire(raw: String?): UpdateChannel = when (raw?.trim()?.lowercase()) {
            "github" -> GITHUB
            "store" -> STORE
            else -> LAN
        }
    }
}

data class AppBuildInfo(
    val platform: String = "android",
    val appId: String = BuildConfig.APPLICATION_ID,
    val versionName: String = BuildConfig.VERSION_NAME,
    val versionCode: Int = BuildConfig.VERSION_CODE,
    val buildId: String = BuildConfig.APP_BUILD_ID,
    val updateChannel: String = BuildConfig.UPDATE_CHANNEL,
    val githubRepo: String = BuildConfig.GITHUB_UPDATE_REPO,
    val storeUrl: String = BuildConfig.STORE_UPDATE_URL,
    val primaryAbi: String = Build.SUPPORTED_ABIS?.firstOrNull() ?: "arm64-v8a",
    val supportedAbis: List<String> = Build.SUPPORTED_ABIS?.toList().orEmpty().ifEmpty { listOf("arm64-v8a") },
    val isEmulator: Boolean = AppUpdateManager.isAndroidEmulator(),
)

data class AppUpdateRelease(
    val releaseId: String,
    val channel: UpdateChannel,
    val platform: String,
    val appId: String,
    val abi: String,
    val versionName: String,
    val versionCode: Int,
    val buildId: String,
    val sha256: String,
    val sizeBytes: Long,
    val filename: String,
    val releaseNotes: String,
    val publishedAt: String,
    val downloadUrl: String,
    val externalPageUrl: String = "",
) {
    val sizeLabel: String
        get() = when {
            sizeBytes <= 0L -> ""
            sizeBytes >= 1024L * 1024L -> String.format("%.1f MB", sizeBytes / (1024.0 * 1024.0))
            else -> "${sizeBytes / 1024L} KB"
        }

    companion object {
        fun fromJson(json: JSONObject?): AppUpdateRelease? {
            if (json == null) return null
            val id = json.optString("releaseId", "").trim()
            if (id.isEmpty()) return null
            return AppUpdateRelease(
                releaseId = id,
                channel = UpdateChannel.fromWire(json.optString("channel", "lan")),
                platform = json.optString("platform", "android"),
                appId = json.optString("appId", ""),
                abi = json.optString("abi", "universal"),
                versionName = json.optString("versionName", ""),
                versionCode = json.optInt("versionCode", 0),
                buildId = json.optString("buildId", ""),
                sha256 = json.optString("sha256", ""),
                sizeBytes = json.optLong("sizeBytes", 0L),
                filename = json.optString("filename", "AgyPocket-update.apk"),
                releaseNotes = json.optString("releaseNotes", ""),
                publishedAt = json.optString("publishedAt", ""),
                downloadUrl = json.optString("downloadUrl", ""),
                externalPageUrl = json.optString("externalPageUrl", ""),
            )
        }
    }
}

data class AppUpdateCheckResult(
    val ok: Boolean,
    val hasUpdate: Boolean,
    val channel: UpdateChannel,
    val reason: String = "",
    val release: AppUpdateRelease? = null,
    val error: String? = null,
)

data class AppUpdateUiState(
    val buildInfo: AppBuildInfo = AppBuildInfo(),
    val selectedChannel: UpdateChannel = UpdateChannel.fromWire(BuildConfig.UPDATE_CHANNEL),
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val statusMessage: String = "",
    val availableRelease: AppUpdateRelease? = null,
    val dismissedReleaseId: String = "",
    val needsInstallPermission: Boolean = false,
    val errorMessage: String? = null,
) {
    val isEmulator: Boolean
        get() = buildInfo.isEmulator

    val isStoreLocked: Boolean
        get() = UpdateChannel.fromWire(buildInfo.updateChannel) == UpdateChannel.STORE

    val effectiveChannel: UpdateChannel
        get() = if (isStoreLocked) UpdateChannel.STORE else selectedChannel

    val shouldShowBanner: Boolean
        get() = !isEmulator && availableRelease != null && availableRelease.releaseId != dismissedReleaseId
}

/**
 * Multi-channel OTA updater for Native Android (LAN Bridge / GitHub Releases / Store).
 */
class AppUpdateManager(
    private val okHttpClient: OkHttpClient,
) {
    suspend fun checkForUpdate(
        channel: UpdateChannel,
        buildInfo: AppBuildInfo,
        lanBaseUrl: String,
        lanToken: String,
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        when (channel) {
            UpdateChannel.LAN -> checkLan(buildInfo, lanBaseUrl, lanToken)
            UpdateChannel.GITHUB -> checkGitHub(buildInfo)
            UpdateChannel.STORE -> checkStore(buildInfo)
        }
    }

    private fun checkLan(
        buildInfo: AppBuildInfo,
        baseUrl: String,
        token: String,
    ): AppUpdateCheckResult {
        if (baseUrl.isBlank() || token.isBlank()) {
            return AppUpdateCheckResult(
                ok = false,
                hasUpdate = false,
                channel = UpdateChannel.LAN,
                error = "未连接电脑端局域网服务",
            )
        }
        val enc = { s: String -> URLEncoder.encode(s, StandardCharsets.UTF_8.name()) }
        val url = "${baseUrl.trimEnd('/')}/api/app/update/check" +
            "?platform=${enc(buildInfo.platform)}" +
            "&appId=${enc(buildInfo.appId)}" +
            "&abi=${enc(buildInfo.primaryAbi)}" +
            "&supportedAbis=${enc(buildInfo.supportedAbis.joinToString(","))}" +
            "&versionCode=${buildInfo.versionCode}" +
            "&versionName=${enc(buildInfo.versionName)}" +
            "&buildId=${enc(buildInfo.buildId)}"

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()

        return try {
            okHttpClient.newCall(request).execute().use { resp ->
                if (resp.code == 404) {
                    return AppUpdateCheckResult(
                        ok = false,
                        hasUpdate = false,
                        channel = UpdateChannel.LAN,
                        error = "电脑端 AgyPocket 插件尚未重载支持局域网更新接口",
                    )
                }
                if (!resp.isSuccessful) {
                    return AppUpdateCheckResult(
                        ok = false,
                        hasUpdate = false,
                        channel = UpdateChannel.LAN,
                        error = "检查局域网更新失败 (${resp.code})",
                    )
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val rel = AppUpdateRelease.fromJson(json.optJSONObject("release"))
                AppUpdateCheckResult(
                    ok = true,
                    hasUpdate = json.optBoolean("hasUpdate", false) && rel != null,
                    channel = UpdateChannel.LAN,
                    reason = json.optString("reason", ""),
                    release = rel,
                )
            }
        } catch (t: Throwable) {
            AppUpdateCheckResult(
                ok = false,
                hasUpdate = false,
                channel = UpdateChannel.LAN,
                error = "无法连接局域网更新服务：${t.localizedMessage ?: "网络异常"}",
            )
        }
    }

    private fun checkGitHub(buildInfo: AppBuildInfo): AppUpdateCheckResult {
        val repo = buildInfo.githubRepo.trim()
        if (repo.isEmpty() || !repo.contains("/")) {
            return AppUpdateCheckResult(
                ok = false,
                hasUpdate = false,
                channel = UpdateChannel.GITHUB,
                error = "尚未配置 GitHub 发布仓库",
            )
        }
        val request = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases/latest")
            .get()
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "AgyPocket-Android/${buildInfo.versionName}")
            .build()

        return try {
            okHttpClient.newCall(request).execute().use { resp ->
                if (resp.code == 404) {
                    return AppUpdateCheckResult(
                        ok = true,
                        hasUpdate = false,
                        channel = UpdateChannel.GITHUB,
                        reason = "no_github_release",
                    )
                }
                if (!resp.isSuccessful) {
                    return AppUpdateCheckResult(
                        ok = false,
                        hasUpdate = false,
                        channel = UpdateChannel.GITHUB,
                        error = "GitHub 检查更新失败 (${resp.code})",
                    )
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val tag = json.optString("tag_name", "").removePrefix("v").removePrefix("V")
                val notes = json.optString("body", "").trim()
                val htmlUrl = json.optString("html_url", "")
                val assets = json.optJSONArray("assets")

                var bestApk: JSONObject? = null
                val wantAbi = buildInfo.primaryAbi.lowercase()
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name", "").lowercase()
                        if (!name.endsWith(".apk")) continue
                        if (name.contains(wantAbi) || (wantAbi == "arm64-v8a" && name.contains("arm64"))) {
                            bestApk = a
                            break
                        }
                        if (bestApk == null) bestApk = a
                    }
                }

                if (tag.isBlank() || compareVersionNames(tag, buildInfo.versionName) <= 0) {
                    return AppUpdateCheckResult(
                        ok = true,
                        hasUpdate = false,
                        channel = UpdateChannel.GITHUB,
                        reason = "up_to_date",
                    )
                }

                val sha = Regex("\\b([a-fA-F0-9]{64})\\b").find(notes)?.groupValues?.getOrNull(1)?.lowercase().orEmpty()
                val rel = AppUpdateRelease(
                    releaseId = "gh_$tag",
                    channel = UpdateChannel.GITHUB,
                    platform = buildInfo.platform,
                    appId = buildInfo.appId,
                    abi = wantAbi,
                    versionName = tag,
                    versionCode = buildInfo.versionCode + 1,
                    buildId = tag,
                    sha256 = sha,
                    sizeBytes = bestApk?.optLong("size", 0L) ?: 0L,
                    filename = bestApk?.optString("name", "AgyPocket-$tag.apk") ?: "AgyPocket-$tag.apk",
                    releaseNotes = notes,
                    publishedAt = json.optString("published_at", ""),
                    downloadUrl = bestApk?.optString("browser_download_url", "").orEmpty(),
                    externalPageUrl = htmlUrl,
                )
                AppUpdateCheckResult(
                    ok = true,
                    hasUpdate = true,
                    channel = UpdateChannel.GITHUB,
                    reason = "newer_github_release",
                    release = rel,
                )
            }
        } catch (t: Throwable) {
            AppUpdateCheckResult(
                ok = false,
                hasUpdate = false,
                channel = UpdateChannel.GITHUB,
                error = "无法连接 GitHub Releases：${t.localizedMessage ?: "网络异常"}",
            )
        }
    }

    private fun checkStore(buildInfo: AppBuildInfo): AppUpdateCheckResult {
        val url = buildInfo.storeUrl.ifBlank {
            "https://github.com/${buildInfo.githubRepo}/releases/latest"
        }
        return AppUpdateCheckResult(
            ok = true,
            hasUpdate = false,
            channel = UpdateChannel.STORE,
            reason = "store_managed",
            release = AppUpdateRelease(
                releaseId = "store_link",
                channel = UpdateChannel.STORE,
                platform = buildInfo.platform,
                appId = buildInfo.appId,
                abi = buildInfo.primaryAbi,
                versionName = buildInfo.versionName,
                versionCode = buildInfo.versionCode,
                buildId = buildInfo.buildId,
                sha256 = "",
                sizeBytes = 0L,
                filename = "",
                releaseNotes = "当前为应用商店分发版，请前往应用商店更新。",
                publishedAt = "",
                downloadUrl = "",
                externalPageUrl = url,
            ),
        )
    }

    /**
     * Streams APK into `<cacheDir>/apk_updates/`, verifies SHA-256 on-the-fly, and returns final File.
     */
    suspend fun downloadAndVerifyApk(
        context: Context,
        release: AppUpdateRelease,
        lanBaseUrl: String,
        lanToken: String,
        onProgress: (received: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val rawUrl = release.downloadUrl.trim()
        require(rawUrl.isNotEmpty()) { "安装包下载地址为空" }
        val fullUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "${lanBaseUrl.trimEnd('/')}/${rawUrl.trimStart('/')}"
        }

        val updatesDir = File(context.cacheDir, "apk_updates").apply { mkdirs() }
        val safeId = release.releaseId.replace(Regex("[^\\w.-]"), "_")
        val partFile = File(updatesDir, "$safeId.apk.part")
        val finalFile = File(updatesDir, "$safeId.apk")
        if (partFile.exists()) partFile.delete()
        if (finalFile.exists()) finalFile.delete()

        val reqBuilder = Request.Builder().url(fullUrl).get()
        if (release.channel == UpdateChannel.LAN && lanToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $lanToken")
        }

        okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("下载安装包失败 (HTTP ${resp.code})")
            }
            val body = resp.body ?: throw IllegalStateException("下载响应体为空")
            val total = body.contentLength().takeIf { it > 0L } ?: release.sizeBytes
            val digest = MessageDigest.getInstance("SHA-256")
            var received = 0L
            val buf = ByteArray(64 * 1024)

            body.byteStream().use { input ->
                FileOutputStream(partFile).use { output ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        digest.update(buf, 0, read)
                        received += read
                        onProgress(received, total)
                    }
                    output.flush()
                }
            }

            if (release.sha256.isNotBlank()) {
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha.equals(release.sha256.trim(), ignoreCase = true)) {
                    partFile.delete()
                    throw IllegalStateException("安装包 SHA-256 校验失败，已自动丢弃")
                }
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            finalFile
        }
    }

    companion object {
        fun isAndroidEmulator(): Boolean {
            val fingerprint = Build.FINGERPRINT.orEmpty().lowercase()
            val model = Build.MODEL.orEmpty().lowercase()
            val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
            val brand = Build.BRAND.orEmpty().lowercase()
            val device = Build.DEVICE.orEmpty().lowercase()
            val product = Build.PRODUCT.orEmpty().lowercase()
            val hardware = Build.HARDWARE.orEmpty().lowercase()
            return fingerprint.startsWith("generic") ||
                fingerprint.startsWith("unknown") ||
                fingerprint.contains("emulator") ||
                model.contains("google_sdk") ||
                model.contains("emulator") ||
                model.contains("android sdk built for") ||
                model.contains("sdk_gphone") ||
                manufacturer.contains("genymotion") ||
                (brand.startsWith("generic") && device.startsWith("generic")) ||
                product.contains("sdk_gphone") ||
                product.contains("emulator") ||
                product.contains("simulator") ||
                product.contains("vbox86p") ||
                hardware.contains("goldfish") ||
                hardware.contains("ranchu")
        }

        fun isReleaseApplicable(release: AppUpdateRelease, local: AppBuildInfo): Boolean {
            if (local.isEmulator) return false
            if (release.platform.isNotBlank() && release.platform != local.platform) return false
            if (release.appId.isNotBlank() && release.appId != local.appId) return false
            val abi = release.abi.lowercase()
            if (abi.isNotBlank() && abi != "universal") {
                val supported = local.supportedAbis.map { it.lowercase() }.toSet()
                if (!supported.contains(abi) && local.primaryAbi.lowercase() != abi) return false
            }
            if (release.versionCode > local.versionCode) return true
            if (release.versionCode == local.versionCode) {
                if (release.buildId.isNotBlank() && release.buildId != local.buildId) return true
                if (release.versionName.isNotBlank() && release.versionName != local.versionName) return true
            }
            return false
        }

        fun compareVersionNames(a: String, b: String): Int {
            fun parse(raw: String): List<Int> {
                val core = raw.removePrefix("v").removePrefix("V").substringBefore('-')
                return core.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            }
            val pa = parse(a)
            val pb = parse(b)
            val len = maxOf(pa.size, pb.size)
            for (i in 0 until len) {
                val va = pa.getOrElse(i) { 0 }
                val vb = pb.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            val aPre = a.contains('-')
            val bPre = b.contains('-')
            if (aPre != bPre) return if (aPre) -1 else 1
            return 0
        }

        fun cleanupCachedApks(context: Context) {
            runCatching { File(context.cacheDir, "apk_updates").deleteRecursively() }
        }

        /**
         * Launches Android system package installer via FileProvider.
         * Returns "need_permission" if unknown-sources install permission is not granted yet.
         */
        fun launchApkInstaller(context: Context, apkFile: File): String {
            val updatesDir = File(context.cacheDir, "apk_updates").canonicalFile
            val target = apkFile.canonicalFile
            require(target.exists() && target.path.startsWith(updatesDir.path)) { "安装包文件无效" }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                return "need_permission"
            }

            val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return "launched"
        }

        fun openExternalUrl(context: Context, url: String) {
            if (url.isBlank()) return
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}
