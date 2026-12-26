# Metrolist-Style YouTube Authentication (WebView + InnerTube Cookies)

**English** · [Українська](AUTH_METROLIST.uk.md)

Unlike official Google Cloud OAuth (`GOOGLE_WEB_CLIENT_ID`), the approach popularized by **[Metrolist](https://github.com/mostafaalagamy/Metrolist)** does not require Google Cloud Console setup or SHA-1 registration. Users can sign in directly to their Google/YouTube account inside the app.

## Sign-In Flow

1. The user opens **Profile** and taps **Sign in with Google**.
2. The full-screen [`LoginScreen.kt`](../app/src/main/java/com/nobrain/hollowtube/ui/screens/login/LoginScreen.kt) opens an embedded `WebView` loading Google's official YouTube sign-in page:
   ```text
   https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fm.youtube.com%2F
   ```
3. The user enters credentials and completes 2FA (if enabled) directly on Google's page. The app **never sees or stores the password**.
4. After redirecting to `youtube.com`, `LoginScreen`:
   - reads cookies from `CookieManager.getInstance().getCookie(url)`;
   - checks for `SAPISID` (or `__Secure-3PAPISID` / `__Secure-1PAPISID`);
   - reads `VISITOR_DATA` and `DATASYNC_ID` from `window.ytcfg` via JavaScript.
5. [`AuthRepository.kt`](../app/src/main/java/com/nobrain/hollowtube/data/auth/AuthRepository.kt):
   - constructs a [`YouTubeSession`](../app/src/main/java/com/nobrain/hollowtube/data/auth/AuthUser.kt);
   - queries YouTube InnerTube `POST https://www.youtube.com/youtubei/v1/account/account_menu` with an `Authorization: SAPISIDHASH <timestamp>_<sha1>` header to retrieve name, `@handle`, email, and avatar URL;
   - persists the session locally in `SharedPreferences`.
6. After sign-in, the user's initials or avatar appear in `FloatingTopBar`, and account details plus a **Sign out** button appear on `ProfileScreen`.

## Sign-Out Flow

When signing out:
- all cookies are cleared via `CookieManager.getInstance().removeAllCookies(null)`;
- WebView storage is cleared via `WebStorage.getInstance().deleteAllData()`;
- the locally saved session is deleted from `SharedPreferences`.

## InnerTube Integration

`YouTubeSession` provides `buildSapisidHashHeader()` to generate valid `SAPISIDHASH` headers for authenticated web-style InnerTube requests (home feed, profiles, library, history, reactions, playlists, and subscriptions). Mobile `/player` requests intentionally remain unauthenticated with rotated `visitorData` to avoid cookie/client mismatches.
