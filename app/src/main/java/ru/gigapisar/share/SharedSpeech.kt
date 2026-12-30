package ru.gigapisar.share

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import kotlinx.coroutines.runBlocking
import ru.gigapisar.model.ModelManager
import ru.gigapisar.model.TinyAsrStore
import ru.gigapisar.settings.SettingsRepository
import ru.gigapisar.settings.SpeechEngineKind
import ru.gigapisar.speech.GigaAmEngine
import ru.gigapisar.speech.GigaAmOnnxRecognizer
import ru.gigapisar.speech.SpeechEngine
import ru.gigapisar.speech.TinyAsrRecognizer

/**
 * One recognizer for the whole process: the dictation service and the speech shared with
 * trusted apps ([SpeechProvider]) use the same loaded model, never two copies in memory.
 * Only the selected engine is loaded. If TinyASR fails, GigaAM takes the take.
 */
object SharedSpeech {
    private const val IDLE_CLOSE_MS = 90_000L

    private var manager: ModelManager? = null
    private var tinyStore: TinyAsrStore? = null
    private var engine: SpeechEngine? = null
    private var loaded: SpeechEngineKind? = null
    private val idle by lazy { Handler(HandlerThread("shared-speech-idle").apply { start() }.looper) }

    /** The dictation service is running: the model stays loaded for it. */
    @Volatile
    var serviceAlive = false

    @Synchronized
    fun manager(context: Context): ModelManager = manager ?: ModelManager(context.applicationContext).also { manager = it }

    @Synchronized
    fun tinyStore(context: Context): TinyAsrStore =
        tinyStore ?: TinyAsrStore(context.applicationContext).also { tinyStore = it }

    @Synchronized
    fun recognizer(context: Context): SpeechEngine {
        val wanted = selected(context)
        if (engine != null && loaded == wanted) return engine!!
        engine?.close()
        engine = open(context, wanted)
        loaded = wanted
        return engine!!
    }

    fun ready(context: Context): Boolean {
        val giga = manager(context).isInstalled()
        val tiny = tinyStore(context).isInstalled()
        return when (selected(context)) {
            SpeechEngineKind.TINYASR -> tiny || giga
            SpeechEngineKind.GIGAAM -> giga
        }
    }

    /** The service stops: free the model unless a guest is still using it (then the idle timer frees it). */
    fun serviceGone() {
        serviceAlive = false
        scheduleClose()
    }

    /** Recognition for another app. Without the service the model is unloaded after a quiet while. */
    fun transcribeForGuest(
        context: Context,
        pcm: ShortArray,
    ): String {
        idle.removeCallbacksAndMessages(null)
        try {
            return transcribe(context, pcm)
        } finally {
            if (!serviceAlive) scheduleClose()
        }
    }

    fun transcribe(
        context: Context,
        pcm: ShortArray,
    ): String {
        val wanted = selected(context)
        return try {
            recognizer(context).transcribe(pcm)
        } catch (error: Throwable) {
            if (wanted != SpeechEngineKind.TINYASR) throw error
            if (!manager(context).isInstalled()) throw error
            engine?.close()
            engine = open(context, SpeechEngineKind.GIGAAM)
            loaded = SpeechEngineKind.GIGAAM
            engine!!.transcribe(pcm)
        }
    }

    /**
     * A guest is about to send a take (its user has started speaking): load the model now, in
     * the background, and keep it for the quiet while that follows.
     */
    fun prepareForGuest(context: Context) {
        idle.removeCallbacksAndMessages(null)
        idle.post {
            runCatching { recognizer(context).prepare() }
            if (!serviceAlive) scheduleClose()
        }
    }

    @Synchronized
    fun unload() {
        engine?.close()
        engine = null
        loaded = null
    }

    private fun selected(context: Context): SpeechEngineKind =
        runBlocking { SettingsRepository.speechEngineNow(context) }

    private fun open(
        context: Context,
        kind: SpeechEngineKind,
    ): SpeechEngine =
        when (kind) {
            SpeechEngineKind.TINYASR ->
                if (tinyStore(context).isInstalled()) {
                    TinyAsrRecognizer(context, tinyStore(context))
                } else {
                    GigaAmEngine(GigaAmOnnxRecognizer(context.applicationContext, manager(context)))
                }
            SpeechEngineKind.GIGAAM ->
                GigaAmEngine(GigaAmOnnxRecognizer(context.applicationContext, manager(context)))
        }

    private fun scheduleClose() {
        idle.removeCallbacksAndMessages(null)
        idle.postDelayed({ if (!serviceAlive) synchronized(this) { unload() } }, IDLE_CLOSE_MS)
    }
}
