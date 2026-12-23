# HollowTube

Кастомний клієнт YouTube для Android на **Jetpack Compose** і **Material 3 Expressive**.

## Можливості

- Головна стрічка рекомендацій, Shorts, пошук із фільтрами та історією запитів, бібліотека й сторінки каналів на базі YouTube InnerTube.
- Вхід через Google у WebView, перемикання YouTube-профілів і персоналізовані запити після входу.
- Відеоплеєр на Media3/ExoPlayer із керуванням відтворенням, аудіо- та відеодоріжками, субтитрами, розділами, коментарями, реакціями й режимом «картинка в картинці».
- Плаваючі панелі навігації з edge-to-edge інтерфейсом, теми системи/світла/темна та динамічні кольори на Android 12+.
- Екран сповіщень і завантаження наразі є заглушками.

## Вимоги

- Android Studio з Android Gradle Plugin `9.5.3`
- JDK 17 або новіший
- Android SDK 37 (`compileSdk` і `targetSdk`)
- Android 8.0 або новіший (`minSdk` 26)

## Технології

- Kotlin `2.2.10`, Gradle `9.6.0`
- Jetpack Compose (BOM `2026.02.01`) і Material 3 `1.5.0`
- Navigation Compose `2.10.2`
- AndroidX Media3 `1.6.1`, Coil `2.7.0`, Haze `1.7.1`

## Збірка

Відкрийте проєкт в Android Studio та дочекайтеся завершення Gradle Sync або виконайте:

```bash
./gradlew :app:assembleDebug
```

## Документація

- [Архітектура та дизайн-система](docs/ARCHITECTURE.md)
- [Авторизація YouTube](docs/AUTH_METROLIST.md)
