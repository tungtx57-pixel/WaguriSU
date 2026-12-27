package com.sukisu.nova.ui.util

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.sukisu.nova.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

sealed interface AvatarFetchResult {
    data class Success(val file: File, val updatedAt: Long) : AvatarFetchResult
    data class Error(val messageRes: Int, val detail: String? = null) : AvatarFetchResult
}

object TelegramAvatarFetcher {
    private const val AVATAR_FILE_NAME = "custom_avatar.jpg"
    private const val TEMP_FILE_NAME = "custom_avatar.tmp"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 10_000
    private const val MAX_REDIRECTS = 5
    private const val MAX_HTML_BYTES = 512 * 1024
    private const val MAX_IMAGE_BYTES = 5 * 1024 * 1024
    private const val MAX_GALLERY_BYTES = 10 * 1024 * 1024
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"

    private val DIRECT_IMAGE_REGEX =
        Regex("""\.(png|jpe?g|webp|gif|bmp)(?:[?#].*)?$""", RegexOption.IGNORE_CASE)

    private val OG_IMAGE_REGEX_1 = Regex(
        """<meta[^>]+(?:property|name)\s*=\s*["']og:image["'][^>]*content\s*=\s*["']([^"']+)["'][^>]*>""",
        setOf(RegexOption.IGNORE_CASE),
    )
    private val OG_IMAGE_REGEX_2 = Regex(
        """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]*(?:property|name)\s*=\s*["']og:image["'][^>]*>""",
        setOf(RegexOption.IGNORE_CASE),
    )
    private val TG_PHOTO_REGEX_1 = Regex(
        """<img[^>]+class\s*=\s*["'][^"']*tgme_page_photo_image[^"']*["'][^>]*src\s*=\s*["']([^"']+)["'][^>]*>""",
        setOf(RegexOption.IGNORE_CASE),
    )
    private val TG_PHOTO_REGEX_2 = Regex(
        """<img[^>]+src\s*=\s*["']([^"']+)["'][^>]*class\s*=\s*["'][^"']*tgme_page_photo_image[^"']*["'][^>]*>""",
        setOf(RegexOption.IGNORE_CASE),
    )

    fun avatarFile(context: Context): File = File(context.filesDir, AVATAR_FILE_NAME)

    fun hasCustomAvatar(context: Context): Boolean = avatarFile(context).let { it.isFile && it.length() > 0L }

    fun removeAvatar(context: Context): Boolean {
        val file = avatarFile(context)
        return !file.exists() || file.delete()
    }

