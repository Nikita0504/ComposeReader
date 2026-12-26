# Публикация ComposeReader

## Первая альфа через GitHub и JitPack

1. Создайте пустой публичный GitHub-репозиторий и отправьте в него ветку `main`. Workflow **Build and verify ComposeReader** запустит тесты, соберёт APK сэмпла и проверит содержимое Maven-артефактов. APK появится в артефактах запуска.
2. Запросите сборку по SHA коммита на [JitPack](https://jitpack.io/). Первый запрос может занять время. В отдельном Android-проекте подключите нужные модули по этому SHA и проверьте, что парсеры и UI подтягивают `core-model` той же версии. Используйте [инструкцию подключения](README.md#подключение-через-jitpack).
3. После проверки создайте и отправьте тег, например `v0.1.0-alpha01`. CI соберёт тот же коммит и приложит APK к черновику GitHub Release. Проверьте подключение по тегу на JitPack и опубликуйте черновик, когда он готов.

JitPack собирает исходники из Git через [jitpack.yml](../jitpack.yml). Скрипт использует JDK 25, Android SDK 37 и `publishToMavenLocal`. Он передаёт Maven-группу `com.github.<владелец>.<репозиторий>` и версию запрошенного тега или коммита во все модули. Для публичного проекта отдельный токен публикации JitPack не нужен. Если сборка по тегу ещё не появилась, запросите её на JitPack или используйте соответствующую зависимость из тестового проекта.

Текст Apache 2.0 включается в публикуемые JAR и архивы исходников под `META-INF/composereader/<модуль>/LICENSE`, а в release AAR — как `assets/composereader/LICENSE`. GitHub Actions проверяет эти пути, координаты зависимости от `core-model` и экспорт Compose BOM.

## Локальная публикация

Из корня проекта соберите артефакты и опубликуйте их в локальный Maven-репозиторий.

```shell
./gradlew publishToMavenLocal
```

В `~/.m2/repository/com/dev/composereader/` появятся `core-model`, `txt`, `fb2` и `compose` с исходниками. Группа и версия по умолчанию заданы в [gradle.properties](../gradle.properties). Параметр `-Pversion=1.0.0` переопределяет версию для запуска.

- `composereader.jvm.library` публикует Java-компонент Kotlin/JVM-модуля.
- `composereader.android.library` публикует Android-вариант `release`.
- Общие параметры POM, репозиторий и подпись настраиваются в [Publishing.kt](../build-logic/convention/src/main/kotlin/com/dev/composereader/Publishing.kt).

## Удалённый репозиторий

Задайте URL через Gradle property `publishRepositoryUrl` или переменную `PUBLISH_REPOSITORY_URL`. Для аутентификации используйте `publishUsername` и `publishPassword` либо `PUBLISH_USERNAME` и `PUBLISH_PASSWORD`. Параметр `publishRepositoryName` задаёт имя репозитория. По умолчанию используется `remote`.

Чтобы подписать артефакты, передайте приватный PGP-ключ в формате ASCII armor через `signingKey` или `SIGNING_KEY`. Пароль ключа передаётся через `signingPassword` или `SIGNING_PASSWORD`. Локальная публикация работает без подписи, если ключ не задан.

С настроенным URL команда `./gradlew publish` отправляет артефакты в указанный репозиторий.

[К руководству по интеграции](README.md)
