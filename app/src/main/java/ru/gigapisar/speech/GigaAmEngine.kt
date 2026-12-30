package ru.gigapisar.speech

/** GigaAM behind the shared [SpeechEngine] surface. */
class GigaAmEngine(
    private val recognizer: GigaAmOnnxRecognizer,
) : SpeechEngine {
    override fun prepare() = recognizer.prepare()

    override fun transcribe(pcm: ShortArray): String = recognizer.transcribe(pcm)

    override fun close() = recognizer.close()
}
