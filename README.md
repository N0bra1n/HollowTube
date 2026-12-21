# HollowTube

Кастомний клієнт YouTube для Android, побудований на **Jetpack Compose** та дизайн-системі **Material Design 3 Expressive**.

## Основні особливості (поточний етап)

- **Material 3 Expressive тема** (`MaterialExpressiveTheme` + `MotionScheme.expressive()`) з темною та світлою палітрами та підтримкою опціональних динамічних кольорів (Android 12+).
- **Edge-to-Edge інтерфейс**: контент прокручується під плаваючими панелями навігації.
- **Плаваюча верхня панель (`FloatingTopBar`)**:
  - Пілюля із заголовком поточного екрану (напр. *Головна*).
  - Окремі круглі кнопки: **Сповіщення**, **Пошук**, **Профіль**.
- **Плаваюча нижня панель (`FloatingBottomBar`)**:
  - Основна пілюля з вкладками: **Головна**, **Shorts**, **Бібліотека** (активна вкладка розгортається з іконкою та підписом з експресивною spring-анімацією).
  - Окрема кругла кнопка: **Завантажити відео** (`+`).
- **Навігація** на базі `androidx.navigation:navigation-compose` з каркасними екранами для всіх основних розділів.

## Вимоги

- Android Studio (актуальна версія з підтримкою AGP 9.5+)
- JDK 11+
- `minSdk`: 26 (Android 8.0)
- `compileSdk` / `targetSdk`: 37

## Стек технологій

- Kotlin `2.2.10`
- Jetpack Compose (BOM `2026.02.01`)
- Material 3 Expressive (`androidx.compose.material3:material3:1.5.0`)
- Material Icons Extended (`1.7.8`)
- Navigation Compose (`2.10.2`)

## Запуск проєкту

1. Відкрийте папку проєкту в Android Studio.
2. Дочекайтесь завершення Gradle Sync.
3. Запустіть конфігурацію `app` на емуляторі або фізичному пристрої:
   ```bash
   ./gradlew :app:assembleDebug
   ```

## Документація

- [Архітектура та дизайн-система](docs/ARCHITECTURE.md)
