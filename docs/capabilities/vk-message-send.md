# vk-message-send — отправка сообщения в VK API

- **id:** `vk-message-send`
- **Статус:** delivered

## Что делает

Доставляет готовый текст в чат VK: `peer_id`, текст, опциональный forward-блок и `random_id`. Forward
формируется детерминированно: если он не задан явно и чат не личный — это reply на исходное сообщение;
`random_id` — id записи inbox исходного сообщения, приведённый к положительному int32 (`RandomId.ofInbox`),
поэтому повторная отправка того же ответа даёт тот же id. Для synthetic-сообщений (саммари) и старых
событий без inbox id — прежний детерминированный SHA-256 от текста и peer_id.

Веток две: ответ/саммари с forward-блоком (`MessageSendUsecase`) и плоская отправка без forward
(`PlainMessageSendUsecase`, `forwardedMessages = null`); плоский `random_id` — SHA-256 от текста и peer_id
(`RandomId.of(peerId, messageText)`). Плоскую ветку использует `daily-greetings`.

`disable_mentions` передаётся в `messages.send` параметром запроса: ответы и сводки сохраняют прежнее
`1` (уведомления об упоминаниях в них выключены), а плоская ветка поздравлений передаёт `0`, чтобы
упоминание именинника в тексте сработало как уведомление (ADR 2026-12-23-birthday-greeting-mentions).
Параметр больше не задан общей `@ClientQueryParam`, поэтому `users.get` и `groups.getById` его не получают.

Отправку используют продуктовые ветки: ответ на сообщение (`ai-answer`), спам-уведомление и справка
(`answer-decision`), сводка «что нового» (`chat-news-digest`), доставка саммари (`conversation-summary`) и
поздравления (`daily-greetings`), поэтому это отдельная возможность, а не часть генерации ответа.

Ошибка VK (`response.error != null`) превращается в `VkException`; событие не подтверждается, и
`event-dispatch` отправляет его по retry-лестнице.

## Точки входа

