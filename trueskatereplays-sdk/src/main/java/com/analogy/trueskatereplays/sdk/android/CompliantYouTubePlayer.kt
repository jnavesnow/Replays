package com.analogy.trueskatereplays.sdk.android

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.http.SslError
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeVideoId

data class YouTubePlayerSnapshot(
    val currentSeconds: Double = 0.0,
    val durationSeconds: Double = 0.0,
    val isPlaying: Boolean = false,
    val playbackRate: Float = 1f,
)

class CompliantYouTubePlayer(context: Context) {
    private val playerOrigin = "https://${context.applicationContext.packageName.lowercase()}"
    private val playerBaseUrl = "$playerOrigin/"

    @SuppressLint("JavascriptInterface")
    private val bridge = object {
        @JavascriptInterface
        fun onState(current: Double, duration: Double, playing: Boolean, rate: Double) {
            onSnapshot?.invoke(YouTubePlayerSnapshot(current, duration, playing, rate.toFloat()))
        }

        @JavascriptInterface
        fun onPlayerError(code: String) {
            onError?.invoke("YouTube player error $code")
        }
    }

    val view: WebView = WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        webViewClient = object : WebViewClient() {
            @Suppress("DEPRECATION")
            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?,
            ) {
                onError?.invoke(description?.takeIf { it.isNotBlank() } ?: "WebView error $errorCode")
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (request.isForMainFrame) {
                    onError?.invoke("WebView error ${error.errorCode}: ${error.description}")
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse,
            ) {
                if (request.isForMainFrame) {
                    onError?.invoke("WebView HTTP ${errorResponse.statusCode}")
                }
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError,
            ) {
                handler.cancel()
                onError?.invoke("WebView SSL error ${error.primaryError}")
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                Log.d(TAG, "WebView ${message.message()} @ ${message.sourceId()}:${message.lineNumber()}")
                return true
            }

            override fun onShowCustomView(view: View?, callback: WebChromeClient.CustomViewCallback?) {
                onFullscreenChange?.invoke(true)
            }

            override fun onHideCustomView() {
                onFullscreenChange?.invoke(false)
            }
        }
        addJavascriptInterface(bridge, "TrueSkateReplaysBridge")
    }

    var onSnapshot: ((YouTubePlayerSnapshot) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onFullscreenChange: ((Boolean) -> Unit)? = null
    private var loadedVideoId: String? = null
    private var pendingRate = 1f
    private var pendingLoop = false
    private var pendingMuted = false
    private var released = false

    fun load(videoId: String) {
        if (released) return
        val canonical = YouTubeVideoId.extract(videoId)
        if (canonical == null) {
            onError?.invoke("Invalid YouTube video ID")
            return
        }
        if (loadedVideoId == canonical) return
        loadedVideoId = canonical
        view.loadDataWithBaseURL(
            playerBaseUrl,
            playerHtml(canonical, playerOrigin, playerBaseUrl),
            "text/html",
            "UTF-8",
            null,
        )
    }

    fun play() = evaluate("if (window.trueSkateReplaysPlay) { window.trueSkateReplaysPlay(); }")

    fun pause() = evaluate("if (window.trueSkateReplaysPause) { window.trueSkateReplaysPause(); }")

    fun seekTo(seconds: Double) = evaluate("if (window.trueSkateReplaysSeek) { window.trueSkateReplaysSeek($seconds); }")

    fun setPlaybackRate(rate: Float) {
        pendingRate = rate
        evaluate("if (window.trueSkateReplaysRate) { window.trueSkateReplaysRate($rate); }")
    }

    fun setLoop(loop: Boolean) {
        pendingLoop = loop
        evaluate("if (window.trueSkateReplaysLoop) { window.trueSkateReplaysLoop($loop); }")
    }

    fun setMuted(muted: Boolean) {
        pendingMuted = muted
        evaluate("if (window.trueSkateReplaysMute) { window.trueSkateReplaysMute($muted); }")
    }

    fun release() {
        if (released) return
        pause()
        released = true
        view.destroy()
    }

    private fun evaluate(script: String) {
        if (!released) view.evaluateJavascript(script, null)
    }

    private fun playerHtml(videoId: String, origin: String, referrer: String): String = """
        <!doctype html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <meta name="referrer" content="strict-origin-when-cross-origin" />
          <style>
            html, body { margin: 0; padding: 0; overflow: hidden; background: #000; }
            #player { width: 100vw; height: 56.25vw; min-height: 220px; max-height: 100vh; }
            iframe { width: 100%; height: 100%; border: 0; }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script>
            var trueSkateReplaysPlayer = null;
            var trueSkateReplaysInitialRate = $pendingRate;
            var trueSkateReplaysInitialLoop = $pendingLoop;
            var trueSkateReplaysInitialMuted = $pendingMuted;
            function reportPlayerError(code) {
              var value = String(code);
              if (value === '101' || value === '150') { value = 'embedding-not-allowed'; }
              else if (value === '153') { value = 'invalid-referrer'; }
              if (window.TrueSkateReplaysBridge && TrueSkateReplaysBridge.onPlayerError) {
                TrueSkateReplaysBridge.onPlayerError(value);
              }
            }
            function onYouTubeIframeAPIReady() {
              trueSkateReplaysPlayer = new YT.Player('player', {
                host: 'https://www.youtube-nocookie.com',
                videoId: '$videoId',
                playerVars: {
                  'autoplay': 1,
                  'playsinline': 1,
                  'rel': 0,
                  'enablejsapi': 1,
                  'modestbranding': 1,
                  'origin': '$origin',
                  'widget_referrer': '$referrer'
                },
                events: {
                  onReady: function () {
                    if (trueSkateReplaysPlayer.setPlaybackRate) { trueSkateReplaysPlayer.setPlaybackRate(trueSkateReplaysInitialRate); }
                    if (trueSkateReplaysPlayer.setLoop) { trueSkateReplaysPlayer.setLoop(trueSkateReplaysInitialLoop); }
                    if (trueSkateReplaysInitialMuted) {
                      if (trueSkateReplaysPlayer.mute) { trueSkateReplaysPlayer.mute(); }
                    } else if (trueSkateReplaysPlayer.unMute) {
                      trueSkateReplaysPlayer.unMute();
                    }
                    trueSkateReplaysPlayer.playVideo();
                  },
                  onError: function (event) { reportPlayerError(event && event.data ? event.data : 'unknown'); }
                }
              });
              setInterval(function () {
                if (!trueSkateReplaysPlayer || !trueSkateReplaysPlayer.getCurrentTime || !window.TrueSkateReplaysBridge) { return; }
                TrueSkateReplaysBridge.onState(
                  trueSkateReplaysPlayer.getCurrentTime() || 0,
                  trueSkateReplaysPlayer.getDuration() || 0,
                  trueSkateReplaysPlayer.getPlayerState && trueSkateReplaysPlayer.getPlayerState() === YT.PlayerState.PLAYING,
                  trueSkateReplaysPlayer.getPlaybackRate ? trueSkateReplaysPlayer.getPlaybackRate() : 1
                );
              }, 250);
            }
            window.trueSkateReplaysPlay = function () { if (trueSkateReplaysPlayer && trueSkateReplaysPlayer.playVideo) { trueSkateReplaysPlayer.playVideo(); } };
            window.trueSkateReplaysPause = function () { if (trueSkateReplaysPlayer && trueSkateReplaysPlayer.pauseVideo) { trueSkateReplaysPlayer.pauseVideo(); } };
            window.trueSkateReplaysSeek = function (seconds) { if (trueSkateReplaysPlayer && trueSkateReplaysPlayer.seekTo) { trueSkateReplaysPlayer.seekTo(seconds, true); } };
            window.trueSkateReplaysRate = function (rate) { if (trueSkateReplaysPlayer && trueSkateReplaysPlayer.setPlaybackRate) { trueSkateReplaysPlayer.setPlaybackRate(rate); } };
            window.trueSkateReplaysLoop = function (loop) { if (trueSkateReplaysPlayer && trueSkateReplaysPlayer.setLoop) { trueSkateReplaysPlayer.setLoop(loop); } };
            window.trueSkateReplaysMute = function (muted) {
              if (!trueSkateReplaysPlayer) { return; }
              if (muted) { trueSkateReplaysPlayer.mute(); } else { trueSkateReplaysPlayer.unMute(); }
            };
          </script>
          <script src="https://www.youtube.com/iframe_api" onerror="reportPlayerError('api-load')"></script>
        </body>
        </html>
    """.trimIndent()

    companion object {
        private const val TAG = "True Skate ReplaysPlayer"
    }
}
