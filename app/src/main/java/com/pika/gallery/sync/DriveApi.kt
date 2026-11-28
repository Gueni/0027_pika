package com.pika.gallery.sync

import android.content.Context
import com.pika.gallery.data.Media
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/** Minimal Google Drive v3 REST client (folders + resumable uploads). */
class DriveApi(private val token: String) {

    class AuthException : Exception("Drive token rejected")
    class DriveHttpException(val code: Int, message: String) : Exception(message)

    companion object {
        private const val FILES = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private val JSON: MediaType = "application/json; charset=UTF-8".toMediaType()

        private val client: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.MINUTES)
                .writeTimeout(5, TimeUnit.MINUTES)
                .build()
        }
    }

    private fun Request.Builder.auth() = header("Authorization", "Bearer $token")

    private fun Response.ensureOk(): Response {
        if (code == 401) throw AuthException()
        if (!isSuccessful) {
            val body = body?.string().orEmpty()
            throw DriveHttpException(code, "Drive error $code: ${body.take(300)}")
        }
        return this
    }

    fun aboutEmail(): String? {
        val url = "https://www.googleapis.com/drive/v3/about?fields=user(emailAddress,displayName)"
        client.newCall(Request.Builder().url(url).auth().get().build()).execute().use { r ->
            r.ensureOk()
            val user = JSONObject(r.body!!.string()).optJSONObject("user") ?: return null
            return user.optString("emailAddress").ifBlank { user.optString("displayName") }.ifBlank { null }
        }
    }

    fun isFolderAlive(id: String): Boolean {
        val url = "$FILES/$id".toHttpUrl().newBuilder().addQueryParameter("fields", "id,trashed").build()
        client.newCall(Request.Builder().url(url).auth().get().build()).execute().use { r ->
            if (r.code == 404) return false
            r.ensureOk()
            return !JSONObject(r.body!!.string()).optBoolean("trashed", false)
        }
    }

    fun findFolder(name: String, parentId: String?): String? {
        val safe = name.replace("\\", "\\\\").replace("'", "\\'")
        val q = "mimeType='$FOLDER_MIME' and name='$safe' and trashed=false and '${parentId ?: "root"}' in parents"
        val url = FILES.toHttpUrl().newBuilder()
            .addQueryParameter("q", q)
            .addQueryParameter("fields", "files(id,name)")
            .addQueryParameter("spaces", "drive")
            .build()
        client.newCall(Request.Builder().url(url).auth().get().build()).execute().use { r ->
            r.ensureOk()
            val files = JSONObject(r.body!!.string()).optJSONArray("files") ?: return null
            return if (files.length() > 0) files.getJSONObject(0).getString("id") else null
        }
    }

    fun createFolder(name: String, parentId: String?): String {
        val meta = JSONObject().put("name", name).put("mimeType", FOLDER_MIME)
        if (parentId != null) meta.put("parents", JSONArray().put(parentId))
        val req = Request.Builder().url("$FILES?fields=id").auth()
            .post(meta.toString().toRequestBody(JSON)).build()
        client.newCall(req).execute().use { r ->
            r.ensureOk()
            return JSONObject(r.body!!.string()).getString("id")
        }
    }

    fun ensureFolder(name: String, parentId: String?): String =
        findFolder(name, parentId) ?: createFolder(name, parentId)

    /** Streams the file to Drive with a resumable session. Returns the Drive file id. */
    fun upload(context: Context, m: Media, parentId: String, onProgress: (Long, Long) -> Unit = { _, _ -> }): String {
        val resolver = context.contentResolver
        val length = resolver.openAssetFileDescriptor(m.uri, "r")?.use { it.length } ?: -1L
        val total = if (length > 0) length else m.size

        val meta = JSONObject()
            .put("name", m.name)
            .put("parents", JSONArray().put(parentId))
            .put("description", "Backed up by Pika from ${m.relativePath}")
        if (m.dateTaken > 0) meta.put("createdTime", iso(m.dateTaken))
        if (m.dateModified > 0) meta.put("modifiedTime", iso(m.dateModified * 1000))

        val init = Request.Builder()
            .url("$UPLOAD?uploadType=resumable&fields=id")
            .auth()
            .header("X-Upload-Content-Type", m.mimeType)
            .apply { if (total > 0) header("X-Upload-Content-Length", total.toString()) }
            .post(meta.toString().toRequestBody(JSON))
            .build()
        val location = client.newCall(init).execute().use { r ->
            r.ensureOk()
            r.header("Location") ?: throw IOException("Drive did not return an upload session")
        }

        val body = object : RequestBody() {
            override fun contentType(): MediaType? = m.mimeType.toMediaTypeOrNull()
            override fun contentLength(): Long = if (total > 0) total else -1L
            override fun writeTo(sink: BufferedSink) {
                val input = resolver.openInputStream(m.uri) ?: throw FileNotFoundException(m.name)
                input.source().use { src ->
                    var sent = 0L
                    val buffer = okio.Buffer()
                    while (true) {
                        val read = src.read(buffer, 256 * 1024L)
                        if (read == -1L) break
                        sink.write(buffer, read)
                        sent += read
                        onProgress(sent, total)
                    }
                }
            }
        }
        val put = Request.Builder().url(location).auth().put(body).build()
        client.newCall(put).execute().use { r ->
            r.ensureOk()
            return JSONObject(r.body!!.string()).getString("id")
        }
    }

    private fun iso(ms: Long): String = DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(ms))
}
