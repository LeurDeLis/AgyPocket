package com.example.agypocket_app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class QrScanActivity : AppCompatActivity() {
    private val executor = Executors.newSingleThreadExecutor()
    private val scanned = AtomicBoolean(false)
    private lateinit var previewView: PreviewView
    private var camera: Camera? = null
    private var torchOn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        root.addView(previewView, FrameLayout.LayoutParams(-1, -1))

        val closeBtn = TextView(this).apply {
            text = "关闭"
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(36, 20, 36, 20)
            setBackgroundColor(0x88000000.toInt())
            setOnClickListener { finish() }
        }
        root.addView(
            closeBtn,
            FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
                setMargins(36, 96, 0, 0)
            },
        )

        val torchBtn = TextView(this).apply {
            text = "手电筒"
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(36, 20, 36, 20)
            setBackgroundColor(0x88000000.toInt())
            setOnClickListener {
                val cam = camera ?: return@setOnClickListener
                if (cam.cameraInfo.hasFlashUnit()) {
                    torchOn = !torchOn
                    cam.cameraControl.enableTorch(torchOn)
                }
            }
        }
        root.addView(
            torchBtn,
            FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
                setMargins(0, 96, 36, 0)
            },
        )

        val hint = TextView(this).apply {
            text = "请对准电脑端 Antigravity「AgyPocket」侧边栏配对二维码"
            setTextColor(Color.WHITE)
            textSize = 13.5f
            gravity = Gravity.CENTER
            setPadding(36, 22, 36, 22)
            setBackgroundColor(0x99000000.toInt())
        }
        root.addView(
            hint,
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                setMargins(48, 0, 48, 120)
            },
        )

        setContentView(root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 1001)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            finish()
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().apply {
                    surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .apply {
                        setAnalyzer(executor, QrAnalyzer { text ->
                            if (scanned.compareAndSet(false, true)) {
                                runOnUiThread {
                                    setResult(RESULT_OK, Intent().putExtra(EXTRA_QR_RESULT, text))
                                    finish()
                                }
                            }
                        })
                    }
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }

    private class QrAnalyzer(private val onDecoded: (String) -> Unit) : ImageAnalysis.Analyzer {
        private val reader = MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true,
                ),
            )
        }

        override fun analyze(image: ImageProxy) {
            try {
                val plane = image.planes.firstOrNull() ?: return
                val w = image.width
                val h = image.height
                val rowStride = plane.rowStride
                val buffer = plane.buffer
                val yBytes = ByteArray(w * h)
                if (rowStride == w) {
                    buffer.get(yBytes, 0, yBytes.size)
                } else {
                    val rowBuf = ByteArray(rowStride)
                    for (row in 0 until h) {
                        val rem = buffer.remaining()
                        if (rem <= 0) break
                        val toRead = minOf(rowStride, rem)
                        buffer.get(rowBuf, 0, toRead)
                        System.arraycopy(rowBuf, 0, yBytes, row * w, minOf(w, toRead))
                    }
                }
                val source = PlanarYUVLuminanceSource(yBytes, w, h, 0, 0, w, h, false)
                val bitmap = BinaryBitmap(HybridBinarizer(source))
                val res = runCatching { reader.decodeWithState(bitmap) }.getOrNull()
                if (res != null && res.text.isNotBlank()) {
                    onDecoded(res.text)
                }
            } finally {
                reader.reset()
                image.close()
            }
        }
    }

    companion object {
        const val EXTRA_QR_RESULT = "qr_result"
    }
}
