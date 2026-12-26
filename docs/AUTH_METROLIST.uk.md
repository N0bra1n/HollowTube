# Авторизація YouTube у стилі Metrolist (WebView + InnerTube Cookies)

[English](AUTH_METROLIST.md) · **Українська**

На відміну від офіційного Google Cloud OAuth (`GOOGLE_WEB_CLIENT_ID`), підхід, популяризований **[Metrolist](https://github.com/mostafaalagamy/Metrolist)**, не потребує налаштування Google Cloud Console чи реєстрації SHA-1. Будь-який користувач може одразу увійти у свій власний Google/YouTube акаунт прямо в додатку.

## Як працює вхід

1. Користувач відкриває **Профіль** і натискає **Увійти через Google**.
2. Відкривається повноекранний [`LoginScreen.kt`](../app/src/main/java/com/nobrain/hollowtube/ui/screens/login/LoginScreen.kt) із вбудованим `WebView`, який завантажує офіційну сторінку входу Google для YouTube:
   ```text
   https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fm.youtube.com%2F
   ```
3. Користувач вводить логін, пароль і (за потреби) проходить 2FA безпосередньо на сторінці Google. Додаток **не бачить і не зберігає пароль**.
4. Після успішного редіректу на домен `youtube.com` `LoginScreen`:
   - зчитує cookies із `CookieManager.getInstance().getCookie(url)`;
   - перевіряє наявність `SAPISID` (або `__Secure-3PAPISID` / `__Secure-1PAPISID`);
   - через JavaScript читає з `window.ytcfg` значення `VISITOR_DATA` та `DATASYNC_ID`.
5. [`AuthRepository.kt`](../app/src/main/java/com/nobrain/hollowtube/data/auth/AuthRepository.kt):
   - формує [`YouTubeSession`](../app/src/main/java/com/nobrain/hollowtube/data/auth/AuthUser.kt);
   - робить запит до YouTube InnerTube `POST https://www.youtube.com/youtubei/v1/account/account_menu` із заголовком `Authorization: SAPISIDHASH <timestamp>_<sha1>`, щоб підтягнути ім'я, `@handle`, email і URL аватара;
   - зберігає сесію локально в `SharedPreferences`.
6. Після входу в круглому аватарі `FloatingTopBar` відображаються ініціали або аватар користувача, а на `ProfileScreen` — дані акаунта та кнопка **Вийти з акаунта**.

## Як працює вихід

При натисканні **Вийти з акаунта**:
- очищаються всі cookies через `CookieManager.getInstance().removeAllCookies(null)`;
- очищається `WebStorage.getInstance().deleteAllData()`;
- видаляється локально збережена сесія в `SharedPreferences`.

## Інтеграція з InnerTube

`YouTubeSession` містить метод `buildSapisidHashHeader()`, який генерує валідний заголовок `SAPISIDHASH` для авторизованих веб-запитів InnerTube (домашня стрічка, профілі, бібліотека, історія, реакції, плейлисти й підписки). Мобільні `/player`-запити навмисно залишаються анонімними з ротацією `visitorData`, щоб уникати конфлікту між браузерними cookies і мобільними клієнтами.
