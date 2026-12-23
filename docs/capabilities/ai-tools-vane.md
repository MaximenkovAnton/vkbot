# ai-tools-vane — веб-поиск для LLM

- **id:** `ai-tools-vane`
- **Статус:** delivered

## Что делает

Даёт модели три инструмента на время генерации ответа: `search_web`, `search_academic`, `search_discussions`.
Каждый — `@Tool`-метод адаптера, который делегирует в `VaneSearchCommand`; команда выбирает источники,
режим оптимизации и подпись источников, вызывает Vane (`/api/search` после выбора chat- и
embedding-провайдеров через `/api/providers`) и форматирует ответ с нумерованными источниками. Ошибка поиска
не валит ответ бота: команда возвращает строку `Search failed: …`.

Вызывает инструменты сама модель; детерминированного пользовательского входа у возможности нет — она
работает внутри шага `ai-answer`.

## Точки входа

| Точка входа | Где в коде |
|---|---|
| `@Tool search_web` / `search_academic` / `search_discussions` | [`src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/VaneSearchToolAdapter.kt:10-32`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/VaneSearchToolAdapter.kt#L10-L32) |
| регистрация инструментов в AI-сервисе ответа | [`src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/answer/UserAnswerGenerator.kt:13-16`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/answer/UserAnswerGenerator.kt#L13-L16) |
| команда: источники, режим, формат ответа | [`src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/vane/VaneSearchCommand.kt:31-77`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/vane/VaneSearchCommand.kt#L31-L77) |
| выходной адаптер: выбор chat- и embedding-провайдеров, маппинг источников | [`src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/vane/VaneSearchOutputAdapter.kt:16-85`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/vane/VaneSearchOutputAdapter.kt#L16-L85) |
| REST-клиент Vane: `POST /api/search`, `GET /api/providers` | [`src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/vane/VaneSearchClient.kt:11-25`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/vane/VaneSearchClient.kt#L11-L25) |

Конфигурация: `VANE_URL` (`quarkus.rest-client.vane.url`), таймауты Vane в
[`src/app/src/main/resources/application.yml`](../../src/app/src/main/resources/application.yml).

## Данные

Данных не владеет: ничего не сохраняет, ответ поиска живёт в пределах одного вызова LLM.

## Journey

`journey-answer`, внутри шага `ai-answer`: модель может позвать инструмент, решая, нужен ли свежий факт.

## Общие данные и контракты

| Общее | Кто ещё использует | Владелец |
|---|---|---|
| слот инструментов `tools` в `@RegisterAiService` у `UserAnswerGenerator` | `ai-answer` | `ai-answer` |
| контракт `VaneSearchOutputPort` ([`src/ai/src/main/kotlin/com/simarel/vkbot/ai/port/output/vane/VaneSearchOutputPort.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/port/output/vane/VaneSearchOutputPort.kt)) | только этот шаг | `ai-tools-vane` |
| `VANE_URL` и таймауты клиента | конфигурация деплоя (ADR 2026-10-28-configuration-and-secrets) | `ai-tools-vane` |

## Зависит от

- Ни от одной возможности: внешний сервис Vane и REST-клиент.

## ADR

- ADR 2026-10-28-module-boundaries-and-layer-rules — `@Tool` живёт только на адаптере, команда не знает LangChain4j.
- ADR 2026-10-28-configuration-and-secrets — URL Vane — обязательная конфигурация (`VANE_URL`), без неё приложение не стартует.

## Acceptance criteria

- **AC-ai-tools-vane-1** — КОГДА выполняется поиск Vane, СИСТЕМА ДОЛЖНА отобразить инструмент в
  источники/режим/подпись: Web → `["web"]`/`speed`/`Sources`, Academic → `["academic"]`/`speed`/
  `Academic Sources`, Discussion → `["discussions"]`/`speed`/`Discussion Sources`; отформатировать
  нумерованные источники; при ошибке порта вернуть строку `Search failed: <message>`, не пробрасывая
  исключение. Test:
  [`src/ai/src/test/kotlin/com/simarel/vkbot/ai/command/vane/VaneSearchCommandImplTest.kt`](../../src/ai/src/test/kotlin/com/simarel/vkbot/ai/command/vane/VaneSearchCommandImplTest.kt).
- **AC-ai-tools-vane-2** — КОГДА выполняется `VaneSearchOutputAdapter`, СИСТЕМА ДОЛЖНА выбрать
  chat-модель первого провайдера, у которого есть chat-модель с ключом, не входящим в embedding-модели этого
  провайдера, и embedding-модель провайдера с chat- и embedding-моделями (если такого нет — первого
  провайдера с embedding-моделями); отправить поиск с их ключами, смапить `message` и `sources`
  (content/title/url); при отсутствии chat- или embedding-провайдера — бросить
  `VaneProviderNotConfiguredException` (`VkBotAppException`, статус `EXTERNAL_FAILURE`).
  Test: [`src/ai/src/test/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/vane/VaneSearchOutputAdapterTest.kt`](../../src/ai/src/test/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/vane/VaneSearchOutputAdapterTest.kt).
- **AC-ai-tools-vane-3** — КОГДА вызывается любой `@Tool`-метод, СИСТЕМА ДОЛЖНА делегировать в
  `VaneSearchCommand` с соответствующим типом запроса и вернуть его `result`. Test:
  [`src/ai/src/test/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/VaneSearchToolAdapterTest.kt`](../../src/ai/src/test/kotlin/com/simarel/vkbot/ai/adapter/output/ai/tool/VaneSearchToolAdapterTest.kt).

## Пробелы приёмки

- Выбор инструментов самой моделью не проверен: в `AiIntegrationTest` модель подменена WireMock-заглушкой,
  которая `@Tool`-методы не вызывает. Делегирование каждого `@Tool`-метода в команду проверено
  `VaneSearchToolAdapterTest`; регистрация класса в слоте `tools` `@RegisterAiService` у `UserAnswerGenerator` тестом не покрыта — её
  проверяет только сборка/старт приложения.
- Поведение, которого нет в AC, не тестировалось: форматирование пустого `message`, поля `history`/`stream`
  запроса клиента (адаптер их не заполняет) — названы пробелами, а не pass.
