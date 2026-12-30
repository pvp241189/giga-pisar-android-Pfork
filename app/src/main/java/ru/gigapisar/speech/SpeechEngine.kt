package ru.gigapisar.speech

/** One loaded recognizer. Only the selected engine stays in memory. */
interface SpeechEngine {
    fun prepare()

    fun transcribe(pcm: ShortArray): String

    fun close()
}
