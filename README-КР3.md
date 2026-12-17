# Шиномонтаж — КР №3

**Spring Boot 3.5.5 · Java 21 · PostgreSQL 17 · Flyway · JWT · React 19 · Vite 8 · Docker Compose**

Это расширение исходного проекта, а не отдельная система. Существующая миграция `V1__initial_schema.sql` сохранена без изменений; `V2__kr3_features.sql` добавляет новые поля и таблицы.

## Что реализовано

- Три уровня доступа: `VIEWER` (просмотр), `USER` (редактирование), `ADMIN` (администрирование). Новая публичная регистрация выдаёт `VIEWER`.
- JWT access на 15 минут, refresh на 7 дней, серверная ротация/отзыв, BCrypt, блокировка аккаунта на 15 минут после 5 неверных попыток входа, смена пароля, временные пароли и обязательная смена после сброса.
- CRUD заказов, UUID, внешний код, клиент, цена, статус, приоритет, расчётная срочность, теги, `@Version`, архивирование, восстановление и окончательное удаление администратором.
- Поиск и фильтры по тексту, марке, клиенту, статусу, цене, архиву, приоритету, срочности и тегам; пагинация и безопасная сортировка.
- Справочник клиентов: просмотр, добавление, редактирование, включение/отключение (изменения доступны администратору).
- Заметки к заказу: автор, время, закрепление, создание, изменение и удаление (автором или администратором).
- Массовые операции над UUID с отдельным результатом каждой операции.
- CSV экспорт по фильтрам, импорт `CREATE_ONLY`/`UPSERT`, предварительная проверка и отдельное применение.
- Аналитика по статусам, клиентам, срочности; средний чек и выручка по завершённым заказам.
- Администрирование пользователей, временные пароли, журнал аудита с `X-Request-ID`, единый JSON-формат ошибок, Swagger, healthcheck, тесты.
- React-интерфейс с авторизацией, заказами, клиентами, заметками, CSV, аналитикой, пользователями и аудитом.

## Важно перед установкой

**Не удаляйте Docker-том** и не запускайте `docker compose down -v`. Прежняя Docker-база остаётся, Flyway автоматически применяет V2.

Сначала сохраните резервную копию существующей Docker-базы (в терминале Mac):

```bash
cd ~/Desktop/Шиномонтаж/shinomontazh/backend
mkdir -p ../backups
docker compose --env-file .env.docker exec -T db \
  sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' \
  > ../backups/shinomontazh_docker_before_v2.dump
ls -lh ../backups/shinomontazh_docker_before_v2.dump
```

## Установка файлов

Распакуйте `shinomontazh-kr3-complete.zip` в **корень** уже существующего проекта `~/Desktop/Шиномонтаж/shinomontazh`:

```bash
unzip -o ~/Downloads/shinomontazh-kr3-complete.zip \
  -d ~/Desktop/Шиномонтаж/shinomontazh
```

Существующие `.env.local` и `.env.docker` не входят в архив и не перезаписываются.

## Начальный администратор

Если в Docker-базе ещё нет ADMIN, выполните один раз:

```bash
cd ~/Desktop/Шиномонтаж/shinomontazh/backend
python3 scripts/setup_admin.py
```

Скрипт добавляет `BOOTSTRAP_ADMIN_EMAIL` и случайный `BOOTSTRAP_ADMIN_PASSWORD` в существующий `.env.docker`, не меняя настройки базы и JWT. Запомните выведенный временный пароль. Если в базе уже есть ADMIN, bootstrap не создаёт второго.

## Запуск всего проекта одной командой

```bash
cd ~/Desktop/Шиномонтаж/shinomontazh/backend
docker compose --env-file .env.docker up -d --build
docker compose --env-file .env.docker ps
```

Адреса:

- **Веб-интерфейс:** http://localhost:8083
- **Backend:** http://localhost:8082
- **Swagger:** http://localhost:8082/swagger-ui/index.html
- **Health:** http://localhost:8082/actuator/health
- **PostgreSQL:** localhost:5433 (доступ только с Mac)

