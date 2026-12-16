package com.example.vision

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.R

object ScreenCaptureBridge {
    @Volatile
    var onBitmapCaptured: ((Result<Bitmap>) -> Unit)? = null
}

class ScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var hasDeliveredFrame = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val dataIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || dataIntent == null) {
            deliverResult(Result.failure(IllegalStateException("Screen capture permission was not granted.")))
            stopSelf()
            return START_NOT_STICKY
        }

        mainHandler.postDelayed({
            startOneShotCapture(resultCode, dataIntent)
        }, 450L)

        return START_NOT_STICKY
    }

    private fun startOneShotCapture(resultCode: Int, data: Intent) {
        try {
            val projectionManager =
                getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = projectionManager.getMediaProjection(resultCode, data)
            if (projection == null) {
                deliverResult(Result.failure(IllegalStateException("Unable to start MediaProjection.")))
                stopSelf()
                return
            }
            mediaProjection = projection

            projection.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        cleanupResources()
                    }
                },
                mainHandler
            )

            val metrics = DisplayMetrics()
            val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            val width = metrics.widthPixels.coerceAtLeast(720)
            val height = metrics.heightPixels.coerceAtLeast(1280)
            val density = metrics.densityDpi.coerceAtLeast(160)

            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader

            reader.setOnImageAvailableListener({ imgReader ->
                if (hasDeliveredFrame) return@setOnImageAvailableListener
                val image = try {
                    imgReader.acquireLatestImage()
                } catch (e: Exception) {
                    Log.e(TAG, "Error acquiring image", e)
                    null
                } ?: return@setOnImageAvailableListener

                try {
                    val planes = image.planes
                    val buffer = planes[0].buffer
                    val pixelStride = planes[0].pixelStride
                    val rowStride = planes[0].rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val fullBitmap = Bitmap.createBitmap(
                        width + rowPadding / pixelStride,
                        height,
                        Bitmap.Config.ARGB_8888
                    )
                    fullBitmap.copyPixelsFromBuffer(buffer)
                    val cropped = Bitmap.createBitmap(fullBitmap, 0, 0, width, height)
                    if (cropped !== fullBitmap) {
                        fullBitmap.recycle()
                    }
                    hasDeliveredFrame = true
                    deliverResult(Result.success(cropped))
                } catch (e: Exception) {
                    Log.e(TAG, "Failed converting captured frame", e)
                    hasDeliveredFrame = true
                    deliverResult(Result.failure(e))
                } finally {
                    image.close()
                    cleanupResources()
                    stopSelf()
                }
            }, mainHandler)

            virtualDisplay = projection.createVirtualDisplay(
                "AISignalProScreenCapture",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )

            mainHandler.postDelayed({
                if (!hasDeliveredFrame) {
                    hasDeliveredFrame = true
                    deliverResult(Result.failure(IllegalStateException("Timed out waiting for screen frame.")))
                    cleanupResources()
                    stopSelf()
                }
            }, 5_000L)
        } catch (e: Exception) {
            Log.e(TAG, "Screen capture initialization failed", e)
            deliverResult(Result.failure(e))
            cleanupResources()
            stopSelf()
        }
    }

    private fun deliverResult(result: Result<Bitmap>) {
        val callback = ScreenCaptureBridge.onBitmapCaptured
        ScreenCaptureBridge.onBitmapCaptured = null
        mainHandler.post { callback?.invoke(result) }
    }

    private fun cleanupResources() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {}
        virtualDisplay = null
        try {
            imageReader?.close()
        } catch (_: Exception) {}
        imageReader = null
        try {
            mediaProjection?.stop()
        } catch (_: Exception) {}
        mediaProjection = null
    }

    override fun onDestroy() {
        cleanupResources()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Chart Screen Capture",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active while capturing a single chart frame for AI Vision analysis"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("AI Signal Pro Vision")
            .setContentText("Capturing chart frame for AI analysis...")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "ScreenCaptureService"
        private const val CHANNEL_ID = "ai_signal_screen_capture"
        private const val NOTIFICATION_ID = 4102
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        fun startCapture(context: Context, resultCode: Int, data: Intent) {
            val serviceIntent = Intent(context, ScreenCaptureService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }
    }
}
