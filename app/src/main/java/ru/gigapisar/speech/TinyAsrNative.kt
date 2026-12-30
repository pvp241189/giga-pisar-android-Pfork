package ru.gigapisar.speech

/** JNI entry points for the vendored TinyASR C API. */
internal object TinyAsrNative {
    init {
        System.loadLibrary("tinyasr_jni")
    }

    external fun load(
        asrPath: String,
        vadPath: String,
    ): Long

    external fun setThreads(
        handle: Long,
        threads: Int,
    )

    external fun free(handle: Long)

    external fun transcribe(
        handle: Long,
        pcm: ShortArray,
        lang: String,
    ): String
}
