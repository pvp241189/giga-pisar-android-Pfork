#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include "tinyasr.h"

static char *append_piece_texts(char *acc, const char *json) {
    if (json == NULL) return acc;
    const char *p = json;
    while ((p = strstr(p, "\"text\"")) != NULL) {
        p += 6;
        while (*p == ' ' || *p == ':') p++;
        if (*p != '"') continue;
        p++;
        const char *start = p;
        while (*p && *p != '"') {
            if (*p == '\\' && p[1]) p += 2;
            else p++;
        }
        size_t add = (size_t)(p - start);
        size_t old = acc ? strlen(acc) : 0;
        char *next = (char *)realloc(acc, old + add + 2);
        if (next == NULL) return acc;
        acc = next;
        if (old > 0) acc[old++] = ' ';
        memcpy(acc + old, start, add);
        acc[old + add] = 0;
        if (*p == '"') p++;
    }
    return acc;
}

JNIEXPORT jlong JNICALL
Java_ru_gigapisar_speech_TinyAsrNative_load(JNIEnv *env, jclass clazz, jstring asr_path, jstring vad_path) {
    (void)clazz;
    const char *asr = (*env)->GetStringUTFChars(env, asr_path, NULL);
    const char *vad = (*env)->GetStringUTFChars(env, vad_path, NULL);
    char err[512];
    err[0] = 0;
    tinyasr_models *m = tinyasr_load_file(asr, vad, err, sizeof err);
    (*env)->ReleaseStringUTFChars(env, asr_path, asr);
    (*env)->ReleaseStringUTFChars(env, vad_path, vad);
    if (m == NULL) {
        jclass ex = (*env)->FindClass(env, "java/lang/IllegalStateException");
        (*env)->ThrowNew(env, ex, err[0] ? err : "TinyASR failed to load");
        return 0;
    }
    return (jlong)(intptr_t)m;
}

JNIEXPORT void JNICALL
Java_ru_gigapisar_speech_TinyAsrNative_setThreads(JNIEnv *env, jclass clazz, jlong handle, jint threads) {
    (void)env;
    (void)clazz;
    tinyasr_models *m = (tinyasr_models *)(intptr_t)handle;
    if (m != NULL) tinyasr_set_threads(m, threads < 1 ? 1 : (uint32_t)threads);
}

JNIEXPORT void JNICALL
Java_ru_gigapisar_speech_TinyAsrNative_free(JNIEnv *env, jclass clazz, jlong handle) {
    (void)env;
    (void)clazz;
    tinyasr_models *m = (tinyasr_models *)(intptr_t)handle;
    if (m != NULL) tinyasr_free(m);
}

JNIEXPORT jstring JNICALL
Java_ru_gigapisar_speech_TinyAsrNative_transcribe(JNIEnv *env, jclass clazz, jlong handle, jshortArray pcm, jstring lang) {
    (void)clazz;
    tinyasr_models *m = (tinyasr_models *)(intptr_t)handle;
    if (m == NULL || pcm == NULL) return (*env)->NewStringUTF(env, "");
    jsize n = (*env)->GetArrayLength(env, pcm);
    jshort *samples = (*env)->GetShortArrayElements(env, pcm, NULL);
    float *f = (float *)malloc((size_t)n * sizeof(float));
    if (f == NULL) {
        (*env)->ReleaseShortArrayElements(env, pcm, samples, JNI_ABORT);
        return (*env)->NewStringUTF(env, "");
    }
    for (jsize i = 0; i < n; i++) f[i] = samples[i] / 32768.0f;
    (*env)->ReleaseShortArrayElements(env, pcm, samples, JNI_ABORT);

    const char *lang_c = lang ? (*env)->GetStringUTFChars(env, lang, NULL) : "ru";
    char err[512];
    err[0] = 0;
    tinyasr_file *file = tinyasr_file_new(m, lang_c, 4, err, sizeof err);
    if (lang) (*env)->ReleaseStringUTFChars(env, lang, lang_c);
    if (file == NULL) {
        free(f);
        jclass ex = (*env)->FindClass(env, "java/lang/IllegalStateException");
        (*env)->ThrowNew(env, ex, err[0] ? err : "TinyASR session failed");
        return NULL;
    }

    const size_t chunk = 16000;
    size_t off = 0;
    char *text = NULL;
    while (off < (size_t)n) {
        size_t take = (size_t)n - off;
        if (take > chunk) take = chunk;
        tinyasr_file_push(file, f + off, take);
        off += take;
        const char *piece;
        while ((piece = tinyasr_file_next(file)) != NULL) {
            text = append_piece_texts(text, piece);
        }
    }
    tinyasr_file_finish(file);
    const char *piece;
    while ((piece = tinyasr_file_next(file)) != NULL) {
        text = append_piece_texts(text, piece);
    }
    tinyasr_file_free(file);
    free(f);
    jstring out = (*env)->NewStringUTF(env, text ? text : "");
    free(text);
    return out;
}
