#include <stdio.h>
#include <stdlib.h>
#include <stdint.h>
#include <string.h>
#include "../third_party/tinyasr/include/tinyasr.h"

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
        if (!next) return acc;
        acc = next;
        if (old > 0) acc[old++] = ' ';
        memcpy(acc + old, start, add);
        acc[old + add] = 0;
        if (*p == '"') p++;
    }
    return acc;
}

static int read_wav_pcm16(const char *path, int16_t **out, size_t *n_out) {
    FILE *f = fopen(path, "rb");
    if (!f) return -1;
    unsigned char hdr[44];
    if (fread(hdr, 1, 44, f) != 44) { fclose(f); return -1; }
    if (memcmp(hdr, "RIFF", 4) || memcmp(hdr + 8, "WAVE", 4)) { fclose(f); return -1; }
    fseek(f, 0, SEEK_END);
    long size = ftell(f) - 44;
    fseek(f, 44, SEEK_SET);
    int16_t *pcm = (int16_t *)malloc((size_t)size);
    if (!pcm) { fclose(f); return -1; }
    size_t n = fread(pcm, 1, (size_t)size, f) / 2;
    fclose(f);
    *out = pcm;
    *n_out = n;
    return 0;
}

int main(int argc, char **argv) {
    if (argc < 4) {
        fprintf(stderr, "usage: %s model.tzf vad.onnx sample.wav\n", argv[0]);
        return 2;
    }
    char err[512] = {0};
    tinyasr_models *m = tinyasr_load_file(argv[1], argv[2], err, sizeof err);
    if (!m) { fprintf(stderr, "load: %s\n", err); return 1; }
    tinyasr_set_threads(m, 4);
    int16_t *pcm = NULL;
    size_t n = 0;
    if (read_wav_pcm16(argv[3], &pcm, &n) != 0) { fprintf(stderr, "wav\n"); return 1; }
    float *f = (float *)malloc(n * sizeof(float));
    for (size_t i = 0; i < n; i++) f[i] = pcm[i] / 32768.0f;
    tinyasr_file *file = tinyasr_file_new(m, "ru", 4, err, sizeof err);
    if (!file) { fprintf(stderr, "file: %s\n", err); return 1; }
    char *text = NULL;
    size_t off = 0;
    while (off < n) {
        size_t take = n - off;
        if (take > 16000) take = 16000;
        tinyasr_file_push(file, f + off, take);
        off += take;
        const char *piece;
        while ((piece = tinyasr_file_next(file)) != NULL) text = append_piece_texts(text, piece);
    }
    tinyasr_file_finish(file);
    const char *piece;
    while ((piece = tinyasr_file_next(file)) != NULL) text = append_piece_texts(text, piece);
    printf("%s\n", text ? text : "");
    tinyasr_file_free(file);
    tinyasr_free(m);
    free(text);
    free(f);
    free(pcm);
    return 0;
}