    /**
     * Normalizes a Telegram handle (`@user`, `user`, `t.me/user`, `telegram.me/user`) or a direct
     * `http(s)://` image/profile URL into an absolute URL. Returns null if the input is invalid.
     */
    fun normalizeInput(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            if (trimmed.any { it.isWhitespace() }) return null
            return runCatching {
                val uri = URI(trimmed)
                if (uri.host.isNullOrBlank()) null else trimmed
            }.getOrNull()
        }
        val stripped = trimmed
            .removePrefix("@")
            .replace(Regex("^(?:www\\.)?(?:t\\.me|telegram\\.me)/", RegexOption.IGNORE_CASE), "")
            .trim()
            .trimStart('@')
            .substringBefore('?')
            .substringBefore('#')
            .trimEnd('/')
        if (stripped.isEmpty() || stripped.any { it.isWhitespace() } || stripped.contains('/')) {
            return null
        }
        if (!stripped.matches(Regex("""^[A-Za-z0-9_]{3,64}$"""))) {
            return null
        }
        return "https://t.me/$stripped"
    }

    suspend fun fetchFromTelegram(context: Context, rawInput: String): AvatarFetchResult =
        withContext(Dispatchers.IO) {
            val normalizedUrl = normalizeInput(rawInput)
                ?: return@withContext AvatarFetchResult.Error(R.string.avatar_invalid_input)
            try {
                val imageUrl = if (isDirectImageUrl(normalizedUrl)) {
                    normalizedUrl
                } else {
                    val (html, finalPageUrl) = fetchHtml(normalizedUrl)
                        ?: return@withContext AvatarFetchResult.Error(R.string.avatar_fetch_failed)
                    extractAvatarUrl(html, finalPageUrl)
                        ?: return@withContext AvatarFetchResult.Error(R.string.avatar_not_found)
                }
                val bytes = downloadBytes(imageUrl, MAX_IMAGE_BYTES)
                    ?: return@withContext AvatarFetchResult.Error(R.string.avatar_fetch_failed)
                writeAndValidateAvatar(context, bytes)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                AvatarFetchResult.Error(R.string.avatar_fetch_failed, e.message)
            }
        }

    suspend fun saveFromGalleryUri(context: Context, uri: Uri): AvatarFetchResult =
        withContext(Dispatchers.IO) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    readLimitedBytes(input, MAX_GALLERY_BYTES)
                } ?: return@withContext AvatarFetchResult.Error(R.string.avatar_invalid_image)
                writeAndValidateAvatar(context, bytes)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                AvatarFetchResult.Error(R.string.avatar_invalid_image, e.message)
            }
        }

    private fun isDirectImageUrl(url: String): Boolean = DIRECT_IMAGE_REGEX.containsMatchIn(url)

    private fun extractAvatarUrl(html: String, baseUrl: String): String? {
        val candidates = sequenceOf(
            OG_IMAGE_REGEX_1.find(html)?.groupValues?.getOrNull(1),
            OG_IMAGE_REGEX_2.find(html)?.groupValues?.getOrNull(1),
            TG_PHOTO_REGEX_1.find(html)?.groupValues?.getOrNull(1),
            TG_PHOTO_REGEX_2.find(html)?.groupValues?.getOrNull(1),
        ).filterNotNull()

        for (raw in candidates) {
            val unescaped = raw.trim()
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
            if (unescaped.isEmpty()) continue
            val resolved = runCatching { URI(baseUrl).resolve(unescaped).toString() }.getOrNull() ?: continue
            val lower = resolved.lowercase()
            // Skip Telegram's generic site logo when an account has no public profile photo.
            if (lower.contains("telegram.org/img/t_logo") || lower.contains("telegram.org/img/website_icon")) {
                continue
            }
            if (lower.startsWith("https://") || lower.startsWith("http://")) {
                return resolved
            }
        }
        return null
    }

    private fun fetchHtml(url: String): Pair<String, String>? {
        val (connection, finalUrl) = openWithSafeRedirects(url) ?: return null
        return try {
            val code = connection.responseCode
            if (code !in 200..299) return null
            val bytes = connection.inputStream.use { readLimitedBytes(it, MAX_HTML_BYTES) } ?: return null
            String(bytes, Charsets.UTF_8) to finalUrl
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadBytes(url: String, maxBytes: Int): ByteArray? {
        val (connection, _) = openWithSafeRedirects(url) ?: return null
        return try {
            val code = connection.responseCode
            if (code !in 200..299) return null
            val contentLength = connection.contentLengthLong
            if (contentLength > maxBytes) return null
            connection.inputStream.use { readLimitedBytes(it, maxBytes) }
        } finally {
            connection.disconnect()
        }
    }

    private fun openWithSafeRedirects(startUrl: String): Pair<HttpURLConnection, String>? {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS + 1) {
            val parsed = runCatching { URI(currentUrl) }.getOrNull() ?: return null
            val scheme = parsed.scheme?.lowercase() ?: return null
            if (scheme != "http" && scheme != "https") return null
            val connection = (URL(currentUrl).openConnection() as? HttpURLConnection) ?: return null
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "text/html,application/xhtml+xml,image/*;q=0.9,*/*;q=0.8")
            val code = try {
                connection.responseCode
            } catch (e: Exception) {
                connection.disconnect()
                throw e
            }
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) return null
                val nextUrl = runCatching { parsed.resolve(location).toString() }.getOrNull() ?: return null
                val nextScheme = runCatching { URI(nextUrl).scheme?.lowercase() }.getOrNull() ?: return null
                // Block HTTPS -> HTTP downgrade on redirect.
                if (scheme == "https" && nextScheme != "https") return null
                currentUrl = nextUrl
            } else {
                return connection to currentUrl
            }
        }
        return null
    }

    private fun readLimitedBytes(input: InputStream, maxBytes: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            output.write(buffer, 0, read)
        }
        return if (total > 0) output.toByteArray() else null
    }

    private fun writeAndValidateAvatar(context: Context, bytes: ByteArray): AvatarFetchResult {
        val temp = File(context.filesDir, TEMP_FILE_NAME)
        val target = avatarFile(context)
        return try {
            temp.outputStream().use { it.write(bytes) }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                temp.delete()
                return AvatarFetchResult.Error(R.string.avatar_invalid_image)
            }
            if (!temp.renameTo(target)) {
                temp.inputStream().use { input ->
                    target.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                temp.delete()
            }
            AvatarFetchResult.Success(target, System.currentTimeMillis())
        } catch (e: Exception) {
            temp.delete()
            AvatarFetchResult.Error(R.string.avatar_invalid_image, e.message)
        }
    }
}
