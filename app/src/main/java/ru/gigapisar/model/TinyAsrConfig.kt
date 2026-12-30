package ru.gigapisar.model

object TinyAsrConfig {
    const val DIRECTORY_NAME = "tinyasr"
    const val MODEL_FILE = "en-ru-uk.tzf"
    const val VAD_FILE = "silero_vad.onnx"
    const val READY_FILE = ".ready"

    const val MODEL_URL = "https://github.com/dkaraush/tinyasr/raw/main/models/en-ru-uk.tzf.gz"
    const val VAD_URL = "https://github.com/dkaraush/tinyasr/raw/main/models/silero_vad.onnx.gz"

    const val MODEL_GZ_SHA256 = "5215d4e6c90b9c119f1267862d83833ba5b6ea9c28c5df4ebefe4265e26f2f53"
    const val VAD_GZ_SHA256 = "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13"
    const val MODEL_SIZE = 38_257_705L
    const val VAD_SIZE = 2_204_103L
}
