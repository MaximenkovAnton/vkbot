# Обзор архитектуры

VK Bot — **гексагональный монолит в одном деплое**. Горизонтальные слои разделены внутри модулей,
вертикали (фичи) живут в тех же модулях, поведение спрятано за портами, Quarkus — на краю.
Решение: [ADR 2026-10-28-module-boundaries-and-layer-rules](../adr/2026-10-28-module-boundaries-and-layer-rules.md); один деплой —
[ADR 2026-10-28-single-deployable-app-module](../adr/2026-10-28-single-deployable-app-module.md).

## Принципы

1. **Фреймворк — адаптер, не архитектура.** `domain` и `usecase`/`command` не импортируют Quarkus, jOOQ,
   Jackson, JAX-RS и LangChain4j. Это проверяют ArchUnit-правила L1–L3
   ([`src/testing/arch-tests/src/test/kotlin/com/simarel/vkbot/arch/LayerDependenciesTest.kt:51-94`](../../src/testing/arch-tests/src/test/kotlin/com/simarel/vkbot/arch/LayerDependenciesTest.kt#L51-L94)) и
   сборка падает на нарушении.
2. **Один деплой.** Приложение — `:src:app`; корень — агрегатор конвенций
   ([`build.gradle.kts:1-8`](../../build.gradle.kts#L1-L8), [`src/app/build.gradle.kts:3`](../../src/app/build.gradle.kts#L3)). Артефакт — [`src/app/build/quarkus-app/quarkus-run.jar`](../../src/app/build/quarkus-app/quarkus-run.jar).
3. **Контракты — в `share`.** Входящие/исходящие порты, `Command<REQ,RESP>`, `Event`, доменные модели и VO
   лежат в [`src/share`](../../src/share) ([`share/port/Port.kt:3-9`](../../src/share/src/main/kotlin/com/simarel/vkbot/share/port/Port.kt#L3-L9), [`share/command/Command.kt:3-8`](../../src/share/src/main/kotlin/com/simarel/vkbot/share/command/Command.kt#L3-L8),
   [`share/domain/Event.kt:3-15`](../../src/share/src/main/kotlin/com/simarel/vkbot/share/domain/Event.kt#L3-L15)). Модули зависят только от них.
4. **Синхронные вызовы внутри деплоя — in-process.** `ai` и `persistence` общаются через порты `share`,
   реализованные модулем-поставщиком, а не через loopback HTTP
   ([ADR 2026-10-28-in-process-ports-instead-of-loopback-rest](../adr/2026-10-28-in-process-ports-instead-of-loopback-rest.md)).
5. **Асинхронность только там, где она нужна.** Приём событий VK не ждёт AI: этапы идут через RabbitMQ с
   retry-лестницей и финальным DLQ.

## Слои

| Слой | Где | Что содержит | Правило |
|---|---|---|---|
| `domain` | `<module>/domain/` | сущности, VO, доменные ошибки | без фреймворков и других слоёв (L1) |
| `port/input` | `<module>/port/input/` | use-case контракты, которые зовёт внешний мир | без реализаций и адаптеров (L2) |
| `port/output` | `<module>/port/output/` | интерфейсы к внешнему миру | без реализаций (L2) |
| `usecase` | `<module>/usecase/` | реализация `port/input` над доменом и `port/output` | без адаптеров и транспорта (L3) |
| `command` | `<module>/command/` | атомарные `Command<REQ,RESP>` | без адаптеров и транспорта (L3) |
| `adapter/input` | `<module>/adapter/input/` | REST, `@Incoming`-консьюмеры, in-process адаптеры | зовёт только порты (L4) |
| `adapter/output` | `<module>/adapter/output/` | jOOQ, VK API, AI, Vane, JSON | не ходит во входные адаптеры и usecase (L5) |
| `config` | `<module>/config/` | CDI-продюсеры, конфигурация модуля | видит всё только здесь |

Имена типов — правило L7: `*Controller`, `*Service`, `*Repository` запрещены, имя описывает
ответственность класса ([patterns.md](patterns.md), [ADR 2026-11-13-responsibility-type-names](../adr/2026-11-13-responsibility-type-names.md)).

Модульная карта и публичные входы — [modules.md](modules.md). Пошаговые правила — [AGENTS.md](../../AGENTS.md) §4.

## Runtime-топология

```
Вход:
  Bots Long Poll (groups.getLongPollServer, a_check) -> receiver/adapter/input/vk/LongPollRunner.kt
  GET/POST /persistence/*    -> persistence/adapter/input/rest/PersistenceDataResource.kt:21-154
  GET /api/profiles/*        -> vk-facade/adapter/input/rest/VkProfileResource.kt:14-32
  RabbitMQ all-events-queue  -> infrastructure/mq/adapter/input/EventDispatcher.kt:63-85
  Расписание greetings.cron (Quarkus @Scheduled, зона greetings.timezone) -> greetings/adapter/input/schedule/DailyGreetingRunner.kt

Выход:
  RabbitMQ events-exchange   -> infrastructure/adapter/output/mq/PublishEventOutputAdapter.kt:15-33
  PostgreSQL                 -> persistence/adapter/output/persistence/jooq/*
  VK API (Long Poll)         -> receiver/adapter/output/vk/VkLongPollOutputAdapter.kt (configKey "vk")
  VK API (сообщения, профили) -> vk-facade/adapter/output/vk/VkClient.kt:12-39 (configKey "vk")
  Vane (search)              -> ai/adapter/output/ai/tool/vane/VaneSearchClient.kt:11-25 (configKey "vane")
  LLM (llama.cpp)            -> ai/adapter/output/ai/answer/UserAnswerGenerator.kt:13-19 (LangChain4j)

In-process (без HTTP):
  ai -> persistence          -> share/port/output/persistence/*  <-  PersistenceDataInProcessAdapter.kt
  persistence -> vk-facade   -> share/port/output/vk/*           <-  VkProfileInProcessAdapter.kt
  greetings -> persistence   -> share/port/output/persistence/*  <-  PersistenceDataInProcessAdapter.kt
  greetings -> ai            -> share/port/output/ai/GenerateGreetingTextPort.kt <- GreetingTextOutputAdapter.kt
  greetings -> vk-facade     -> share/port/output/vk/SendGreetingMessagePort.kt  <- SendGreetingMessageInProcessAdapter.kt
```

## Основной поток

Событий ровно одиннадцать — закрытый `enum class Event` ([`share/domain/Event.kt:3-15`](../../src/share/src/main/kotlin/com/simarel/vkbot/share/domain/Event.kt#L3-L15)):
`MESSAGE_NEW`, `MESSAGE_RECEIVED`, `MESSAGE_REQUIRE_ANSWER`, `ANSWER_MESSAGE`, `SUMMARY_REQUESTED`,
`SUMMARY_READY`, `NEWS_DIGEST_REQUESTED`, `PROFILE_REQUESTED`, `USER_KNOWLEDGE_REQUESTED`,
`USER_KNOWLEDGE_SUMMARY_REQUESTED`, `CHAT_KNOWLEDGE_SUMMARY_REQUESTED`.

```
VK ──Bots Long Poll──> receiver
    groups.getLongPollServer → a_check (wait=25) → DMZ-маппинг JSON → ReceiveMessageUsecase
    → MESSAGE_NEW (RabbitMQ), затем ts сохраняется в PostgreSQL

MESSAGE_NEW ──> persistence/MessageNewEventProcessor
    SaveMessageUsecase: fetch profiles (in-process vk-порт) → save message
    → MESSAGE_RECEIVED и SUMMARY_REQUESTED

MESSAGE_RECEIVED ──> processor/MessageReceivedEventProcessor
    спам-этап (decision-модель) → при спаме ANSWER_MESSAGE → vk-facade
    IsRequireAnswerCommand → если ответ нужен, интент:
      help → ANSWER_MESSAGE (справка) → vk-facade
      news → NEWS_DIGEST_REQUESTED
      profile → PROFILE_REQUESTED
      general → MESSAGE_REQUIRE_ANSWER

NEWS_DIGEST_REQUESTED ──> ai/NewsDigestRequestedEventProcessor
    ProcessNewsDigestCommand: период из текста запроса
    → in-process persistence (саммари периода + свежие сообщения) → LLM
    → ANSWER_MESSAGE

PROFILE_REQUESTED ──> ai/ProfileRequestedEventProcessor
    ProcessProfileCommand: резолв адресата (mention → пересылка → «обо мне» → имя среди авторов чата)
    → in-process persistence (профиль VK, статистика, история) + live vk-порт при отсутствии профиля
    → LLM (досье) → ANSWER_MESSAGE
    → адресат по имени не найден → MESSAGE_REQUIRE_ANSWER → ai/MessageRequireAnswerEventProcessor
    → сообщение из одного упоминания бота → MESSAGE_REQUIRE_ANSWER → ai/MessageRequireAnswerEventProcessor
    → LLM досье отказал после трёх попыток → MESSAGE_REQUIRE_ANSWER → ai/MessageRequireAnswerEventProcessor

MESSAGE_REQUIRE_ANSWER ──> ai/MessageRequireAnswerEventProcessor
    GenerateAnswerUsecase: контекст (in-process persistence-порты) → LLM
    → ANSWER_MESSAGE

ANSWER_MESSAGE ──> vk-facade/SendMessageEventProcessor
    MessageSendUsecase → VK API messages.send

SUMMARY_REQUESTED ──> ai/SummaryRequestedEventProcessor
    ProcessSummaryCommand: порог/включённые чаты → GenerateSummaryCommand
    → summarization LLM → SaveStoredCompletedSummaryPort (in-process persistence)

persistence/PersistenceDataUsecase.saveCompletedSummary
    → SUMMARY_READY

SUMMARY_READY ──> vk-facade/SummaryReadyEventProcessor
    MessageSendUsecase с forward-блоком → VK API messages.send

Срабатывание greetings.cron ──> greetings/DailyGreetingRunner
    RunDailyGreetingsUsecase: план по чатам (in-process persistence) → claim на чат (in-process persistence)
    → на каждый план текст (in-process ai + шаблон) → плоская отправка (in-process vk-facade) → VK API messages.send
```

Подробности шагов, payload'ов и отказоустойчивости — [data-flow.md](data-flow.md).

## Ключевые компоненты

- **Домен** (`share/domain/model`, `share/domain/vo`): `Message`, `StoredMessage`, `Summary`,
  `VkUserProfile`, `VkGroupProfile`; VO на `@JvmInline value class` — `MessageText`, `PeerId`, `FromId`,
  `Date`, `ConversationMessageId`, `GroupId`, `Payload`.
- **Контракты** (`share/port`, `share/command`): `OutputPort<REQ,RESP>` — один метод на порт;
  `Command<REQ,RESP>`; `EventProcessor` — единый вход консьюмера.
- **Use case'ы**: `ReceiveMessageUsecase`, `SaveMessageUsecase`, `PersistenceDataUsecase`,
  `MessageReceivedUsecaseInput`, `GenerateAnswerUsecase`, `ProcessSummaryUsecase`, `GenerateSummaryUsecase`,
  `ProcessNewsDigestUsecase`, `ProcessProfileUsecase`, `MessageSendUsecase`, `PlainMessageSendUsecase`, `VkProfileUsecase`,
  `RunDailyGreetingsUsecase`.
- **Команды**: `PublishVkEventCommand`, `PublishEventCommand`, `IsRequireAnswerCommand`,
  `FetchUserProfileCommand`, `GenerateAnswerCommand`, `GenerateSummaryCommand`, `ProcessSummaryCommand`,
  `ProcessNewsDigestCommand`, `ProcessProfileCommand` (+ общий форматтер авторов `MessageAuthorFormatter`),
  `RecognizeImagesCommand` (реализована, ни к одному use case не подключена), `SendVkMessageCommand`,
  `GetProfileCommand`, `VaneSearchCommand`, `CollectGreetingPlansCommand`, `GenerateGreetingTextCommand`.
- **Адаптеры**: входные — `LongPollRunner` (опрос VK), `DailyGreetingRunner` (cron-расписание Quarkus),
  REST-ресурсы, `@Incoming`-процессоры (включая `NewsDigestRequestedEventProcessor` и
  `ProfileRequestedEventProcessor`), in-process адаптеры; выходные — jOOQ-доступ к таблицам, VK REST client,
  LangChain4j AI-сервисы (включая `NewsDigestGenerator` и `ProfileAnswerGenerator`), Vane client,
  Jackson-сериализация.
- **Инфраструктура**: `EventDispatcher` (маршрутизация по routing key = имя события, retry, DLQ),
  `PublishEventOutputAdapter`, logging-декораторы, `DlqConfig`, `MapperConfig`.

## Безопасность и валидация

- **Публичного HTTP-входа у `receiver` нет:** `POST /vk/callback` отвечает 404, секрета и
  confirmation-кода в конфигурации нет. Единственный вход событий VK — исходящий опрос Bots Long Poll
  ([ADR 2026-11-05-bots-long-poll-transport](../adr/2026-11-05-bots-long-poll-transport.md)); токен VK уходит заголовком `Authorization`.
- **DMZ**: VK JSON парсится в DTO в `receiver/adapter/input/dto/`, в домен маппится
  [`receiver/adapter/input/vk/mapper/MessageMapper.kt:13-58`](../../src/receiver/src/main/kotlin/com/simarel/vkbot/receiver/adapter/input/vk/mapper/MessageMapper.kt#L13-L58). `jakarta.json.JsonObject` не покидает входной
  адаптер.
- **Value objects** валидируют и нормализуют значения (`MessageText.of`, `PeerId.of`, `FromId.of`).
- **Ошибки** — единственная иерархия `VkBotAppException` со статусом (`share/domain/exception/`): в
  production-коде бросаются только её наследники; `ValidationException` — база доменной валидации
  (`ValidationException → <ValueObject>ValidationException → <проверка>Exception`), а `require` и
  `requireNotNull` запрещены архитектурным тестом
  ([`src/testing/arch-tests/src/test/kotlin/com/simarel/vkbot/arch/ExceptionHandlingTest.kt`](../../src/testing/arch-tests/src/test/kotlin/com/simarel/vkbot/arch/ExceptionHandlingTest.kt), [ADR 2026-11-09-exception-hierarchy](../adr/2026-11-09-exception-hierarchy.md));
  HTTP-маппинг в деплое остался только у REST-ресурсов `persistence` и `vk-facade`.
- **PII и логи:** текст сообщений, промпты и ответы покидают процесс по дизайну (LangChain4j INFO-логи +
  OTLP, REST request/response); секреты и токены не логируются. Канон —
  [`docs/development/configuration.md`](../development/configuration.md) §«PII и логи».

## Что здесь не реализовано

Документ не должен обещать того, чего нет в коде:

- нет CQRS и event sourcing: события не сохраняются, event store отсутствует;
- нет circuit breaker: расширение fault-tolerance объявлено ([`src/vk-facade/build.gradle.kts:21`](../../src/vk-facade/build.gradle.kts#L21)), но
  аннотаций `@CircuitBreaker`/`@Retry` нет, блок `circuit-breaker.vk-profile` в конфиге никем не читается;
- нет Prometheus-эндпоинта `/metrics` и пути `/health`; health — `/q/health`;
- нет публичного HTTP-входа для VK: `/vk/callback` отсутствует, события приходят опросом Bots Long Poll;
- нет отдельного «AI-клиента»: AI вызывается через LangChain4j AI-сервисы (`@RegisterAiService`) к
  OpenAI-совместимому endpoint, в деплое — llama.cpp (`llama-server`) ([ADR 2026-11-05-llm-provider-vllm-openai](../adr/2026-11-05-llm-provider-vllm-openai.md)).

## Связанные решения

| ADR | О чём |
|---|---|
| [0001](../adr/2026-10-28-stack-kotlin-quarkus-gradle.md) | стек и версии |
| [0002](../adr/2026-10-28-single-deployable-app-module.md) | один деплой `:src:app` |
| [0003](../adr/2026-10-28-module-boundaries-and-layer-rules.md) | границы модулей и слоёв |
| [0004](../adr/2026-10-28-in-process-ports-instead-of-loopback-rest.md) | in-process порты, события RabbitMQ |
| [0005](../adr/2026-10-28-quality-gates-and-ci.md) | гейты и CI |
| [0006](../adr/2026-10-28-configuration-and-secrets.md) | конфигурация и секреты |
| [0007](../adr/2026-11-05-llm-provider-vllm-openai.md) | LLM-провайдер — OpenAI-совместимый API (в деплое — llama.cpp, `llama-server`) |
| [0008](../adr/2026-11-05-bots-long-poll-transport.md) | приём событий VK — Bots Long Poll, позиция `ts` в PostgreSQL |
