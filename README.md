# URL Shortener

Консольное приложение для сокращения ссылок на Java 17.
Для сборки используется Maven, для тестирования — JUnit 5.

## Pipeline

- `build-and-test` — сборка проекта, запуск тестов, кэширование зависимостей и сохранение JAR-файла.
- `build-and-push` — многоэтапная сборка Docker-образа, тегирование и публикация в GitHub Container Registry.

Pipeline запускается при push и pull request. Публикация образа выполняется после успешной сборки и только при push в main.

## Запуск приложения

Скачивание образа:

```bash
docker pull ghcr.io/heklyn/pipeline-hw-2:1.0.0
```

Запуск контейнера:

```bash
docker run -it ghcr.io/heklyn/pipeline-hw-2:1.0.0
```
