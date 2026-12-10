![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-brightgreen)
![Maven](https://img.shields.io/badge/Maven-4.0.0-blue)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-003153)
![Redis](https://img.shields.io/badge/Redis-7-7B001C)
![Kafka](https://img.shields.io/badge/Kafka-3.7-9400D3)
![Docker](https://img.shields.io/badge/Docker-Compose-0092CC)
![AWS S3](https://img.shields.io/badge/AWS%20S3-Yandex-orange)
![Nginx](https://img.shields.io/badge/Nginx-alpine-green)
![Swagger](https://img.shields.io/badge/Swagger-OpenAPI%203.0-85EA2D)
![ClamAV](https://img.shields.io/badge/ClamAV-antivirus-EFEF34)
![VPS](https://img.shields.io/badge/Deploy-VPS-47A248)
![CD](https://github.com/Vldr22/cloud-file-hub/actions/workflows/cd.yml/badge.svg?style=flat-square)
![CI](https://github.com/Vldr22/cloud-file-hub/actions/workflows/ci.yml/badge.svg?style=flat-square)

# CloudFileHub

Файловый хостинг на S3 с JWT-аутентификацией, ролевой моделью и асинхронным антивирусным сканированием.

## Архитектура

* **Слои** - в `s3-file-service` цепочка `Controller -> Facade -> Service -> Repository`: контроллеры без бизнес-логики, фасад координирует сервисы и собирает ответ.
* **Асинхронное сканирование** - загрузка не ждёт антивирус: событие уходит в Kafka, `antivirus-service` забирает файл из S3, прогоняет через ClamAV и возвращает вердикт отдельным топиком.
* **Transactional Outbox** - события пишутся в БД, доставляются в Kafka планировщиком с retry и exponential backoff, поэтому недоступность брокера не теряет событий.
* **Стратегии вместо ветвлений** - обработка ошибок пакетной загрузки вынесена в `ErrorResponseStrategy`, новый тип ошибки добавляется новой реализацией без правки существующего кода.
* **Валидация аннотациями** - правила вынесены в собственные ограничения (`@ValidFile`, `@ValidBatchSize`) вместо цепочек проверок в сервисах.
* **Мгновенный отзыв токенов** - JWT в HttpOnly cookie плюс whitelist в Redis: выход и блокировка пользователя действуют сразу, не дожидаясь истечения срока.
* **Аудит через AOP** - бизнес-код не знает о журналировании, записи пишутся асинхронно с прокидыванием MDC в фоновый поток.

![Архитектура CloudFileHub](docs/images/architecture.svg)

## Возможности

| Возможность | Аноним | USER | ADMIN |
|-------------|:------:|:----:|:-----:|
| Просмотр списка и скачивание | + | + | + |
| Загрузка файлов | | 1 файл | пакетно |
| Удаление файлов | | свои | любые |
| Управление пользователями | | | + |
| Аудит-логи и статистика | | | + |
| Повторное сканирование и DLT | | | + |

Ограничения: файл до 30MB, тип проверяется по сигнатуре содержимого, rate limiting на Nginx (`auth` 5r/min, `upload` 2r/s, `api` 10r/s).

**Доступ:**
- API: https://cloudfilehub.duckdns.org/api/v1/home

## API

| Метод | Путь | Описание |
|-------|------|---------|
| `POST` | `/api/v1/auth/register` | регистрация, роль USER |
| `POST` | `/api/v1/auth/login` | вход, JWT в HttpOnly cookie |
| `POST` | `/api/v1/auth/logout` | выход с отзывом токена из whitelist |
| `GET` | `/api/v1/users/me` | текущий пользователь: имя, роль, статус загрузки |
| `GET` | `/api/v1/users/me/files` | свои файлы с любым статусом антивирусной проверки |
| `GET` | `/api/v1/home` | публичный список проверенных файлов |
| `GET` | `/api/v1/files/{uniqueName}` | скачивание файла без аутентификации |
| `POST` | `/api/v1/files/upload` | загрузка файла |
| `POST` | `/api/v1/files/multiple-upload` | пакетная загрузка, только ADMIN |
| `DELETE` | `/api/v1/files/{uniqueName}` | удаление своего файла, ADMIN удаляет любой |
| `*` | `/api/v1/admin/**` | пользователи, аудит-логи, статистика файлов, повторное сканирование и DLT |

Снимок спецификации API хранится в [docs/openapi.yaml](docs/openapi.yaml).

## Тестирование

Модули `s3-file-service` и `antivirus-service` содержат юнит-тесты на JUnit и Mockito, а также интеграционные тесты на Testcontainers. Maven Surefire запускает юнит-тесты, Maven Failsafe - интеграционные. Тесты `s3-file-service` используют PostgreSQL, Redis, Kafka и S3Mock. Тесты `antivirus-service` проверяют сканирование обычного файла и сигнатуры EICAR через ClamAV.

Для локального прогона нужны JDK 21 и запущенный Docker.

```bash
./mvnw clean verify
```

JaCoCo объединяет покрытие юнит- и интеграционных тестов в отдельный отчёт для каждого модуля.

| Модуль | Локальный отчёт | GitHub Pages |
|---|---|---|
| `s3-file-service` | `s3-file-service/target/site/jacoco/index.html` | [Отчёт s3-file-service](https://vldr22.github.io/cloud-file-hub/s3-file-service/index.html) |
| `antivirus-service` | `antivirus-service/target/site/jacoco/index.html` | [Отчёт antivirus-service](https://vldr22.github.io/cloud-file-hub/antivirus-service/index.html) |

Оба отчёта доступны в артефакте `jacoco-reports` на странице успешного прогона [GitHub Actions](https://github.com/Vldr22/cloud-file-hub/actions). Ссылки на GitHub Pages заработают после первой успешной публикации. Отчёты обновляются после успешного `verify` при пуше в `main`.

## Быстрый старт
```bash
git clone https://github.com/Vldr22/cloud-file-hub.git
cd cloud-file-hub
cp .env.example .env # заполнить переменные окружения
docker compose -f docker-compose.dev.yml up -d --build
```

## Roadmap

- [x] Unit и integration тесты
- [x] Деплой на VPS
- [x] CI/CD (GitHub Actions)
- [x] Outbox pattern — гарантированная доставка событий в Kafka
- [x] Presigned URL для скачивания файлов напрямую из S3
- [ ] Вынести аутентификацию и авторизацию в отдельный сервис
- [ ] Фронтенд через AI
- [ ] Email-уведомления о результатах сканирования
- [ ] Полнотекстовый поиск (Elasticsearch)

