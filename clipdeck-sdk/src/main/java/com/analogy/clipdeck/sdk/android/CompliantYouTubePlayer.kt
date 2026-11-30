package com.analogy.clipdeck.sdk.android

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import com.analogy.clipdeck.sdk.core.youtube.YouTubeVideoId

data class YouTubePlayerSnapshot(
    val currentSeconds: Double = 0.0,
    val durationSeconds: Double = 0.0,
    val isPlaying: Boolean = false,
    val playbackRate: Float = 1f,
)

class CompliantYouTubePlayer(context: Context) {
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
        }
        addJavascriptInterface(bridge, "ClipDeckBridge")
    }

    var onSnapshot: ((YouTubePlayerSnapshot) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    private var loadedVideoId: String? = null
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
            "https://www.youtube-nocookie.com",
            playerHtml(canonical),
            "text/html",
            "UTF-8",
            null,
        )
    }

    fun play() = evaluate("if (window.clipDeckPlay) { window.clipDeckPlay(); }")

    fun pause() = evaluate("if (window.clipDeckPause) { window.clipDeckPause(); }")

    fun seekTo(seconds: Double) = evaluate("if (window.clipDeckSeek) { window.clipDeckSeek($seconds); }")

    fun setPlaybackRate(rate: Float) = evaluate("if (window.clipDeckRate) { window.clipDeckRate($rate); }")

    fun setLoop(loop: Boolean) = evaluate("if (window.clipDeckLoop) { window.clipDeckLoop($loop); }")

    fun setMuted(muted: Boolean) = evaluate("if (window.clipDeckMute) { window.clipDeckMute($muted); }")

    fun release() {
        if (released) return
        pause()
        released = true
        view.destroy()
    }

    private fun evaluate(script: String) {
        if (!released) view.evaluateJavascript(script, null)
    }

    private fun playerHtml(videoId: String): String = """
        <!doctype html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <style>
            html, body { margin: 0; padding: 0; background: #000; }
            #player { width: 100vw; height: 56.25vw; max-height: 100vh; }
            iframe { width: 100%; height: 100%; border: 0; }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script>
            var clipDeckPlayer = null;
            function reportPlayerError(code) {
              if (window.ClipDeckBridge && ClipDeckBridge.onPlayerError) {
                ClipDeckBridge.onPlayerError(String(code));
              }
            }
            function onYouTubeIframeAPIReady() {
              clipDeckPlayer = new YT.Player('player', {
                host: 'https://www.youtube-nocookie.com',
                videoId: '$videoId',
                playerVars: {
                  'autoplay': 1,
                  'playsinline': 1,
                  'rel': 0,
                  'enablejsapi': 1,
                  'modestbranding': 1,
                  'origin': 'https://www.youtube-nocookie.com',
                  'widget_referrer': 'https://www.youtube-nocookie.com'
                },
                events: {
                  onReady: function () { clipDeckPlayer.playVideo(); },
                  onError: function (event) { reportPlayerError(event && event.data ? event.data : 'unknown'); }
                }
              });
              setInterval(function () {
                if (!clipDeckPlayer || !clipDeckPlayer.getCurrentTime || !window.ClipDeckBridge) { return; }
                ClipDeckBridge.onState(
                  clipDeckPlayer.getCurrentTime() || 0,
                  clipDeckPlayer.getDuration() || 0,
                  clipDeckPlayer.getPlayerState && clipDeckPlayer.getPlayerState() === YT.PlayerState.PLAYING,
                  clipDeckPlayer.getPlaybackRate ? clipDeckPlayer.getPlaybackRate() : 1
                );
              }, 250);
            }
            window.clipDeckPlay = function () { if (clipDeckPlayer && clipDeckPlayer.playVideo) { clipDeckPlayer.playVideo(); } };
            window.clipDeckPause = function () { if (clipDeckPlayer && clipDeckPlayer.pauseVideo) { clipDeckPlayer.pauseVideo(); } };
            window.clipDeckSeek = function (seconds) { if (clipDeckPlayer && clipDeckPlayer.seekTo) { clipDeckPlayer.seekTo(seconds, true); } };
            window.clipDeckRate = function (rate) { if (clipDeckPlayer && clipDeckPlayer.setPlaybackRate) { clipDeckPlayer.setPlaybackRate(rate); } };
            window.clipDeckLoop = function (loop) { if (clipDeckPlayer && clipDeckPlayer.setLoop) { clipDeckPlayer.setLoop(loop); } };
            window.clipDeckMute = function (muted) {
              if (!clipDeckPlayer) { return; }
              if (muted) { clipDeckPlayer.mute(); } else { clipDeckPlayer.unMute(); }
            };
          </script>
          <script src="https://www.youtube.com/iframe_api" onerror="reportPlayerError('api-load')"></script>
        </body>
        </html>
    """.trimIndent()
}
