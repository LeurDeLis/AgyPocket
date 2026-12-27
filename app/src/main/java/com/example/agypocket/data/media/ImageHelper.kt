package com.example.agypocket.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import coil.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class PreparedImage(
    val bytes: ByteArray,
    val mimeType: String,
    val filename: String,
)

object ImageHelper {
    private const val MAX_EDGE_PX = 1600
    private const val LOSSLESS_PNG_LIMIT_BYTES = 1_200_000L

    fun createCameraOutputUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val photoFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile,
        )
    }

    fun createAuthorizedImageLoader(
        context: Context,
        baseClient: OkHttpClient,
        tokenProvider: () -> String,
    ): ImageLoader {
        val authedClient = baseClient.newBuilder()
            .addInterceptor { chain ->
                val token = tokenProvider()
                val req = if (token.isNotBlank()) {
                    chain.request().newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                } else {
                    chain.request()
                }
                chain.proceed(req)
            }
            .build()

        return ImageLoader.Builder(context.applicationContext)
            .okHttpClient(authedClient)
            .crossfade(true)
            .build()
    }

    suspend fun prepareImageForUpload(
        context: Context,
        uri: Uri,
    ): Result<PreparedImage> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri)?.lowercase().orEmpty()
            val displayName = queryDisplayName(context, uri)
                ?: "img_${System.currentTimeMillis()}.${if (rawMime == "image/png") "png" else "jpg"}"

            // Keep crisp lossless PNG screenshots as-is if already compact
            if (rawMime == "image/png") {
                val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (rawBytes != null && rawBytes.isNotEmpty() && rawBytes.size <= LOSSLESS_PNG_LIMIT_BYTES) {
                    return@runCatching PreparedImage(
                        bytes = rawBytes,
                        mimeType = "image/png",
                        filename = displayName,
                    )
                }
            }

            // 1. Decode bounds
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val origW = bounds.outWidth
            val origH = bounds.outHeight
            if (origW <= 0 || origH <= 0) {
                throw IllegalArgumentException("无法读取所选图片内容")
            }

            var sampleSize = 1
            while (origW / (sampleSize * 2) >= MAX_EDGE_PX || origH / (sampleSize * 2) >= MAX_EDGE_PX) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: throw IllegalArgumentException("解码图片失败")

            // 2. Apply EXIF orientation so portrait photos are upright
            val orientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val oriented = applyExifOrientation(decoded, orientation)
            if (oriented !== decoded) decoded.recycle()

            // 3. Scale smoothly to MAX_EDGE_PX while keeping text crisp
            val finalBitmap = scaleIfNeeded(oriented, MAX_EDGE_PX)
            if (finalBitmap !== oriented) oriented.recycle()

            val out = ByteArrayOutputStream()
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            finalBitmap.recycle()

            val baseName = displayName.substringBeforeLast('.', displayName)
            PreparedImage(
                bytes = out.toByteArray(),
                mimeType = "image/jpeg",
                filename = "$baseName.jpg",
            )
        }
    }

    suspend fun saveImageToGallery(
        context: Context,
        bytes: ByteArray,
        filename: String,
        mimeType: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeMime = mimeType.ifBlank { "image/jpeg" }
            val ext = when (safeMime) {
                "image/png" -> ".png"
                "image/webp" -> ".webp"
                "image/gif" -> ".gif"
                else -> ".jpg"
            }
            val cleanBase = filename
                .substringBeforeLast('.', filename)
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
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("无法写入系统相册")
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("打开相册输出流失败")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "已保存到相册 Pictures/AgyPocket"
            } else {
                @Suppress("DEPRECATION")
                val picDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "AgyPocket",
                ).apply { mkdirs() }
                val target = File(picDir, finalName)
                FileOutputStream(target).use { it.write(bytes) }
                "已保存到 ${target.name}"
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / maxSide.toFloat()
        val dstW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val dstH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, dstW, dstH, true)
    }
}
