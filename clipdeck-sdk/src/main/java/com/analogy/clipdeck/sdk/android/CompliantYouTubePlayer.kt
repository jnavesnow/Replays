package com.analogy.clipdeck.sdk.android

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient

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
    }

    val view: WebView = WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        webViewClient = WebViewClient()
        addJavascriptInterface(bridge, "ClipDeckBridge")
    }

    var onSnapshot: ((YouTubePlayerSnapshot) -> Unit)? = null
    private var loadedVideoId: String? = null

    fun load(videoId: String) {
        if (loadedVideoId == videoId) return
        loadedVideoId = videoId
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
        view.loadDataWithBaseURL("https://www.youtube.com", playerHtml(safeId), "text/html", "UTF-8", null)
    }

    fun play() = evaluate("if (window.clipDeckPlay) { window.clipDeckPlay(); }")

    fun pause() = evaluate("if (window.clipDeckPause) { window.clipDeckPause(); }")

    fun seekTo(seconds: Double) = evaluate("if (window.clipDeckSeek) { window.clipDeckSeek($seconds); }")

    fun setPlaybackRate(rate: Float) = evaluate("if (window.clipDeckRate) { window.clipDeckRate($rate); }")

    fun setLoop(loop: Boolean) = evaluate("if (window.clipDeckLoop) { window.clipDeckLoop($loop); }")

    fun setMuted(muted: Boolean) = evaluate("if (window.clipDeckMute) { window.clipDeckMute($muted); }")

    fun release() {
        pause()
        view.destroy()
    }

    private fun evaluate(script: String) {
        view.evaluateJavascript(script, null)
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
            function onYouTubeIframeAPIReady() {
              clipDeckPlayer = new YT.Player('player', {
                videoId: '$videoId',
                playerVars: { 'playsinline': 1, 'rel': 0, 'enablejsapi': 1, 'modestbranding': 1 },
                events: { onReady: function () { clipDeckPlayer.playVideo(); } }
              });
              setInterval(function () {
                if (!clipDeckPlayer || !clipDeckPlayer.getCurrentTime || !ClipDeckBridge) { return; }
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
          <script src="https://www.youtube.com/iframe_api"></script>
        </body>
        </html>
    """.trimIndent()
}
