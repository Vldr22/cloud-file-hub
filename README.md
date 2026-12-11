![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-brightgreen)
![Maven Wrapper](https://img.shields.io/badge/Maven%20Wrapper-3.9.6-blue)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-003153)
![Redis](https://img.shields.io/badge/Redis-7-7B001C)
![Kafka](https://img.shields.io/badge/Kafka-3.7-9400D3)
![Docker](https://img.shields.io/badge/Docker-Compose-0092CC)
![Yandex Object Storage](https://img.shields.io/badge/Yandex%20Object%20Storage-S3-orange)
![Nginx](https://img.shields.io/badge/Nginx-alpine-green)
![Swagger](https://img.shields.io/badge/Swagger-OpenAPI%203.0-85EA2D)
![ClamAV](https://img.shields.io/badge/ClamAV-1.5.2-EFEF34)
![Grafana Loki](https://img.shields.io/badge/Grafana%20Loki-3.7.0-EAB839)
![Grafana](https://img.shields.io/badge/Grafana-13.3.0-F46800)
![VPS](https://img.shields.io/badge/Deploy-VPS-47A248)
![CD](https://github.com/Vldr22/cloud-file-hub/actions/workflows/cd.yml/badge.svg?style=flat-square)
![CI](https://github.com/Vldr22/cloud-file-hub/actions/workflows/ci.yml/badge.svg?style=flat-square)

# CloudFileHub

Файловый хостинг на S3 с ролевым доступом. Загруженные файлы проверяются антивирусом в фоне и становятся доступны для скачивания после успешной проверки.

[![Открыть сайт проекта](https://img.shields.io/badge/%D0%9E%D1%82%D0%BA%D1%80%D1%8B%D1%82%D1%8C%20%D1%81%D0%B0%D0%B9%D1%82%20%D0%BF%D1%80%D0%BE%D0%B5%D0%BA%D1%82%D0%B0-0969DA?style=flat)](https://cloudfilehub.duckdns.org/api/v1/home)

## Возможности

| Возможность | Аноним | USER | ADMIN |
|-------------|:------:|:----:|:-----:|
| Просмотр списка и скачивание | + | + | + |
| Загрузка файлов | | 1 файл | пакетно |
| Удаление файлов | | свои | любые |
| Управление пользователями | | | + |
| Аудит-логи и статистика | | | + |
| Повторное сканирование файлов | | | + |

Ограничения: файлы до 30 МБ в разрешённых форматах, rate limiting на Nginx (`auth` 5r/min, `upload` 2r/s, `api` 10r/s).

## Архитектура

- **Асинхронное сканирование.** `s3-file-service` сохраняет файл в S3. `antivirus-service` получает событие через Kafka, проверяет файл с помощью ClamAV и публикует результат.
- **Восстановление при сбоях.** Метаданные файла и событие сохраняются в одной транзакции PostgreSQL. Transactional Outbox повторяет отправку в Kafka при сбое, а планировщик ставит зависшие файлы на повторную проверку.
- **Управление доступом.** JWT передаётся в `HttpOnly` cookie. Redis позволяет отозвать токен при выходе или блокировке пользователя.
- **Валидация файлов.** `FileValidator` проверяет размер каждого файла и сверяет MIME-тип, определённый Apache Tika, с расширением. `@ValidBatchSize` проверяет количество файлов в пачке.
- **Аудит через AOP.** Аспекты перехватывают операции с файлами и отправляют записи в журнал аудита асинхронно. `MDC` сохраняет контекст запроса при передаче в фоновый поток.

![Архитектура CloudFileHub](docs/images/architecture.svg)

## API

| Метод | Путь | Доступ | Описание |
|-------|------|--------|----------|
| `POST` | `/api/v1/auth/register` | Публичный | Регистрация пользователя с ролью `USER` |
| `POST` | `/api/v1/auth/login` | Публичный | Вход с выдачей JWT в cookie `HttpOnly` |
| `POST` | `/api/v1/auth/logout` | После входа | Отзыв токена и очистка cookie |
| `GET` | `/api/v1/users/me` | После входа | Имя, роль и статус загрузки текущего пользователя |
| `GET` | `/api/v1/users/me/files` | После входа | Свои файлы с любым статусом сканирования |
| `GET` | `/api/v1/home` | Публичный | Список файлов, прошедших проверку |
| `GET` | `/api/v1/files/{uniqueName}` | Публичный | Ответ `302` с временной ссылкой S3 для скачивания проверенного файла |
| `POST` | `/api/v1/files/upload` | После входа | Один файл в поле `file` формы `multipart/form-data`, до 30 МБ |
| `POST` | `/api/v1/files/multiple-upload` | `ADMIN` | До пяти файлов в полях `files` формы `multipart/form-data`, до 30 МБ каждый. Ответ содержит результат по каждому файлу |
| `DELETE` | `/api/v1/files/{uniqueName}` | После входа | Удаление своего файла. `ADMIN` может удалить любой файл |
| `GET`, `POST`, `PUT`, `DELETE` | `/api/v1/admin/**` | `ADMIN` | Управление пользователями и файлами, статистика, аудит и повторное сканирование |

Снимок спецификации API хранится в [docs/openapi.yaml](docs/openapi.yaml).

## Тестирование

Оба сервиса покрыты юнит-тестами на JUnit и Mockito и интеграционными тестами на Testcontainers.

- `s3-file-service` проверяет сценарии с PostgreSQL, Redis, Kafka и S3Mock.
- `antivirus-service` проверяет через реальный ClamAV два результата сканирования: `CLEAN` для обычного файла и `INFECTED` для тестовой сигнатуры EICAR.

Для локального запуска нужны JDK 21 и Docker.

```bash
./mvnw clean verify
```

Отчёты JaCoCo объединяют покрытие юнит- и интеграционных тестов каждого сервиса и обновляются после успешного `verify` в `main`.

[Отчёт s3-file-service](https://vldr22.github.io/cloud-file-hub/s3-file-service/index.html) · [Отчёт antivirus-service](https://vldr22.github.io/cloud-file-hub/antivirus-service/index.html)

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
- [ ] Веб-интерфейс для загрузки и просмотра файлов
- [ ] Email-уведомления о результатах сканирования
- [ ] Полнотекстовый поиск (Elasticsearch)

