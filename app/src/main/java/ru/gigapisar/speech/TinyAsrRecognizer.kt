package ru.gigapisar.speech

import android.content.Context
import ru.gigapisar.model.TinyAsrConfig
import ru.gigapisar.model.TinyAsrStore
import kotlin.math.max
import kotlin.math.min

/** TinyASR en-ru-uk, loaded only while this engine is selected. */
class TinyAsrRecognizer(
    context: Context,
    private val store: TinyAsrStore = TinyAsrStore(context),
) : SpeechEngine {
    private var handle = 0L

    @Synchronized
    override fun prepare() {
        open()
    }

    @Synchronized
    override fun transcribe(pcm: ShortArray): String {
        require(pcm.isNotEmpty()) { "Empty audio" }
        open()
        val text = TinyAsrNative.transcribe(handle, pcm, "ru").trim()
        return text.trimEnd('.', '…', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
            .let { cleaned ->
                // TinyASR often ends a take with an ellipsis; drop that trailing mark.
                cleaned.removeSuffix("...").trim()
            }
    }

    @Synchronized
    override fun close() {
        if (handle != 0L) {
            TinyAsrNative.free(handle)
            handle = 0L
        }
    }

    private fun open() {
        if (handle != 0L) return
        check(store.isInstalled()) { "Модель TinyASR не установлена" }
        handle =
            TinyAsrNative.load(
                store.file(TinyAsrConfig.MODEL_FILE).absolutePath,
                store.file(TinyAsrConfig.VAD_FILE).absolutePath,
            )
        TinyAsrNative.setThreads(handle, threadCount())
    }

    companion object {
        fun threadCount(): Int {
            val cores = Runtime.getRuntime().availableProcessors()
            return min(4, max(2, cores))
        }
    }
}
