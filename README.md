# Пися Гигарь

Личный форк [Гига Писаря для Android](https://github.com/moznoazachem/giga-pisar-android) (MIT). Приложение ставится рядом с оригиналом: другой идентификатор `ru.pisyagigar`. Самообновление оригинала отключено.

Распознавание по умолчанию — GigaAM v4. В настройках можно выбрать TinyASR (модель en-ru-uk). Если TinyASR не загрузилась, диктовка идёт через GigaAM. Словарь замен и обычная обработка текста применяются к обеим моделям.

Интерфейс на русском. Целевой телефон: Samsung Galaxy Z Fold 7, arm64.

## Сборка

Нужны JDK 17+, Android SDK 36, NDK 27, Rust с целью `aarch64-linux-android`.

```bash
./gradlew assembleGithubRelease
```

Подпись задаётся переменными `GIGA_PISAR_RELEASE_STORE_FILE`, `GIGA_PISAR_RELEASE_STORE_PASSWORD`, `GIGA_PISAR_RELEASE_KEY_ALIAS`, `GIGA_PISAR_RELEASE_KEY_PASSWORD`. Ключ в репозиторий не кладётся: для обновления поверх уже установленной сборки нужен тот же ключ.

Лицензии: MIT (этот форк и исходный Писарь) и Apache-2.0 (TinyASR). См. LICENSE, NOTICE и third_party/tinyasr/LICENSE.