Проверка миграций:

```bash
docker compose --env-file .env.docker exec -T db \
  sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "SELECT version, description, type, success FROM flyway_schema_history ORDER BY installed_rank;"'
```

Должны присутствовать V1 (тип SQL или BASELINE в зависимости от истории базы) и V2 (тип SQL), `success = t`.

## Первый вход

1. Откройте http://localhost:8083.
2. Войдите под bootstrap-администратором. Если в базе уже есть ADMIN, используйте существующие данные этого администратора.
3. При временном пароле обязательно смените его; затем войдите снова.
4. В разделе «Клиенты» создайте клиента.
5. В разделе «Заказы» создайте заказ, измените статус, добавьте заметку и теги.
6. В «Пользователи» создайте сотрудника с ролью USER или наблюдателя с ролью VIEWER.
7. Проверьте архив/восстановление, CSV, аналитику и аудит.

## Локальная разработка React

Если не хотите пересобирать Docker при каждом изменении интерфейса:

```bash
cd ~/Desktop/Шиномонтаж/shinomontazh/frontend
npm install
npm run dev
```

Vite работает на http://localhost:5173 и проксирует `/api` к Docker backend на 8082.

## Maven-тесты

```bash
cd ~/Desktop/Шиномонтаж/shinomontazh/backend
mvn test
```

Тесты используют H2, а не вашу PostgreSQL, и проверяют загрузку Spring Context, вычисляемую срочность, фильтрацию, валидацию и политику паролей.

## REST API (основное)

- `POST /api/auth/register`, `/login`, `/refresh`, `/logout`; `GET /api/auth/me`; `PUT /api/auth/password`.
- `GET /api/orders/search`, `/api/orders`, `/api/orders/uuid/{uuid}`; `POST /api/orders`; `PUT /api/orders/{id}`.
- `DELETE /api/orders/uuid/{uuid}` (архив), `POST /api/orders/uuid/{uuid}/restore`, `DELETE /api/orders/uuid/{uuid}/permanent` (ADMIN).
- `POST /api/orders/bulk`; `GET /api/orders/uuid/{uuid}/notes`; `POST/PUT/DELETE` для заметок.
- `GET/POST /api/clients`, `GET/PUT /api/clients/{id}`, `PATCH /api/clients/{id}/active`.
- `GET /api/orders/export`; `POST /api/orders/import/preview`, `/api/orders/import/apply` (multipart, поле `file`).
- `GET /api/analytics/summary`.
- `GET/POST /api/admin/users`, `GET /api/admin/users/page`, `PATCH /api/admin/users/{id}/role`, `/enabled`, `POST /api/admin/users/{id}/reset-password`, `PUT /api/admin/users/{id}`.
- `GET /api/admin/audit` (фильтры actor, eventType, page, size, sortBy, direction).

### Пример CSV

```csv
orderCode,carBrand,carNumber,serviceType,status,price,clientId,priority,tags
ORD-DEMO-001,Audi,A123AA777,Шиномонтаж,NEW,2200.00,1,true,срочно|постоянный
```

Указанный `clientId` должен существовать и быть активным.

## Секреты и данные

`.env.local` и `.env.docker` не входят в ZIP. Не добавляйте их в Git. Не передавайте временные пароли и JWT в отчёте. Для продакшена refresh-токены лучше хранить в HttpOnly cookie; учебный React использует sessionStorage. Окончательное удаление заказов доступно только ADMIN.

## Что проверить после установки

Поскольку сборка Spring Boot/Docker в среде подготовки архива недоступна, **не считайте работу полностью проверенной до `docker compose ... up -d --build` и `mvn test` на Mac**. Синтаксис Java и JSX проверен статически. Если появится ошибка компиляции, пришлите последние 50–100 строк лога сборки.
