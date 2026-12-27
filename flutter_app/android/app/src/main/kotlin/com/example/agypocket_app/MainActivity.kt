package com.example.agypocket_app

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

class MainActivity : FlutterActivity() {
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var voiceEngine: VoiceCallAudioEngine? = null
    private var voiceEventSink: EventChannel.EventSink? = null

    private var pendingQrResult: MethodChannel.Result? = null
    private var pendingPickResult: MethodChannel.Result? = null
    private var pendingPickMax: Int = 6
    private var pendingCameraResult: MethodChannel.Result? = null
    private var pendingCameraUri: Uri? = null
    private var pendingVoiceStartResult: MethodChannel.Result? = null
    private var pendingVoiceSampleRate: Int = 16_000
    private var pendingVoiceSpeaker: Boolean = true

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        voiceEngine = VoiceCallAudioEngine(applicationContext) { pcmBytes ->
            voiceEventSink?.success(pcmBytes)
        }

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, EVENT_VOICE_AUDIO)
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    voiceEventSink = events
                }

                override fun onCancel(arguments: Any?) {
                    voiceEventSink = null
                }
            })

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL_NATIVE)
            .setMethodCallHandler { call, result -> handleMethod(call, result) }
    }

    private fun handleMethod(call: MethodCall, result: MethodChannel.Result) {
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        when (call.method) {
            "getDeviceInfo" -> {
                val smallestWidthDp = resources.configuration.smallestScreenWidthDp
                result.success(
                    mapOf(
                        "platform" to "android",
                        "deviceType" to "android",
                        "clientName" to "Android (${Build.MODEL.orEmpty().ifBlank { "Phone" }})".take(48),
                        "isTablet" to (smallestWidthDp >= 600),
                    ),
                )
            }

            "storageGet" -> {
                val key = call.argument<String>("key").orEmpty()
                result.success(prefs.getString(key, null))
            }

            "storageSet" -> {
                val key = call.argument<String>("key").orEmpty()
                val value = call.argument<String>("value").orEmpty()
                prefs.edit().putString(key, value).apply()
                result.success(null)
            }

            "storageRemove" -> {
                val key = call.argument<String>("key").orEmpty()
                prefs.edit().remove(key).apply()
                result.success(null)
            }

            "scanQrCode" -> {
                pendingQrResult = result
                startActivityForResult(Intent(this, QrScanActivity::class.java), REQ_QR_SCAN)
            }

            "pickImages" -> {
                pendingPickResult = result
                pendingPickMax = (call.argument<Int>("maxCount") ?: 6).coerceIn(1, 6)
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, pendingPickMax > 1)
                }
                startActivityForResult(intent, REQ_PICK_IMAGES)
            }

            "takePhoto" -> {
                pendingCameraResult = result
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    launchSystemCamera()
                } else {
                    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), REQ_PERM_CAMERA)
                }
            }

            "saveImageToGallery" -> {
                val bytes = call.argument<ByteArray>("bytes")
                val filename = call.argument<String>("filename") ?: "AgyPocket.jpg"
                val mimeType = call.argument<String>("mimeType") ?: "image/jpeg"
                if (bytes == null || bytes.isEmpty()) {
                    result.error("EMPTY", "图片内容为空", null)
                    return
                }
                ioExecutor.execute {
                    val saved = saveToGallery(bytes, filename, mimeType)
                    runOnUiThread {
                        saved.onSuccess { result.success(it) }
                            .onFailure { result.error("SAVE_ERR", it.localizedMessage ?: "保存失败", null) }
                    }
                }
            }

            "showTaskNotification" -> {
                val convId = call.argument<String>("conversationId").orEmpty()
                val title = call.argument<String>("title").orEmpty()
                val projectName = call.argument<String>("projectName").orEmpty()
                val preview = call.argument<String>("preview").orEmpty()
                showTaskNotification(convId, title, projectName, preview)
                result.success(null)
            }

            "requestNotificationPermission" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_PERM_NOTIFY)
                }
                result.success(null)
            }

            "setKeepScreenOn" -> {
                val enabled = call.argument<Boolean>("enabled") ?: false
                runOnUiThread {
                    if (enabled) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
                result.success(null)
            }

            "getCacheSizeBytes" -> {
                ioExecutor.execute {
                    val bytes = folderSize(File(cacheDir, "camera_photos"))
                    runOnUiThread { result.success(bytes) }
                }
            }

            "clearCache" -> {
                ioExecutor.execute {
                    runCatching { File(cacheDir, "camera_photos").deleteRecursively() }
                    runOnUiThread { result.success(null) }
                }
            }

            "voiceStartCall" -> {
                val sampleRate = call.argument<Int>("sampleRate") ?: 16_000
                val speakerOn = call.argument<Boolean>("speakerOn") ?: true
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    runCatching { voiceEngine?.start(sampleRate, speakerOn) }
                        .onSuccess { result.success(it) }
                        .onFailure { result.error("VOICE_ERR", it.localizedMessage ?: "音频启动失败", null) }
                } else {
                    pendingVoiceStartResult = result
                    pendingVoiceSampleRate = sampleRate
                    pendingVoiceSpeaker = speakerOn
                    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), REQ_PERM_MIC)
                }
            }

            "voiceStopCall" -> {
                voiceEngine?.stop()
                result.success(null)
            }

            "voiceSetMuted" -> {
                voiceEngine?.setMuted(call.argument<Boolean>("muted") ?: false)
                result.success(null)
            }

            "voiceSetSpeaker" -> {
                voiceEngine?.setSpeaker(call.argument<Boolean>("speakerOn") ?: true)
                result.success(null)
            }

            "voicePlayPcm" -> {
                val bytes = call.argument<ByteArray>("bytes")
                if (bytes != null) voiceEngine?.playPcmChunk(bytes)
                result.success(null)
            }

            "voiceFlushPlayback" -> {
                voiceEngine?.flushPlayback()
                result.success(null)
            }

            else -> result.notImplemented()
        }
    }

    private fun launchSystemCamera() {
        val dir = File(cacheDir, "camera_photos").apply { mkdirs() }
        val photoFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", photoFile)
        pendingCameraUri = uri
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        startActivityForResult(intent, REQ_TAKE_PHOTO)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        when (requestCode) {
            REQ_PERM_CAMERA -> {
                if (granted) {
                    launchSystemCamera()
                } else {
                    pendingCameraResult?.success(null)
                    pendingCameraResult = null
                }
            }
            REQ_PERM_MIC -> {
                val res = pendingVoiceStartResult
                pendingVoiceStartResult = null
                if (res != null) {
                    if (granted) {
                        runCatching { voiceEngine?.start(pendingVoiceSampleRate, pendingVoiceSpeaker) }
                            .onSuccess { res.success(it) }
                            .onFailure { res.error("VOICE_ERR", it.localizedMessage ?: "音频启动失败", null) }
                    } else {
                        res.success(mapOf("active" to false))
                    }
                }
            }
        }
    }

    @Deprecated("Uses FlutterActivity onActivityResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_QR_SCAN -> {
                val res = pendingQrResult
                pendingQrResult = null
                val qr = if (resultCode == Activity.RESULT_OK) data?.getStringExtra(QrScanActivity.EXTRA_QR_RESULT) else null
                res?.success(qr)
            }

            REQ_PICK_IMAGES -> {
                val res = pendingPickResult
                pendingPickResult = null
                if (res == null) return
                if (resultCode != Activity.RESULT_OK || data == null) {
                    res.success(emptyList<Map<String, Any>>())
                    return
                }
                val uris = mutableListOf<Uri>()
                data.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) {
                        clip.getItemAt(i).uri?.let { uris.add(it) }
                    }
                } ?: data.data?.let { uris.add(it) }

                val limited = uris.take(pendingPickMax)
                ioExecutor.execute {
                    val prepared = limited.mapNotNull { uri -> prepareImage(uri) }
                    runOnUiThread { res.success(prepared) }
                }
            }

            REQ_TAKE_PHOTO -> {
                val res = pendingCameraResult
                val uri = pendingCameraUri
                pendingCameraResult = null
                pendingCameraUri = null
                if (res == null) return
                if (resultCode != Activity.RESULT_OK || uri == null) {
                    res.success(null)
                    return
                }
                ioExecutor.execute {
                    val prepared = prepareImage(uri)
                    runOnUiThread { res.success(prepared) }
                }
            }
        }
    }

    private fun prepareImage(uri: Uri): Map<String, Any>? {
        return runCatching {
            val resolver = contentResolver
            val rawMime = resolver.getType(uri)?.lowercase().orEmpty()
            val displayName = queryDisplayName(uri)
                ?: "img_${System.currentTimeMillis()}.${if (rawMime == "image/png") "png" else "jpg"}"

            if (rawMime == "image/png") {
                val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (rawBytes != null && rawBytes.isNotEmpty() && rawBytes.size <= 1_200_000L) {
                    return@runCatching mapOf("bytes" to rawBytes, "mimeType" to "image/png", "filename" to displayName)
                }
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sampleSize = 1
            while (bounds.outWidth / (sampleSize * 2) >= 1600 || bounds.outHeight / (sampleSize * 2) >= 1600) {
                sampleSize *= 2
            }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })
            } ?: return@runCatching null

            val orientation = resolver.openInputStream(uri)?.use { s ->
                runCatching { ExifInterface(s).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                    .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val oriented = applyExif(decoded, orientation)
            if (oriented !== decoded) decoded.recycle()

            val maxSide = maxOf(oriented.width, oriented.height)
            val scaled = if (maxSide > 1600) {
                val r = 1600f / maxSide.toFloat()
                Bitmap.createScaledBitmap(oriented, (oriented.width * r).toInt().coerceAtLeast(1), (oriented.height * r).toInt().coerceAtLeast(1), true)
            } else {
                oriented
            }
            if (scaled !== oriented) oriented.recycle()

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            scaled.recycle()

            val baseName = displayName.substringBeforeLast('.', displayName)
            mapOf("bytes" to out.toByteArray(), "mimeType" to "image/jpeg", "filename" to "$baseName.jpg")
        }.getOrNull()
    }

    private fun applyExif(bitmap: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun saveToGallery(bytes: ByteArray, filename: String, mimeType: String): Result<String> = runCatching {
        val safeMime = mimeType.ifBlank { "image/jpeg" }
        val ext = when (safeMime) {
            "image/png" -> ".png"
            "image/webp" -> ".webp"
            "image/gif" -> ".gif"
            else -> ".jpg"
        }
        val cleanBase = filename.substringBeforeLast('.', filename)
            .replace(Regex("[^\\w\\-()\\u4e00-\\u9fa5]"), "_")
            .ifBlank { "AgyPocket_${System.currentTimeMillis()}" }
        val finalName = "${cleanBase}_${System.currentTimeMillis() % 10000}$ext"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, finalName)
                put(MediaStore.Images.Media.MIME_TYPE, safeMime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AgyPocket")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法写入系统相册")
            contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            "已保存到相册 Pictures/AgyPocket"
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "AgyPocket").apply { mkdirs() }
            val target = File(dir, finalName)
            FileOutputStream(target).use { it.write(bytes) }
            "已保存到 ${target.name}"
        }
    }

    private fun showTaskNotification(convId: String, title: String, projectName: String, preview: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm?.getNotificationChannel(NOTIFY_CHANNEL) == null) {
                nm?.createNotificationChannel(
                    NotificationChannel(NOTIFY_CHANNEL, "任务完成提醒", NotificationManager.IMPORTANCE_HIGH),
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val reqCode = (convId.hashCode() and 0x7fffffff).coerceAtLeast(1)
        val pi = PendingIntent.getActivity(this, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val heading = if (projectName.isNotBlank()) "任务已完成 · $projectName" else "任务已完成"
        val body = if (title.isNotBlank()) "$title：${preview.ifBlank { "点击查看最新回复" }}" else preview.ifBlank { "点击查看最新回复" }
        val notif = NotificationCompat.Builder(this, NOTIFY_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(heading)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { NotificationManagerCompat.from(this).notify(reqCode, notif) }
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }

    override fun onDestroy() {
        voiceEngine?.stop()
        ioExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_NATIVE = "com.example.agypocket/native"
        private const val EVENT_VOICE_AUDIO = "com.example.agypocket/voice_audio"
        private const val PREFS_NAME = "agypocket_flutter_prefs_v1"
        private const val NOTIFY_CHANNEL = "agypocket_task_done"
        private const val REQ_QR_SCAN = 2001
        private const val REQ_PICK_IMAGES = 2002
        private const val REQ_TAKE_PHOTO = 2003
        private const val REQ_PERM_CAMERA = 3001
        private const val REQ_PERM_MIC = 3002
        private const val REQ_PERM_NOTIFY = 3003
    }
}
