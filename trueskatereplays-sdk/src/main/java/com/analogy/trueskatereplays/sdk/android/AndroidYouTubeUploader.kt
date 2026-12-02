package com.analogy.trueskatereplays.sdk.android

import com.analogy.trueskatereplays.sdk.core.ClipPublishRequest
import com.analogy.trueskatereplays.sdk.core.ClipPublishingService
import com.analogy.trueskatereplays.sdk.core.PublishOutcome
import com.analogy.trueskatereplays.sdk.core.YouTubeMetadataValidator
import com.analogy.trueskatereplays.sdk.core.YouTubePrivacy
import com.analogy.trueskatereplays.sdk.core.YouTubeLinkProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class AndroidYouTubeUploader(
    private val linkProvider: YouTubeLinkProvider,
) : ClipPublishingService {

    override suspend fun publish(request: ClipPublishRequest): PublishOutcome = withContext(Dispatchers.IO) {
        val accessToken = linkProvider.currentAccessToken()
            ?: return@withContext PublishOutcome.Failure("Link your YouTube channel before publishing.")

        val validation = YouTubeMetadataValidator.validate(request)
        if (!validation.valid) {
            return@withContext PublishOutcome.Failure(validation.reasons.joinToString(" "))
        }

        val clipFile = File(request.filePath)
        if (!clipFile.exists()) {
            return@withContext PublishOutcome.Failure("Recording was not found on this device.")
        }

        try {
            val snippet = JSONObject()
                .put("title", request.title.take(100))
                .put("description", "Captured and trimmed with True Skate Replays. ${YouTubeMetadataValidator.REQUIRED_HASHTAG}")
                .put("categoryId", YouTubeMetadataValidator.REQUIRED_CATEGORY_ID)
                .put("tags", JSONArray(request.tags))
            val status = JSONObject()
                .put("privacyStatus", if (request.privacy == YouTubePrivacy.PUBLIC) "public" else "unlisted")
                .put("embeddable", true)
                .put("selfDeclaredMadeForKids", false)
            val metadata = JSONObject().put("snippet", snippet).put("status", status)

            val boundary = "trueskatereplays-${System.currentTimeMillis()}"
            val body = buildMultipartBody(metadata.toString(), clipFile, boundary)
            val endpoint = URL("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=multipart&part=snippet,status")
            val connection = endpoint.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }

            val responseCode = connection.responseCode
            val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader().use { it.readText() }

            if (responseCode in 200..299) {
                val videoId = JSONObject(response).optString("id")
                if (videoId.isBlank()) {
                    PublishOutcome.Failure("YouTube accepted the upload but returned no video id.")
                } else {
                    PublishOutcome.Success(videoId, "https://www.youtube.com/watch?v=$videoId")
                }
            } else {
                PublishOutcome.Failure("YouTube upload failed ($responseCode): ${response.take(240)}")
            }
        } catch (error: Exception) {
            PublishOutcome.Failure(error.message ?: "YouTube upload failed.")
        }
    }

    private fun buildMultipartBody(metadata: String, clipFile: File, boundary: String): ByteArray {
        val output = ByteArrayOutputStream()
        output.write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray(Charsets.UTF_8))
        output.write(metadata.toByteArray(Charsets.UTF_8))
        output.write("\r\n--$boundary\r\nContent-Type: video/mp4\r\n\r\n".toByteArray(Charsets.UTF_8))
        output.write(clipFile.readBytes())
        output.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
        return output.toByteArray()
    }
}
