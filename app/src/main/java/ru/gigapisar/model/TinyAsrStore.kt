package ru.gigapisar.model

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/** TinyASR model files on the phone: download, unpack, and check. */
class TinyAsrStore(
    context: Context,
) {
    private val directory: File =
        context.applicationContext.getDir(TinyAsrConfig.DIRECTORY_NAME, Context.MODE_PRIVATE)

    fun file(name: String): File = File(directory, name)

    fun isInstalled(): Boolean =
        try {
            file(TinyAsrConfig.READY_FILE).exists() &&
                file(TinyAsrConfig.MODEL_FILE).length() == TinyAsrConfig.MODEL_SIZE &&
                file(TinyAsrConfig.VAD_FILE).length() == TinyAsrConfig.VAD_SIZE
        } catch (_: Throwable) {
            false
        }

    suspend fun download(onProgress: suspend (Int) -> Unit) {
        withContext(Dispatchers.IO) {
            directory.mkdirs()
            file(TinyAsrConfig.READY_FILE).delete()
            try {
                downloadAndUnpack(
                    TinyAsrConfig.MODEL_URL,
                    TinyAsrConfig.MODEL_GZ_SHA256,
                    TinyAsrConfig.MODEL_FILE,
                    TinyAsrConfig.MODEL_SIZE,
                ) { onProgress((it * 90) / 100) }
                downloadAndUnpack(
                    TinyAsrConfig.VAD_URL,
                    TinyAsrConfig.VAD_GZ_SHA256,
                    TinyAsrConfig.VAD_FILE,
                    TinyAsrConfig.VAD_SIZE,
                ) { onProgress(90 + (it * 10) / 100) }
                file(TinyAsrConfig.READY_FILE).writeText("ok")
                onProgress(100)
            } catch (error: Throwable) {
                file(TinyAsrConfig.READY_FILE).delete()
                file(TinyAsrConfig.MODEL_FILE).delete()
                file(TinyAsrConfig.VAD_FILE).delete()
                throw error
            }
        }
    }

    private suspend fun downloadAndUnpack(
        url: String,
        sha256: String,
        destName: String,
        expectedSize: Long,
        onProgress: suspend (Int) -> Unit,
    ) {
        val packed = file("$destName.gz.part")
        val unpacked = file("$destName.part")
        packed.delete()
        unpacked.delete()
        download(url, packed, sha256, onProgress)
        GZIPInputStream(packed.inputStream().buffered()).use { input ->
            FileOutputStream(unpacked).use { output -> input.copyTo(output) }
        }
        packed.delete()
        require(unpacked.length() == expectedSize) {
            "Неверный размер файла $destName: ${unpacked.length()}"
        }
        val dest = file(destName)
        dest.delete()
        check(unpacked.renameTo(dest)) { "Не удалось сохранить $destName" }
    }

    private suspend fun download(
        address: String,
        destination: File,
        expectedSha256: String,
        onProgress: suspend (Int) -> Unit,
    ) {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 30_000
        }
        try {
            require(connection.responseCode in 200..299) { "Сервер ответил ${connection.responseCode}" }
            val total = connection.contentLengthLong.coerceAtLeast(1L)
            val digest = MessageDigest.getInstance("SHA-256")
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count <= 0) break
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        read += count
                        onProgress(((read * 100) / total).toInt().coerceIn(0, 99))
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            require(actual == expectedSha256) { "Контрольная сумма модели не совпала" }
        } finally {
            connection.disconnect()
        }
    }
}
