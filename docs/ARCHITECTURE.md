# Архітектура HollowTube

Цей документ описує початкову структуру проєкту, навігацію та налаштування дизайн-системи **Material Design 3 Expressive**.

## Структура пакетів

```text
app/src/main/java/com/nobrain/hollowtube/
├── MainActivity.kt                  # Точка входу Activity, enableEdgeToEdge()
├── HollowTubeApp.kt                 # Кореневий Composable із плаваючими панелями та NavHost
└── ui/
    ├── theme/
    │   ├── Color.kt                 # Токени темної та світлої палітр
    │   ├── Shape.kt                 # Експресивні скруглені форми
    │   ├── Type.kt                  # Типографіка
    │   └── Theme.kt                 # HollowTubeTheme (MaterialExpressiveTheme)
    ├── navigation/
    │   ├── HollowTubeDestination.kt # Маршрути (sealed class) та вкладки нижньої панелі
    │   └── HollowTubeNavHost.kt     # Навігаційний граф додатку
    ├── components/
    │   ├── FloatingTopBar.kt        # Плаваюча верхня панель (заголовок + 3 круглі кнопки)
    │   ├── FloatingBottomBar.kt     # Плаваюча нижня панель (пілюля вкладок + кнопка +)
    │   └── PlaceholderScreen.kt     # Спільний каркасний компонент для екранів-заглушок
    └── screens/
        ├── home/HomeScreen.kt
        ├── shorts/ShortsScreen.kt
        ├── library/LibraryScreen.kt
        ├── upload/UploadScreen.kt
        ├── notifications/NotificationsScreen.kt
        ├── search/SearchScreen.kt
        └── profile/ProfileScreen.kt
```

## Дизайн-система: Material 3 Expressive

- **Тема:** `HollowTubeTheme` використовує `MaterialExpressiveTheme` з `MotionScheme.expressive()`.
- **Кольори:** за замовчуванням увімкнена нейтральна темна/світла палітра (`dynamicColor = false`), щоб плаваючі пілюлі (`surfaceContainerHigh`) та активний індикатор (`secondaryContainer`) відповідали задуманому контрастному вигляду. Динамічні кольори Android 12+ можна увімкнути через параметр `dynamicColor = true`.
- **Анімації:**
  - `AnimatedContent` для плавної зміни заголовка у `FloatingTopBar`.
  - `animateContentSize` + `AnimatedVisibility` з `MaterialTheme.motionScheme.fastSpatialSpec()` / `defaultSpatialSpec()` для експресивного розкриття активної вкладки у `FloatingBottomBar`.
  - `animateColorAsState` з `MaterialTheme.motionScheme.defaultEffectsSpec()` для переходів кольору кнопок і вкладок.

## Схема навігації

```mermaid
flowchart TD
    App["HollowTubeApp"] --> TopBar["FloatingTopBar"]
    App --> NavHost["HollowTubeNavHost"]
    App --> BottomBar["FloatingBottomBar"]

    TopBar --> Notifications["notifications"]
    TopBar --> Search["search"]
    TopBar --> Profile["profile"]

    BottomBar --> Home["home (Головна)"]
    BottomBar --> Shorts["shorts (Shorts)"]
    BottomBar --> Library["library (Бібліотека)"]
    BottomBar --> Upload["upload (Завантажити відео)"]
```

Усі переходи між верхніми розділами виконуються з `launchSingleTop = true`, `saveState = true` та `restoreState = true` для збереження стану прокрутки та уникнення дублікатів у back stack.

## Edge-to-Edge та відступи

`HollowTubeApp` розміщує `FloatingTopBar` та `FloatingBottomBar` поверх `HollowTubeNavHost` всередині `Box`.
Висота системних панелей (`WindowInsets.statusBars` та `WindowInsets.navigationBars`) додається до висоти плаваючих панелей і передається у кожен екран як `contentPadding: PaddingValues`, завдяки чому списки прокручуються безперервно під панелями, але перший і останній елементи не перекриваються ними.

## Подальший розвиток (Roadmap)

- Реалізація стрічки відео та плеєра на `HomeScreen`.
- Вертикальний `HorizontalPager` / `VerticalPager` для `ShortsScreen`.
- Пошукова строка з історією та фільтрами на `SearchScreen`.
- Мережевий шар, кешування та ViewModel/StateFlow (DI, репозиторії).
- Налаштування профілю, перемикання теми та динамічних кольорів.