| Точка входа | Где в коде |
|---|---|
| `ANSWER_MESSAGE` из `all-events-queue` | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/input/event/SendMessageEventProcessor.kt:12-22`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/input/event/SendMessageEventProcessor.kt#L12-L22) |
| use case: peer_id, forward, random_id | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/usecase/message/MessageSendUsecase.kt:14-39`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/usecase/message/MessageSendUsecase.kt#L14-L39) |
| входной контракт для обоих потребителей | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/port/input/vk/VkSendMessageInputPort.kt:9-16`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/port/input/vk/VkSendMessageInputPort.kt#L9-L16) |
| команда отправки | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/command/sendVkMessage/SendVkMessageCommandImpl.kt:8-20`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/command/sendVkMessage/SendVkMessageCommandImpl.kt#L8-L20) |
| выходной порт и HTTP-адаптер к VK | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/port/output/vk/VkSendMessageOutputPort.kt:10-17`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/port/output/vk/VkSendMessageOutputPort.kt#L10-L17), [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkSendMessageOutputAdapter.kt:18-29`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkSendMessageOutputAdapter.kt#L18-L29) |
| REST-клиент VK: `POST /messages.send`, включая `disable_mentions` | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkClient.kt:16-26`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkClient.kt#L16-L26) |
| формат forward-блока | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/domain/ForwardedMessages.kt:5-15`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/domain/ForwardedMessages.kt#L5-L15) |
| плоская отправка без forward (потребитель `daily-greetings`) | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/usecase/message/PlainMessageSendUsecase.kt`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/usecase/message/PlainMessageSendUsecase.kt) |
| входной порт плоской отправки | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/port/input/vk/VkSendPlainMessageInputPort.kt`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/port/input/vk/VkSendPlainMessageInputPort.kt) |
| in-process адаптер `SendGreetingMessagePort` | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/input/inprocess/SendGreetingMessageInProcessAdapter.kt`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/input/inprocess/SendGreetingMessageInProcessAdapter.kt) |
| `random_id`: inbox id → положительный int32, иначе SHA-256 от текста и peer_id | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/domain/RandomId.kt:20-24`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/domain/RandomId.kt#L20-L24) |
| ошибка VK | [`src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/exception/VkException.kt:6-8`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/exception/VkException.kt#L6-L8) |

Конфигурация: `vk.api.token`, `vk.api.version`, `quarkus.rest-client.vk.*` в
[`src/app/src/main/resources/application.yml`](../../src/app/src/main/resources/application.yml).

## Данные

Персистентных данных не владеет. Владеет двумя контрактами: формой forward-блока `ForwardedMessages` и
правилом `random_id`: inbox id → положительный int32, иначе SHA-256 от текста и peer_id.

## Journey

- `journey-answer`, шаг 5: отправка ответа на сообщение.
- `journey-summary`, последний шаг: отправка итога обсуждения с forward-блоком на диапазон сообщений.
- `journey-greetings`, последний шаг: плоская отправка поздравления без forward-блока.
- `journey-news-digest`, последний шаг: отправка сводки «что нового» с forward-блоком исходного вопроса.

## Общие данные и контракты

| Общее | Кто ещё использует | Владелец |
|---|---|---|
| `VkSendMessageInputPort` | `ai-answer` (через `ANSWER_MESSAGE`), `conversation-summary` (саммари с явным forward) | `vk-message-send` |
| `ResponseMessage` | producers — `ai-answer`, `answer-decision` (спам и справка), `chat-news-digest` (сводка «что нового») | `ai-answer` |
| `SendGreetingMessagePort` | `daily-greetings` | `vk-message-send` — контракт `share`, реализация в in-process адаптере |
| `RandomId` | `MessageSendUsecase` (ответ/саммари) и `PlainMessageSendUsecase` (поздравления) | `vk-message-send` |
| `VkClient.sendMessage` и токен VK | `vk-profiles` использует тот же клиент для `users.get`/`groups.getById` | `vk-message-send` — метод `messages.send`; общая часть клиента (`configKey = "vk"`, версия, токен) — конфигурация деплоя (ADR 2026-10-28-configuration-and-secrets) |

## Зависит от

- `event-dispatch` — получение `ANSWER_MESSAGE` и retry при ошибке VK.

## ADR

- ADR 2026-10-28-module-boundaries-and-layer-rules — HTTP-клиент VK — только `adapter/output`; use case и команда не видят JAX-RS.
- ADR 2026-10-28-in-process-ports-instead-of-loopback-rest — `ANSWER_MESSAGE` идёт событием, а не синхронным вызовом из `ai`.
- ADR 2026-10-28-configuration-and-secrets — токен и версия API в конфигурации, заголовок `Authorization: Bearer` — в конфиге клиента.
- ADR 2026-11-23-inbox-and-poller-lease — источник `random_id`: inbox id входящего с fallback на SHA-256 для synthetic и старых событий.
- ADR 2026-12-23-birthday-greeting-mentions — `disable_mentions` стал параметром отправки: плоская
  ветка поздравлений передаёт `0`, остальные сохраняют `1`; `Amends` ADR 2026-11-07-daily-greetings.

## Acceptance criteria

- **AC-vk-message-send-1** — КОГДА use case получает `ResponseMessage`, СИСТЕМА ДОЛЖНА вызвать
  `SendVkMessageCommand` с `peer_id` и текстом ответа. Test:
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/MessageSendUsecaseTest.kt:12-34`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/MessageSendUsecaseTest.kt#L12-L34).
- **AC-vk-message-send-2** — КОГДА отправка успешна, СИСТЕМА ДОЛЖНА передать в `VkClient.sendMessage`
  peer_id, текст, `rand` и `disable_mentions` (`1` по умолчанию, `0` при явном включении упоминаний).
  Test:
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkSendMessageOutputAdapterTest.kt:14-27`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkSendMessageOutputAdapterTest.kt#L14-L27),
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/command/sendVkMessage/SendVkMessageCommandImplTest.kt:12-25`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/command/sendVkMessage/SendVkMessageCommandImplTest.kt#L12-L25).
- **AC-vk-message-send-3** — КОГДА VK API вернул ошибку, СИСТЕМА ДОЛЖНА бросить `VkException`, чтобы
  событие ушло в retry. Test:
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkSendMessageOutputAdapterTest.kt:29-45`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkSendMessageOutputAdapterTest.kt#L29-L45).
- **AC-vk-message-send-4** — КОГДА план поздравления отправляется плоской веткой, СИСТЕМА ДОЛЖНА вызвать
  `SendVkMessageCommand` с `peer_id`, текстом, `forwardedMessages = null`, непустым детерминированным
  `random_id` и `disableMentions = false`. Test:
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/PlainMessageSendUsecaseTest.kt`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/PlainMessageSendUsecaseTest.kt).
- **AC-vk-message-send-5** — КОГДА peer и текст совпадают, СИСТЕМА ДОЛЖНА дать тот же `random_id`; при
  смене peer или текста — другой; `0` заменяется на `1`. Test:
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/domain/RandomIdTest.kt`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/domain/RandomIdTest.kt),
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/PlainMessageSendUsecaseTest.kt`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/PlainMessageSendUsecaseTest.kt).
- **AC-vk-message-send-7** — КОГДА `VkSendMessageOutputRequest.disableMentions = false`, СИСТЕМА ДОЛЖНА
  передать в VK `disable_mentions=0`; по умолчанию — `1`; плоская ветка поздравлений всегда передаёт
  `false`. Test:
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkSendMessageOutputAdapterTest.kt`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkSendMessageOutputAdapterTest.kt)
  (`send vk message enables mentions when requested`),
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/PlainMessageSendUsecaseTest.kt`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/PlainMessageSendUsecaseTest.kt).
- **AC-vk-message-send-6** — КОГДА исходное сообщение несёт `inboxMessageId`, СИСТЕМА ДОЛЖНА взять
  `random_id` из него по формуле `((id - 1) mod 2_147_483_647) + 1` — положительный int32, `0` невозможен,
  повтор даёт тот же id; без inbox id (synthetic-сообщение, старое событие) — детерминированный SHA-256 от
  текста и peer_id. Test:
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/domain/RandomIdTest.kt`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/domain/RandomIdTest.kt),
  [`src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/MessageSendUsecaseTest.kt`](../../src/vk-facade/src/test/kotlin/com/simarel/vkbot/vkFacade/usecase/message/MessageSendUsecaseTest.kt),
  [`src/app/src/test/kotlin/com/simarel/vkbot/integration/InboxE2eIntegrationTest.kt`](../../src/app/src/test/kotlin/com/simarel/vkbot/integration/InboxE2eIntegrationTest.kt) (реальный HTTP-вызов VK API: `random_id` в теле `messages.send` = формула от inbox id,
  повтор отправки даёт тот же `random_id`).

## Пробелы приёмки

- Forward для группового чата (`forwardMessagesIfNeeded`) не покрыт тестом.
- Ошибка VK на уровне сквозного сценария не покрыта: теста, который подставляет 500 на `messages.send` и
  проверяет retry/DLQ, нет ([`src/app/src/test/kotlin/com/simarel/vkbot/integration/VkLongPollIntegrationTest.kt`](../../src/app/src/test/kotlin/com/simarel/vkbot/integration/VkLongPollIntegrationTest.kt)
  проверяет только успешную отправку).
