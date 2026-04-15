# Плечом к плечу (TrainTogether)

Android-приложение + PHP backend для поиска площадок, создания сборов и совместных тренировок.

## Что внутри
- Android (Kotlin, Jetpack Compose, Yandex MapKit)
- Backend API (PHP + MySQL, JSON POST + Bearer token)
- Авторизация по email/password и Яндекс ID
- Карта площадок, сборы, профиль, друзья, отзывы

## Структура проекта
- `app/` — Android-приложение
- `api/` — backend API (PHP)
- `api/traintogether_backend_upgrade.sql` — SQL-миграция/расширение схемы
- `res/` — доп. ресурсы вёрстки

## Требования
- Android Studio (актуальная версия)
- JDK 17+ (в проекте используется JDK 21)
- SDK Android 36
- PHP 8.1+ (или XAMPP/OpenServer)
- MySQL/MariaDB

## Быстрый старт

### 1) Backend
1. Подними MySQL и создай БД `traintogether`.
2. Импортируй SQL (базовый дамп + апгрейд).
3. Настрой конфиги:
   - `api/config/database.php`
   - `api/config/oauth.php`
4. Проверь, что API доступен по адресу:
   - `http://<HOST>:<PORT>/api/`

Шаблоны:
- `api/config/database.example.php`
- `api/config/oauth.example.php`

### 2) Android
1. Открой проект в Android Studio.
2. Проверь API адрес в:
   - `app/src/main/java/com/example/myapplication/data/remote/BackendApi.kt`
3. Заполни OAuth-параметры в `gradle.properties`:
   - `YANDEX_OAUTH_CLIENT_ID`
   - `YANDEX_OAUTH_REDIRECT_URI`

Шаблон:
- `gradle.properties.example`

## Яндекс OAuth (обязательно)
В кабинете Яндекса должны совпадать:
- Package: `ru.katushka.traintogether`
- Redirect URI: `ru.katushka.traintogether://oauth`
- SHA-256 fingerprint: релизного сертификата

Важно: `client_id` в Android и `client_id` на backend должны быть одинаковыми.

## Сборка Android

### Debug
```powershell
.\gradlew.bat :app:assembleDebug
```

### Release (подписанный)
1. Создай `keystore.properties` в корне (шаблон ниже).
2. Убедись, что keystore-файл существует.
3. Собери:
```powershell
.\gradlew.bat :app:assembleRelease
```

Результат:
- `app/build/outputs/apk/release/app-release.apk`

Шаблон:
- `keystore.properties.example`

## Пример `keystore.properties`
```properties
storeFile=traintogether-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=traintogether
keyPassword=YOUR_KEY_PASSWORD
```

## Частые проблемы

### `OAuth token response is empty`
- backend не видит интернет/SSL к `oauth.yandex.ru`
- неверные `client_id/client_secret`
- `redirect_uri` не совпадает везде

### `redirect_uri не совпадает`
URI должен быть строго одинаков в:
- кабинете Яндекса
- `gradle.properties`
- `api/config/oauth.php`

## Безопасность
- Не коммить секреты и ключи подписи в публичный репозиторий.
- После публикации секретов обязательно перевыпусти/ротируй:
  - `YANDEX_CLIENT_SECRET`
  - keystore (при необходимости)

