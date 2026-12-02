package com.analogy.trueskatereplays.sdk.android

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.nio.ByteBuffer

class AndroidClipRecorder(private val context: Context) {
    enum class State { IDLE, RECORDING, TRIMMING, ERROR }

    data class TrimRange(val startMs: Long, val endMs: Long)

    companion object {
        const val VIDEO_WIDTH = 1280
        const val VIDEO_HEIGHT = 720
        const val DEFAULT_FPS = 30
        const val MAX_DURATION_MS = 60_000L
    }

    private val projectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    private val _state = MutableStateFlow(State.IDLE)
    val state: StateFlow<State> = _state.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var outputFile: File? = null

    val captureIntent: Intent
        get() = projectionManager.createScreenCaptureIntent()

    fun start(projectionData: Intent, output: File, fps: Int = DEFAULT_FPS): Result<Unit> = try {
        require(fps == 30 || fps == 60) { "True Skate Replays supports 30 or 60 FPS only." }
        require(output.absolutePath.endsWith(".mp4", ignoreCase = true)) { "True Skate Replays recordings must be .mp4 files." }
        output.parentFile?.mkdirs()

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        recorder.setVideoSize(VIDEO_WIDTH, VIDEO_HEIGHT)
        recorder.setVideoFrameRate(fps)
        recorder.setVideoEncodingBitRate(6_000_000)
        recorder.setMaxDuration(MAX_DURATION_MS.toInt())
        recorder.setOutputFile(output.absolutePath)
        recorder.setOnInfoListener { _, what, _ ->
            if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) stop()
        }
        recorder.prepare()

        val activeProjection = projectionManager.getMediaProjection(Activity.RESULT_OK, projectionData)
            ?: throw IllegalStateException("Media projection was not available.")
        val density = context.resources.displayMetrics.densityDpi
        val display = activeProjection.createVirtualDisplay(
            "True Skate ReplaysCapture",
            VIDEO_WIDTH,
            VIDEO_HEIGHT,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            recorder.surface,
            null,
            null,
        )
        recorder.start()

        mediaRecorder = recorder
        projection = activeProjection
        virtualDisplay = display
        outputFile = output
        _state.value = State.RECORDING
        Result.success(Unit)
    } catch (error: Exception) {
        release()
        _state.value = State.ERROR
        Result.failure(error)
    }

    fun stop(): Result<File> {
        val recorder = mediaRecorder
        val output = outputFile
        return try {
            if (recorder != null) {
                try {
                    recorder.stop()
                } catch (error: RuntimeException) {
                    return Result.failure(error)
                }
            }
            release()
            _state.value = State.IDLE
            if (output != null) Result.success(output) else Result.failure(IllegalStateException("No active recording."))
        } catch (error: Exception) {
            release()
            _state.value = State.ERROR
            Result.failure(error)
        }
    }

    fun trim(input: File, output: File, range: TrimRange): Result<File> = try {
        require(range.endMs > range.startMs) { "Trim end must be after trim start." }
        _state.value = State.TRIMMING
        output.parentFile?.mkdirs()

        val extractor = MediaExtractor()
        val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            extractor.setDataSource(input.absolutePath)
            val trackIndices = mutableMapOf<Int, Int>()
            for (trackIndex in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(trackIndex)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    trackIndices[trackIndex] = muxer.addTrack(format)
                    extractor.selectTrack(trackIndex)
                }
            }
            muxer.start()
            val buffer = ByteBuffer.allocateDirect(1024 * 1024)
            val info = MediaCodec.BufferInfo()
            val startUs = range.startMs * 1_000L
            val endUs = range.endMs * 1_000L

            while (true) {
                val trackIndex = extractor.sampleTrackIndex
                if (trackIndex < 0) break
                val destination = trackIndices[trackIndex]
                if (destination == null) {
                    extractor.advance()
                    continue
                }
                val timeUs = extractor.sampleTime
                if (timeUs < startUs) {
                    extractor.advance()
                    continue
                }
                if (timeUs > endUs) break
                val size = extractor.readSampleData(buffer, 0)
                if (size > 0) {
                    info.set(0, size, timeUs, extractor.sampleFlags)
                    muxer.writeSampleData(destination, buffer, info)
                }
                extractor.advance()
            }
            muxer.stop()
        } finally {
            muxer.release()
            extractor.release()
        }
        _state.value = State.IDLE
        Result.success(output)
    } catch (error: Exception) {
        _state.value = State.ERROR
        Result.failure(error)
    }

    fun release() {
        try {
            mediaRecorder?.release()
        } catch (error: RuntimeException) {
            Unit
        }
        virtualDisplay?.release()
        try {
            projection?.stop()
        } catch (error: RuntimeException) {
            Unit
        }
        mediaRecorder = null
        virtualDisplay = null
        projection = null
        outputFile = null
    }
}
