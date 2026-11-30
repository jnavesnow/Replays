package com.analogy.clipdeck.sdk.android

import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient

class CompliantYouTubePlayer(context: Context) {
    val view: WebView = WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        webViewClient = WebViewClient()
    }

    private var loadedVideoId: String? = null

    fun load(videoId: String) {
        if (loadedVideoId == videoId) return
        loadedVideoId = videoId
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
        view.loadDataWithBaseURL("https://www.youtube.com", playerHtml(safeId), "text/html", "UTF-8", null)
    }

    fun pause() {
        view.evaluateJavascript("if (window.clipDeckPause) { window.clipDeckPause(); }", null)
    }

    fun release() {
        pause()
        view.destroy()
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
                playerVars: { 'playsinline': 1, 'rel': 0, 'enablejsapi': 1 },
                events: { onReady: function () {} }
              });
            }
            window.clipDeckPause = function () {
              if (clipDeckPlayer && clipDeckPlayer.pauseVideo) { clipDeckPlayer.pauseVideo(); }
            };
          </script>
          <script src="https://www.youtube.com/iframe_api"></script>
        </body>
        </html>
    """.trimIndent()
}
