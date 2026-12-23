# Конфигурация

Источник истины — [`src/app/src/main/resources/application.yml`](../../src/app/src/main/resources/application.yml) и подключаемый
[`src/app/src/main/resources/application-queues.yml`](../../src/app/src/main/resources/application-queues.yml) (`quarkus.config.locations: application-queues.yml`,
[`application.yml`](../../src/app/src/main/resources/application.yml)). Других production-конфигов в дереве нет; копии из [`src/infrastructure`](../../src/infrastructure) удалены
([ADR 2026-10-28-configuration-and-secrets](../adr/2026-10-28-configuration-and-secrets.md)).

Значения `${VAR}` без дефолта обязательны: без них приложение не стартует.
Секреты в репозиторий не коммитятся, `.env` в `.gitignore`.

## VK

| Ключ | Значение / env | Эффект | Где читается |
|---|---|---|---|
| `vk.group.id` | `${VK_GROUP_ID}` | положительный id сообщества для `groups.getLongPollServer`; без него приложение не стартует; также отбрасывается собственное упоминание сообщества в интенте, `profile`, `requiredAnswer` и правиле ответа на пересланное сообщение | [`receiver/adapter/output/vk/VkLongPollOutputAdapter.kt`](../../src/receiver/src/main/kotlin/com/simarel/vkbot/receiver/adapter/output/vk/VkLongPollOutputAdapter.kt) (`group_id` запроса), [`receiver/adapter/input/vk/LongPollRunner.kt`](../../src/receiver/src/main/kotlin/com/simarel/vkbot/receiver/adapter/input/vk/LongPollRunner.kt), [`vkFacade/adapter/input/event/SummaryReadyEventProcessor.kt`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/input/event/SummaryReadyEventProcessor.kt) (сообщество итога), [`processor/command/resolveIntent/ResolveMessageIntentCommand.kt`](../../src/processor/src/main/kotlin/com/simarel/vkbot/processor/command/resolveIntent/ResolveMessageIntentCommand.kt) (шаг 0), [`ai/command/profile/ProcessProfileCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/profile/ProcessProfileCommandImpl.kt) (шаг 0) |
| `vk.longpoll.enabled` | `${VK_LONGPOLL_ENABLED:true}` | включает опрос Bots Long Poll при старте; `false` — цикл опроса не запускается (тестовый профиль) | [`receiver/adapter/input/vk/LongPollRunner.kt`](../../src/receiver/src/main/kotlin/com/simarel/vkbot/receiver/adapter/input/vk/LongPollRunner.kt) |
| `vk.api.version` | `5.199` | query-параметр `v` каждого запроса VK | [`vkFacade/adapter/output/vk/VkClient.kt:13`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/output/vk/VkClient.kt#L13), [`receiver/adapter/output/vk/VkLongPollOutputAdapter.kt:106`](../../src/receiver/src/main/kotlin/com/simarel/vkbot/receiver/adapter/output/vk/VkLongPollOutputAdapter.kt#L106) (`groups.getLongPollServer`) |
| `vk.api.token` | `${VK_API_TOKEN}` | заголовок `Authorization: Bearer …` | [`application.yml`](../../src/app/src/main/resources/application.yml) |
| `vk.bot.id` | `${VK_BOT_ID}` | id автора сообщений бота: правило «пересланное сообщение, адресованное боту, → ответить» (включая вложенное), автор итога саммаризации и отбрасывание собственного упоминания в интенте, `profile` и `requiredAnswer` | [`processor/command/isRequireAnswer/IsRequireAnswerCommand.kt:17`](../../src/processor/src/main/kotlin/com/simarel/vkbot/processor/command/isRequireAnswer/IsRequireAnswerCommand.kt#L17), [`vkFacade/adapter/input/event/SummaryReadyEventProcessor.kt`](../../src/vk-facade/src/main/kotlin/com/simarel/vkbot/vkFacade/adapter/input/event/SummaryReadyEventProcessor.kt), [`processor/command/resolveIntent/ResolveMessageIntentCommand.kt`](../../src/processor/src/main/kotlin/com/simarel/vkbot/processor/command/resolveIntent/ResolveMessageIntentCommand.kt), [`ai/command/profile/ProcessProfileCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/profile/ProcessProfileCommandImpl.kt) |
| `vk.bot.mention` | `${VK_BOT_MENTION:@simarel}` | упоминание, включающее ответ в чате; собственное упоминание не делает сообщение запросом профиля и распознаётся в пересланном сообщении как адресация к боту | [`processor/command/isRequireAnswer/IsRequireAnswerCommand.kt:19`](../../src/processor/src/main/kotlin/com/simarel/vkbot/processor/command/isRequireAnswer/IsRequireAnswerCommand.kt#L19), [`processor/command/resolveIntent/ResolveMessageIntentCommand.kt`](../../src/processor/src/main/kotlin/com/simarel/vkbot/processor/command/resolveIntent/ResolveMessageIntentCommand.kt), [`ai/command/profile/ProcessProfileCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/profile/ProcessProfileCommandImpl.kt) |

Ключей `vk.secret` и `vk.confirmation-code` больше нет: Callback-эндпоинт удалён, события приходят опросом
Bots Long Poll ([ADR 2026-11-05-bots-long-poll-transport](../adr/2026-11-05-bots-long-poll-transport.md)).

Получение значений: сообщество VK → «Управление» → «Работа с API»: во вкладке **Long Poll API** включить
Long Poll API с событием `message_new` и отключить Callback API; `VK_GROUP_ID` — положительный id сообщества
из того же раздела; `VK_API_TOKEN` — «Ключи доступа», ключ сообщества с правом `manage` (VK не даёт вызвать
`groups.getLongPollServer` ключом без него) и правами на сообщения. Порядок переключения —
[deployment.md](deployment.md).

### Inbox, лидер-лиз и очистка

| Ключ | Значение / env | Эффект | Где читается |
|---|---|---|---|
| `vk.inbox.lease-ttl` | `${VK_INBOX_LEASE_TTL:40s}` | TTL лидер-лиза в PostgreSQL: реплика, не продлившая лиз, перестаёт опрашивать VK, пересменка занимает не больше TTL | [`receiver/adapter/input/vk/LongPollRunner.kt`](../../src/receiver/src/main/kotlin/com/simarel/vkbot/receiver/adapter/input/vk/LongPollRunner.kt) |
| `vk.inbox.standby-pause` | `${VK_INBOX_STANDBY_PAUSE:2s}` | пауза между попытками получить лиз, пока реплика в standby | там же |
| `vk.inbox.retention` | `${VK_INBOX_RETENTION:24h}` | сколько хранятся записи inbox: очистка удаляет `received_at < now - retention` | [`receiver/usecase/RunInboxCleanupUsecase.kt`](../../src/receiver/src/main/kotlin/com/simarel/vkbot/receiver/usecase/RunInboxCleanupUsecase.kt) |
| `vk.inbox.cleanup-cron` | `${VK_INBOX_CLEANUP_CRON:0 0 * * * ?}` | cron автоочистки inbox (дефолт — раз в час); `off`/`disabled` выключает расписание; очистку выполняет каждая реплика независимо, один `DELETE` за прогон | [`receiver/adapter/input/schedule/InboxCleanupRunner.kt`](../../src/receiver/src/main/kotlin/com/simarel/vkbot/receiver/adapter/input/schedule/InboxCleanupRunner.kt) (`@Scheduled`) |

Все четыре объявлены в [`application.yml`](../../src/app/src/main/resources/application.yml) с дефолтами
(`40s`, `2s`, `24h`, `0 0 * * * ?`), поэтому новых обязательных env нет; `40s`/`2s`/`24h` читаются как
`java.time.Duration` конвертером Quarkus.

Расписание очистки держит `quarkus-scheduler` (расширение `quarkus-scheduler` в `:src:receiver`, как в
поздравлениях): `@Scheduled(identity = "inbox-cleanup", cron = "{vk.inbox.cleanup-cron}")` вызывает
`PurgeInboxInputPort`, а `vk.inbox.cleanup-cron: off` регистрацию задачи выключает. Очистку выполняет
каждая реплика независимо, один `DELETE` за прогон; в `%test` cron `off`, поэтому расписание не
срабатывает в `@QuarkusTest`.

`incoming_messages.payload` — сырой JSON события VK, включая текст сообщения: это тот же PII-класс, что и
`messages`, принятый риск Q1=B (канон — §«PII и логи» ниже). Строки удаляются на ближайшем прогоне
cron-очистки после `vk.inbox.retention` (24 ч + до часа при дефолтном расписании), read-API у inbox нет;
собственные логи лиза и очистки пишут только owner/id и счётчики, без текста.

## Промпты и саммаризация

| Ключ | Значение / env | Эффект | Где читается |
|---|---|---|---|
| `aiUseranswerSystemprompt` | `${USER_ANSWER_SYSTEM_PROMPT:You are a helpful ai chatbot in a chat.}` | system-сообщение сервиса ответов | [`ai/adapter/output/ai/answer/UserAnswerGenerator.kt:17`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/answer/UserAnswerGenerator.kt#L17) |
| `aiSumarizationSystemprompt` | `${SUMMARY_SYSTEM_PROMPT:You are a chat summarizer. …}` | system-сообщение саммаризации | [`ai/adapter/output/ai/summarization/ConversationSummarizer.kt:11`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/summarization/ConversationSummarizer.kt#L11) |
| `aiOcrSystemPrompt` | `${OCR_SYSTEM_PROMPT:Describe every image in detail …}` | system-сообщение OCR | [`ai/adapter/output/ai/ocr/ImageDescriber.kt:13`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/ocr/ImageDescriber.kt#L13) |
| `aiGreetingSystemprompt` | `${AI_GREETING_SYSTEM_PROMPT:Ты — дружелюбный бот сообщества VK. Поздравляй коротко, тепло и по-русски.}` | system-сообщение сервиса поздравлений | [`ai/adapter/output/ai/greeting/GreetingTextGenerator.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/greeting/GreetingTextGenerator.kt) |
| `aiNewsDigestSystemprompt` | `${NEWS_DIGEST_SYSTEM_PROMPT:Ты — помощник, который кратко пересказывает, что происходило в чате. Пиши по-русски, структурировано, без выдумок.}` | system-сообщение сервиса сводки «что нового»; ключ объявлен в [`application.yml`](../../src/app/src/main/resources/application.yml), поэтому старт не зависит от env | [`ai/adapter/output/ai/news/NewsDigestGenerator.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/news/NewsDigestGenerator.kt) |
| `aiProfileSystemprompt` | `${AI_PROFILE_SYSTEM_PROMPT:Ты — помощник, который собирает короткое человекочитаемое досье об участнике чата по данным ниже. Пиши по-русски, только по переданным данным, не выдумывай и не раскрывай служебные id, телефоны и контакты.}` | system-сообщение сервиса досье об участнике чата; ключ объявлен в [`application.yml`](../../src/app/src/main/resources/application.yml), поэтому старт не зависит от env, новых обязательных env нет | [`ai/adapter/output/ai/profile/ProfileAnswerGenerator.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/profile/ProfileAnswerGenerator.kt) |
| `aiKnowledgeSystemprompt` | `${AI_KNOWLEDGE_SYSTEM_PROMPT:Ты — анализатор переписки. Извлекай факты только о людях из сообщений ниже. … Отвечай только JSON.}` (дословный дефолт — [`application.yml`](../../src/app/src/main/resources/application.yml)) | system-сообщение сервиса извлечения фактов из чата; ключ объявлен в [`application.yml`](../../src/app/src/main/resources/application.yml), поэтому старт не зависит от env | [`ai/adapter/output/ai/knowledge/KnowledgeFactExtractor.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/knowledge/KnowledgeFactExtractor.kt) |
| `aiChatKnowledgeSummarySystemprompt` | `${AI_CHAT_KNOWLEDGE_SUMMARY_SYSTEM_PROMPT:Ты — наблюдатель чата. Сделай связную сводку чата: темы и направления, манера общения, повторяющиеся групповые факты, мемы и шутки. Не пересказывай сообщения по одному, не списком сообщений, не выдумывай. Не более ~2000 символов. Пиши по-русски.}` (дословный дефолт — [`application.yml`](../../src/app/src/main/resources/application.yml)) | system-сообщение сервиса сводки чата; ключ объявлен в [`application.yml`](../../src/app/src/main/resources/application.yml), поэтому старт не зависит от env | [`ai/adapter/output/ai/knowledge/ChatKnowledgeSummarizer.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/knowledge/ChatKnowledgeSummarizer.kt) |
| `aiKnowledgeSummarySystemprompt` | `${AI_KNOWLEDGE_SUMMARY_SYSTEM_PROMPT:Ты — составитель сводки профиля человека по фактам из чата. …}` (дословный дефолт — [`application.yml`](../../src/app/src/main/resources/application.yml)) | system-сообщение сервиса сводки профиля; требует связного текста, сведения синонимов, пометки гипотез словом «возможно» и лимита ~2000 символов; ключ объявлен в [`application.yml`](../../src/app/src/main/resources/application.yml), старт не зависит от env | [`ai/adapter/output/ai/knowledge/UserKnowledgeSummarizer.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/knowledge/UserKnowledgeSummarizer.kt) |
| `summary.enabled-chats` | `${SUMMARY_ENABLED_CHATS:}` | список peerId через запятую (чаты, где включена саммаризация). Ключ опционален: пустое/отсутствующее значение даёт пустой список и выключает саммаризацию, приложение стартует | [`ai/command/summary/ProcessSummaryCommandImpl.kt:18-34`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/summary/ProcessSummaryCommandImpl.kt#L18-L34) |
| `summary.threshold` | `${SUMMARY_THRESHOLD:100}` | минимум сообщений для саммаризации (когда прошлое саммари есть) | там же `:20,72-79` |
| `summary.batch-size` | `${SUMMARY_BATCH_SIZE:100}` | максимум сообщений в выборке (у саммаризации) и лимит свежих сообщений сводки «что нового» | [`ai/command/summary/ProcessSummaryCommandImpl.kt:22,108-125`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/summary/ProcessSummaryCommandImpl.kt); [`ai/command/news/ProcessNewsDigestCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/news/ProcessNewsDigestCommandImpl.kt) |
| `summary.system-prompt` | `${SUMMARY_SYSTEM_PROMPT:…}` | **никем не читается** — мёртвый дубль `aiSumarizationSystemprompt` ([`application.yml`](../../src/app/src/main/resources/application.yml)) | — |

`summary.enabled-chats` биндится как `String` с `defaultValue = ""` ([`ProcessSummaryCommandImpl.kt:18`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/summary/ProcessSummaryCommandImpl.kt#L18)),
поэтому пустая строка конвертером не отвергается: приложение стартует, `split(",")` даёт пустой набор
чатов и саммаризация выключается. `SRCFG00040` на этом ключе не возникает — он появляется только у
конвертеров, считающих пустую строку `null` (числа, списки).

## Знания из чата

| Ключ | Значение / env | Эффект | Где читается |
|---|---|---|---|
| `knowledge.enabled` | `${KNOWLEDGE_ENABLED:true}` | главный выключатель триггера извлечения фактов | [`processor/command/knowledge/RequestKnowledgeExtractionCommand.kt`](../../src/processor/src/main/kotlin/com/simarel/vkbot/processor/command/knowledge/RequestKnowledgeExtractionCommand.kt) |
| `knowledge.batch-size` | `${KNOWLEDGE_BATCH_SIZE:25}` | `minCount` политики батча (`HasPendingKnowledgeBatchPort`) и `limit` выборки сообщений | там же; [`ai/command/knowledge/ProcessUserKnowledgeCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/knowledge/ProcessUserKnowledgeCommandImpl.kt) |
| `knowledge.batch-interval` | `${KNOWLEDGE_BATCH_INTERVAL:30m}` | `minInterval` политики батча; читается как `java.time.Duration` (конвертер Quarkus понимает `30m`, `90s`, `1h30m`) | [`processor/command/knowledge/RequestKnowledgeExtractionCommand.kt`](../../src/processor/src/main/kotlin/com/simarel/vkbot/processor/command/knowledge/RequestKnowledgeExtractionCommand.kt) |
| `knowledge.excluded-chat-ids` | `${KNOWLEDGE_EXCLUDED_CHAT_IDS:}` | peerId через запятую, чьи сообщения не запускают извлечение; пусто — никого не исключаем; кривой id валит старт, а не проглатывается fail-open | там же |
| `knowledge.prompt-max-chars` | `${KNOWLEDGE_PROMPT_MAX_CHARS:12000}` | общий лимит символов промпта извлечения фактов и сводки чата: длинные сообщения усекаются поровну, чтобы окно не превысило контекст модели; `0` — без ограничения | [`ai/command/knowledge/ProcessUserKnowledgeCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/knowledge/ProcessUserKnowledgeCommandImpl.kt), [`ai/command/knowledge/GenerateChatKnowledgeSummaryCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/knowledge/GenerateChatKnowledgeSummaryCommandImpl.kt) |
| `knowledge.facts-prompt-max-chars` | `${KNOWLEDGE_FACTS_PROMPT_MAX_CHARS:6000}` | бюджет символов блока фактов: первый полный прогон сводки профиля, блок новых фактов инкрементальной сводки, запасной блок обычного ответа и секция `Из общения:` досье. Факты отбираются по статусу (`CONFIRMED` → `CANDIDATE` → `HISTORICAL`), confidence и `lastConfirmedAt`, stale исключён; `0` — без ограничения | [`UserKnowledgeSummaryFormatter.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/domain/knowledge/UserKnowledgeSummaryFormatter.kt), [`GenerateUserKnowledgeSummaryCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/knowledge/GenerateUserKnowledgeSummaryCommandImpl.kt), [`GenerateAnswerOutputAdapter.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/answer/GenerateAnswerOutputAdapter.kt), [`ProcessProfileCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/profile/ProcessProfileCommandImpl.kt) |
| `knowledge.confirm-threshold` | `${KNOWLEDGE_CONFIRM_THRESHOLD:0.8}` | порог `confidence`, при котором карточка факта становится `CONFIRMED`, иначе `CANDIDATE`; веса источников — SELF 0.8, OTHER/CONGRATULATION 0.6, INFERENCE 0.4 (ADR 2026-11-13-fact-confidence-lowered), поэтому одно самоописание даёт ровно порог, а чужие слова и выводы требуют подтверждений; читает `KnowledgeConfig` (`confirmThreshold: Double = 0.8`) | [`persistence/config/KnowledgeConfig.kt`](../../src/persistence/src/main/kotlin/com/simarel/vkbot/persistence/config/KnowledgeConfig.kt) (`FactConfidenceCalculator.status`) |
| `knowledge.evidence-refs-limit` | `${KNOWLEDGE_EVIDENCE_REFS_LIMIT:20}` | K — сколько последних свидетельств-ссылок хранить на карточку; читает `KnowledgeConfig` (`evidenceRefsLimit: Int = 20`) | [`persistence/config/KnowledgeConfig.kt`](../../src/persistence/src/main/kotlin/com/simarel/vkbot/persistence/config/KnowledgeConfig.kt) (`UserKnowledgeTable.applyAggregatesAndTrim`) |
| `knowledge.chat-summary-message-threshold` | `${KNOWLEDGE_CHAT_SUMMARY_MESSAGE_THRESHOLD:100}` | `limit` окна сводки чата и порог сообщений, после которого LLM вызывается без оглядки на интервал | [`ai/command/knowledge/GenerateChatKnowledgeSummaryCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/knowledge/GenerateChatKnowledgeSummaryCommandImpl.kt) |
| `knowledge.chat-summary-interval` | `${KNOWLEDGE_CHAT_SUMMARY_INTERVAL:7d}` | интервал, после которого сводка чата обновляется даже ниже порога; читается как `java.time.Duration` (конвертер Quarkus понимает `7d`, `30m`, `1h30m`) | там же |
| `knowledge.summary-fact-threshold` | `${KNOWLEDGE_SUMMARY_FACT_THRESHOLD:20}` | порог текущих фактов новее прошлой сводки, после которого сводка профиля обновляется без оглядки на интервал | [`ai/command/knowledge/GenerateUserKnowledgeSummaryCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/knowledge/GenerateUserKnowledgeSummaryCommandImpl.kt) |
| `knowledge.summary-interval` | `${KNOWLEDGE_SUMMARY_INTERVAL:14d}` | интервал, после которого сводка профиля обновляется даже ниже порога; читается как `java.time.Duration` (`14d` → `PT336H`) | там же |
| `knowledge.news-personalization.enabled` | `${KNOWLEDGE_NEWS_PERSONALIZATION_ENABLED:true}` | kill-switch персонализации «что нового»: `false` — ноль чтений `FindUserKnowledgePort`/`FindChatKnowledgeSummaryPort`, секции «Интересы автора запроса»/«Темы чата» не добавляются, промпт и ответ прежние; `true` — знания читаются на путь, где LLM и так вызывается | [`ai/command/news/ProcessNewsDigestCommandImpl.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/news/ProcessNewsDigestCommandImpl.kt) (`@ConfigProperty`) |

`knowledge.excluded-chat-ids` биндится как `String` с `defaultValue = ""`, поэтому пустая строка не
отвергается конвертером: приложение стартует, `split(",")` даёт пустой набор. Все ключи `knowledge.*`
объявлены в [`application.yml`](../../src/app/src/main/resources/application.yml) со значениями по умолчанию и читаются своими потребителями; новых
обязательных env нет.

## Обычный ответ

| Ключ | Значение | Что делает | Где |
|---|---|---|---|
| `answer.chat-history-max-chars` | `${ANSWER_CHAT_HISTORY_MAX_CHARS:8000}` | бюджет символов истории в промпте обычного ответа: остаются самые свежие блоки `[MESSAGE_START]`, старые отбрасываются, единственный слишком длинный блок обрезается; `0` — без ограничения | [`GenerateAnswerOutputAdapter.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/answer/GenerateAnswerOutputAdapter.kt) |

## Поздравления

| Ключ | Значение / env | Эффект | Где читается |
|---|---|---|---|
| `greetings.cron` | `${GREETINGS_CRON:0 0 0 * * ?}` | cron-расписание прогона в зоне `greetings.timezone`; дефолт — 00:00; `off`/`disabled` выключает расписание (тестовые профили) | [`src/greetings/src/main/kotlin/com/simarel/vkbot/greetings/adapter/input/schedule/DailyGreetingRunner.kt`](../../src/greetings/src/main/kotlin/com/simarel/vkbot/greetings/adapter/input/schedule/DailyGreetingRunner.kt) (`@Scheduled`) |
| `greetings.timezone` | `${GREETINGS_TIMEZONE:Europe/Minsk}` | зона cron-расписания; невалидная зона валит старт при создании бина (`ZoneId.of`), тихого пропуска нет | там же |
| `greetings.hidden-birthdays.enabled` | `${GREETINGS_HIDDEN_BIRTHDAYS_ENABLED:true}` | включает поздравление по подтверждённому birthday-факту из чата, когда VK-дата скрыта или пуста; `false` — порт `FindUserBirthdayFactsPort` не вызывается, VK-именинники и праздники остаются (операционный kill-switch без релиза) | [`src/greetings/src/main/kotlin/com/simarel/vkbot/greetings/command/collect/CollectGreetingPlansCommand.kt`](../../src/greetings/src/main/kotlin/com/simarel/vkbot/greetings/command/collect/CollectGreetingPlansCommand.kt) (`@ConfigProperty`) |
| `greetings.knowledge.enabled` | `${GREETINGS_KNOWLEDGE_ENABLED:true}` | включает знания в поздравлениях: сводка чата для всех планов и личные факты именинников; `false` — ноль чтений `FindChatKnowledgeSummaryPort`/`FindUserKnowledgePort`, промпт байт-идентичен прежнему (операционный kill-switch без релиза) | [`src/greetings/src/main/kotlin/com/simarel/vkbot/greetings/command/text/GenerateGreetingTextCommand.kt`](../../src/greetings/src/main/kotlin/com/simarel/vkbot/greetings/command/text/GenerateGreetingTextCommand.kt) (`@ConfigProperty`) |
| `greetings.knowledge.max-facts-per-person` | `${GREETINGS_KNOWLEDGE_MAX_FACTS_PER_PERSON:5}` | сколько не-stale фактов именинника попадает в промпт поздравления (`CONFIRMED` раньше `CANDIDATE`, затем по `confidence`, без лимита на свежую сводку); `0` — без личных фактов | [`src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/greeting/GreetingTextOutputAdapter.kt`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/greeting/GreetingTextOutputAdapter.kt) (`@ConfigProperty`) |

Дефолт `GREETINGS_CRON=0 0 0 * * ?` означает, что первый прогон после деплоя — живой; в тестовых
ресурсах `greetings.cron: disabled`, иначе планировщик срабатывал бы в каждом `@QuarkusTest`.
`GREETINGS_HIDDEN_BIRTHDAYS_ENABLED` и `GREETINGS_KNOWLEDGE_ENABLED` тоже живут по дефолту `true`: если
знания ещё не наполнены, ветки ничего не находят, а «грязные» данные гасятся выключателем на первые сутки.
`GREETINGS_KNOWLEDGE_MAX_FACTS_PER_PERSON` ограничивает промпт: сводка чата не режется, личные факты
сортируются «`CONFIRMED` раньше `CANDIDATE`, затем по `confidence`».

## Статистика активности

| Ключ | Значение / env | Эффект | Где читается |
|---|---|---|---|
| `statistics.timezone` | `${STATISTICS_TIMEZONE:Europe/Minsk}` | зона, в которую конвертируются UTC-бакеты `user_hour_statistics` при чтении гистограмм активности по часу и дню недели (`GET /persistence/statistics/users/{id}`); невалидная зона валит старт при создании бина (`ZoneId.of`), тихого пропуска нет | [`src/persistence/src/main/kotlin/com/simarel/vkbot/persistence/config/StatisticsConfig.kt`](../../src/persistence/src/main/kotlin/com/simarel/vkbot/persistence/config/StatisticsConfig.kt) |

Агрегаты статистики хранятся в UTC (`user_hour_statistics.utc_date`/`utc_hour`): зона влияет только на
конвертацию выбранного бакета при чтении, поэтому смена `STATISTICS_TIMEZONE` меняет бакеты следующего
запроса без пересборки агрегатов
([ADR 2026-11-10-user-statistics-materialization](../adr/2026-11-10-user-statistics-materialization.md)).

## База данных и миграции

| Ключ | Значение по умолчанию | Эффект |
|---|---|---|
| `quarkus.datasource.db-kind` | `postgresql` | драйвер PostgreSQL (`quarkus-jdbc-postgresql`) |
| `quarkus.datasource.devservices.enabled` | `true` | поднять PostgreSQL в Docker в dev/test |
| `quarkus.datasource.jdbc.initial-size` | `2` | начальный размер пула Agroal |
| `quarkus.datasource.jdbc.min-size` | `2` | минимальный размер пула |
| `quarkus.datasource.jdbc.max-size` | `20` | максимальный размер пула |
| `quarkus.datasource.jdbc.acquisition-timeout` | `30s` | таймаут получения соединения |
| `quarkus.liquibase.migrate-at-start` | `true` | применять changesets при старте |
| `quarkus.liquibase.change-log` | [`db/changelog/db.changelog-master.yaml`](../../src/persistence/src/main/resources/db/changelog/db.changelog-master.yaml) | master-чейнджлог ([`src/persistence/src/main/resources/db/changelog/`](../../src/persistence/src/main/resources/db/changelog)) |

В prod DevServices выключены автоматически (они живут только в dev/test), поэтому соединение задаётся
через `QUARKUS_DATASOURCE_JDBC_URL`, `QUARKUS_DATASOURCE_USERNAME`, `QUARKUS_DATASOURCE_PASSWORD`
(стандартное отображение env → `quarkus.datasource.*`).

## RabbitMQ и очереди

[`application.yml`](../../src/app/src/main/resources/application.yml) задаёт только DevServices (`quarkus.rabbitmq.devservices.image-name: rabbitmq:latest`);
в prod параметры коннектора SmallRye RabbitMQ (`rabbitmq-host`, `rabbitmq-port`, `rabbitmq-username`,
`rabbitmq-password`) задаются конфигурацией/переменными окружения — в текущем [`application.yml`](../../src/app/src/main/resources/application.yml) их нет,
это делает деплой.

Очереди (`mp.messaging.*`, [`application.yml:134-228`](../../src/app/src/main/resources/application.yml#L134-L228)):

| Канал | Тип | Exchange / queue | Особенности |
|---|---|---|---|
| `all-events-queue` | incoming | `all-events` / `queue` | DLX `retry-5s-exchange` |
| `retry-5s-queue` … `retry-1h-queue` | incoming | `retry-*` / `retry-*` | TTL 5s/30s/1m/15m/1h, DLX обратно в `all-events` |
| `dlq-final-queue` | incoming | `dlq-final` | без TTL, ручной разбор |
| `events-exchange` | outgoing | `all-events` | публикация событий, routing key = имя события |
| `retry-*-out`, `dlq-final-out` | outgoing | соответствующие exchange | перекладывание при retry |

`dlq.levels[]` ([`application-queues.yml:1-32`](../../src/app/src/main/resources/application-queues.yml#L1-L32)) связывает уровень retry с очередью и TTL; читается
[`infrastructure/config/DlqConfig.kt:6-16`](../../src/infrastructure/src/main/kotlin/com/simarel/vkbot/infrastructure/config/DlqConfig.kt#L6-L16) и используется [`EventDispatcher.kt:25-26,90-111`](../../src/infrastructure/src/main/kotlin/com/simarel/vkbot/infrastructure/mq/adapter/input/EventDispatcher.kt).

`smallrye.messaging.observation.enabled: true` ([`application.yml:230-233`](../../src/app/src/main/resources/application.yml#L230-L233)) включает наблюдаемость брокера.

## REST-клиенты и LLM

| Ключ | Значение | Эффект |
|---|---|---|
| `quarkus.rest-client.scope` | `jakarta.inject.Singleton` | один клиент на приложение |
| `quarkus.rest-client.logging.scope` | `request-response` | логирование запрос/ответ всех REST-клиентов (INFO, тело ≤100 символов, `Authorization`/`Cookie` маскируются) |
| `quarkus.rest-client.vk.url` | `https://api.vk.ru/method` | база VK API (`configKey = "vk"`), в том числе для `groups.getLongPollServer` |
| `quarkus.rest-client.vane.url` | `${VANE_URL}` | база Vane (`configKey = "vane"`); обязательна |
| `quarkus.rest-client.vane.connect-timeout` | `30000` | таймаут соединения Vane |
| `quarkus.rest-client.vane.read-timeout` | `120000` | таймаут чтения Vane |
| `quarkus.langchain4j.openai.base-url` | `${AI_BASE_URL}` | корень OpenAI-совместимого API вместе с `/v1`; без него приложение не стартует |
| `quarkus.langchain4j.openai.api-key` | `${AI_API_KEY:dummy}` | ключ авторизации; дефолт `dummy` `llama-server` без `--api-key` игнорирует |
| `quarkus.langchain4j.openai.max-retries` | `2` | повторы после первой попытки — три попытки провайдера на вызов |
| `quarkus.langchain4j.openai.chat-model.model-name` | `${AI_CHAT_MODEL}` | имя chat-модели для ответа, саммаризации и OCR |
| `quarkus.langchain4j.chat-model.provider` | `openai` | build-time выбор провайдера chat-модели; с двумя LangChain4j-расширениями обязателен, иначе сборка падает на ambiguity |
| `quarkus.langchain4j.decision-model.provider` | `ollama` | build-time выбор провайдера decision-модели; второй обязательный ключ выбора |
| `quarkus.langchain4j.ollama.base-url` | `${DECISION_URL}` | голый корень System One-сервера `llama-server` (без `/v1`, без `/v1/systemone`); `DECISION_URL` обязателен, дефолта нет; расширение дописывает `v1/systemone` |
| `quarkus.langchain4j.ollama.timeout` | `5s` | таймаут HTTP-вызова decision-модели (дефолт расширения — `10s`) |
| `quarkus.langchain4j.ollama.decision-model.model-id` | `decision` | `model-id: decision` — имя модели в теле запроса; дефолт расширения `nimble`, сервер поле `model` игнорирует |
| `decision.spam-threshold` | `${DECISION_SPAM_THRESHOLD:0.9}` | порог спама: `spamProbability >= threshold` даёт спам-уведомление; читает `IsSpamCommandImpl` |
| `decision.spam-reply.enabled` | `${DECISION_SPAM_REPLY_ENABLED:true}` | kill-switch спам-ветки decision-этапа: `false` гасит только спам-уведомление; вызов decision-модели и PII-egress спам/jailbreak-этапа останавливают только оба ключа `false`. Интент-вызов после `requiredAnswer=true` не гаснет и отправляет нормализованный текст в System One (PII, ADR 2026-11-08-decision-model-langchain4j, ADR 2026-11-09-decision-runtime-spam-policy); читает `MessageReceivedUsecaseInput` |
| `decision.jailbreak-threshold` | `${DECISION_JAILBREAK_THRESHOLD:0.85}` | порог попытки взлома ИИ: `jailbreakProbability >= threshold` даёт jailbreak-уведомление; читает `IsJailbreakCommandImpl` |
| `decision.jailbreak-reply.enabled` | `${DECISION_JAILBREAK_REPLY_ENABLED:true}` | kill-switch jailbreak-ветки decision-этапа: `false` гасит только jailbreak-уведомление; читает `MessageReceivedUsecaseInput` |

LLM/LangChain4j: провайдер — OpenAI-совместимый endpoint, в деплое — llama.cpp (`llama-server`); ADR 2026-11-05-llm-provider-vllm-openai. Кроме провайдера в
production-конфиге `quarkus.langchain4j.*` заданы логирование и трейсинг (`log-requests: true`,
`log-responses: true`, `tracing.include-prompt/completion`, [`application.yml`](../../src/app/src/main/resources/application.yml)).
Ловушка миграции: `base-url` — корень OpenAI API вместе с `/v1`, расширение само дописывает
`/chat/completions`; у прежнего провайдера это был голый корень сервера. DevServices LLM больше не
поднимают. В тестах ключи провайдера заданы в [`src/app/src/test/resources/application.yaml:26-37`](../../src/app/src/test/resources/application.yaml#L26-L37) и
[`src/app/src/test/resources/application-integration-test.yaml:92-104`](../../src/app/src/test/resources/application-integration-test.yaml#L92-L104), а HTTP-граница подменяется в [`WireMockTestResource.kt:24-34`](../../src/app/src/test/kotlin/com/simarel/vkbot/integration/WireMockTestResource.kt#L24-L34)
(`base-url` = `baseUrl()/v1`).

Decision-модель ([ADR 2026-11-08-decision-model-langchain4j](../adr/2026-11-08-decision-model-langchain4j.md),
[ADR 2026-11-09-decision-runtime-spam-policy](../adr/2026-11-09-decision-runtime-spam-policy.md),
[ADR 2026-11-10-decision-jailbreak-detection](../adr/2026-11-10-decision-jailbreak-detection.md),
[ADR 2026-11-10-jailbreak-rubric-and-threshold](../adr/2026-11-10-jailbreak-rubric-and-threshold.md)) — второй LangChain4j-провайдер:
`decision-model.provider: ollama`, `DECISION_URL` — голый корень System One-сервера `llama-server`, `timeout: 5s`,
`model-id: decision`. Расширение само дописывает `v1/systemone`; `api-key` не нужен. Клиент вызывается
из runtime в `MessageReceivedUsecaseInput` в два этапа. Decision-этап: для сообщения человека в групповом
чате при включённой хотя бы одной ветке (`decision.spam-reply.enabled` или
`decision.jailbreak-reply.enabled`) — четыре вопроса (`spam`, `class`, `intent`, `jailbreak`) одним
`POST /v1/systemone`; при `spamProbability >= decision.spam-threshold` бот отвечает спам-уведомлением,
иначе при `jailbreakProbability >= decision.jailbreak-threshold` — уведомлением о попытке взлома ИИ; оба
уведомления останавливают обработку, приоритет у спама. Kill-switch гасит ветку реакции, а не вопрос:
decision-этап вызывается при включённой хотя бы одной ветке и останавливается только когда оба ключа
`false`. Интент-этап: после `requiredAnswer=true`, если анализа ещё нет (личный чат, обе ветки `false`),
— ровно один вызов с теми же четырьмя вопросами (после fail-open decision-этапа — ровно одна
дополнительная попытка, всего два вызова); нормализованный текст уходит в System One,
спам/jailbreak-kill-switch'и его не гасят. Недоступность
decision-сервера в runtime даёт fail-open: WARNING без текста сообщения и без throwable (только `peerId`
и класс исключения), сообщение обрабатывается как раньше, исключение в брокер не уходит.
Провайдерские ключи `quarkus.langchain4j.ollama.log-requests/log-responses` **не добавлены**.
Decision-логи **включены** наследованием глобального `true`: у ollama-конфига дефолт
`@WithDefault("${quarkus.langchain4j.log-requests}")`/`...log-responses`, а рекордер читает
`firstOrDefault(false, decision-model.*, ollama.*)`; поэтому нормализованный текст и ответ модели
логируются на INFO и экспортируются по OTLP — это и есть решение Q1=B (PII, см. §«PII и логи»).
Выключение — отдельное решение (провайдерские `log-requests: false` + `log-responses: false`).
`cause.message` (тело HTTP-ошибки) не логировать выше DEBUG. В тестах заданы dummy `base-url: http://localhost:8089` и
`model-id: test-decision`, а `WireMockTestResource` подменяет `base-url` на `baseUrl()`.
`DECISION_URL` — обязательное значение контракта деплоя; поведение старта без переменной этой задачей
**не проверялось**, поэтому здесь не утверждается, что старт без неё проходит (named gap ADR 2026-11-08-decision-model-langchain4j).
Деплой выставляет переменную вручную, первый деплой проверяет позитивную половину (переменная задана →
ключ резолвится); наблюдение M-1 — `impl.md` board-task `decision-integration`.

### PII и логи — канон (решение Q1=B)

Проект по дизайну обрабатывает переписку через LLM: текст сообщений, промпты, ответы и производные значения
(профиль, факты, сводки) покидают процесс. `quarkus.langchain4j.log-requests/log-responses: true` +
`tracing.include-prompt/completion: true` ([`application.yml:98-103`](../../src/app/src/main/resources/application.yml#L98-L103)) пишут промпт и ответ на INFO;
`quarkus.otel.logs.enabled: true`, `logs.level: INFO` ([`application.yml:74-77`](../../src/app/src/main/resources/application.yml#L74-L77)) экспортируют INFO-логи по
OTLP. Тот же INFO-канал получает тела REST-запросов/ответов (`quarkus.rest-client.logging.scope:
request-response`, [`application.yml:84-85`](../../src/app/src/main/resources/application.yml#L84-L85), тело ≤100 символов): исходящий текст `messages.send` и начало
промптов видны и без LangChain4j-логов; `Authorization`/`Cookie` маскируются дефолтом
`RestClientsConfig.RestClientLoggingConfig`, поэтому токены и секреты в логи не попадают.
Decision-логи наследуют глобальный `true` (provider-ключи `ollama.log-requests/log-responses` не добавлены);
проверка — `DecisionModelIntegrationTest` (`decision model logging inherits the global log flags`).

Свой код выше DEBUG пишет только id (`peerId`/`userId`/`messageId`), счётчики, номер попытки и простое имя
класса исключения. Исключения: [`EventDispatcher.kt:89`](../../src/infrastructure/src/main/kotlin/com/simarel/vkbot/infrastructure/mq/adapter/input/EventDispatcher.kt#L89) — ERROR с полным payload на неизвестном routing key;
[`EventDispatcher.kt:82`](../../src/infrastructure/src/main/kotlin/com/simarel/vkbot/infrastructure/mq/adapter/input/EventDispatcher.kt#L82), [`LongPollRunner.kt:131`](../../src/receiver/src/main/kotlin/com/simarel/vkbot/receiver/adapter/input/vk/LongPollRunner.kt#L131), [`SummarizationAiAdapter.kt:33`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/adapter/output/ai/summarization/SummarizationAiAdapter.kt#L33),
[`ProcessSummaryCommandImpl.kt:99-103`](../../src/ai/src/main/kotlin/com/simarel/vkbot/ai/command/summary/ProcessSummaryCommandImpl.kt#L99-L103), [`GenerateGreetingTextCommand.kt:48`](../../src/greetings/src/main/kotlin/com/simarel/vkbot/greetings/command/text/GenerateGreetingTextCommand.kt#L48),
[`RunDailyGreetingsUsecase.kt:34-38,57-61`](../../src/greetings/src/main/kotlin/com/simarel/vkbot/greetings/usecase/RunDailyGreetingsUsecase.kt) — throwable или `e.message`; [`VkUserProfileTable.kt:91-96`](../../src/persistence/src/main/kotlin/com/simarel/vkbot/persistence/adapter/output/persistence/jooq/VkUserProfileTable.kt#L91-L96) —
невалидный `birth_date`; TRACE-декораторы ([`CommandLoggingDecorator.kt:17-25`](../../src/infrastructure/src/main/kotlin/com/simarel/vkbot/infrastructure/decorator/logging/CommandLoggingDecorator.kt#L17-L25),
[`UsecaseLoggingDecorator.kt:17-25`](../../src/infrastructure/src/main/kotlin/com/simarel/vkbot/infrastructure/decorator/logging/UsecaseLoggingDecorator.kt#L17-L25)) сериализуют весь request/response, но TRACE не включён. Новых sink'ов и
повторных PII-абзацев не добавлять — ссылаться сюда.

Long Poll использует тот же `configKey = "vk"` для `groups.getLongPollServer`, а `a_check` уходит на
динамический `server` из ответа через `RestClientBuilder.baseUri`. Таймаут чтения клиента — 60 с: при
`wait=25` VK держит соединение до 25 секунд, и меньший таймаут рвал бы холостой ответ.

## OpenTelemetry

| Ключ | Значение | Эффект |
|---|---|---|
| `quarkus.otel.logs.enabled` | `true` | экспорт логов по OTLP |
| `quarkus.otel.logs.level` | `INFO` | минимальный уровень экспортируемых логов |
| `quarkus.otel.metrics.enabled` | `true` | экспорт метрик |
| `quarkus.otel.traces.enabled` | `true` | экспорт трейсов |

Эндпоинт OTLP по умолчанию — `http://localhost:4317`; без коллектора в логах видны ошибки экспорта
(наблюдалось в тестах). Prometheus-реестр не подключён, `/metrics` нет.

## Мёртвые и неподключённые ключи

| Ключ | Почему мёртвый |
|---|---|
| `circuit-breaker.vk-profile` ([`application.yml:236-240`](../../src/app/src/main/resources/application.yml#L236-L240)) | ни одной аннотации `@CircuitBreaker`/`@Retry` в коде нет; ключ никем не читается |
| `summary.system-prompt` | не читается, см. выше |

## Профили и тестовая конфигурация

- Production-профилей `%dev`/`%prod` в [`src/app/src/main/resources`](../../src/app/src/main/resources) нет. Есть `%test` в
  [`src/app/src/test/resources/application.yml`](../../src/app/src/test/resources/application.yml) (`hibernate-orm.enabled: false`, `liquibase.enabled: false`,
  `greetings.cron: disabled`, `vk.inbox.cleanup-cron: off`, `summary.enabled-chats: 1,2,3`).
- [`src/app/src/test/resources/application.yaml`](../../src/app/src/test/resources/application.yaml) — базовая тестовая конфигурация: `vk.group.id`,
  `vk.longpoll.enabled` (у `InitTest` опрос выключен — `vk.longpoll.enabled: false`), `vk.bot.*`,
  `summary.enabled-chats: 1,2,3`, `greetings.cron: disabled`, `vk.inbox.cleanup-cron: off`, DevServices вкл., observability off,
  `vane.url: http://localhost:8075`.
- [`src/app/src/test/resources/application-integration-test.yaml`](../../src/app/src/test/resources/application-integration-test.yaml) — профиль `integration-test`: RabbitMQ 3.12
  DevServices (shared, timeout 120s), PostgreSQL DevServices с `SELECT 1`, graceful shutdown, `auto-bind-exchange: false`
  для всех каналов, LangChain4j DevServices off (LLM мокается WireMock), Liquibase вкл.; опрос Bots Long Poll
  включается для `VkLongPollIntegrationTest`; `greetings.cron: disabled` и `vk.inbox.cleanup-cron: off` —
  расписания в тестах не срабатывают.
- [`src/testing/test-common/src/main/resources/application.yaml`](../../src/testing/test-common/src/main/resources/application.yaml) — общие значения для модульных тестов:
  `vk.group.id`, `vk.longpoll.enabled: false`, `vk.api.*`, `vk.bot.*`, DevServices off, observability off,
  `vane.url`.

## Health

Расширение `quarkus-smallrye-health` подключено ([`src/app/build.gradle.kts:37`](../../src/app/build.gradle.kts#L37)), кастомных эндпоинтов нет —
действуют умолчания Quarkus: `/q/health`, `/q/health/ready`, `/q/health/live`. Путей `/health` и `/metrics` нет.
Messaging-проверка SmallRye Reactive Messaging исключает шесть retry/DLQ-каналов ключом
`quarkus.messaging.health.<channel>.enabled: false` (`retry-5s-queue`, `retry-30s-queue`, `retry-1m-queue`,
`retry-15m-queue`, `retry-1h-queue`, `dlq-final-queue`; [`application.yml:119-132`](../../src/app/src/main/resources/application.yml#L119-L132)): они объявлены ради TTL/DLX
и downstream-консьюмера не имеют, без исключения проверка помечает их `[KO]` (`SRMSG00208: has no
downstreams`) и эндпоинты отдают 503 DOWN. `all-events-queue` остаётся под проверкой — у него есть консьюмер
`EventDispatcher.dispatch`. `HealthTest` проверяет 200 UP на всех трёх эндпоинтах; подробности —
[`deployment.md`](./deployment.md), раздел «Health и наблюдаемость».

## jOOQ codegen (выключен)

`./gradlew :src:persistence:generateJooq` существует, но выполняется только при заданном `JOOQ_JDBC_URL`
([`src/persistence/build.gradle.kts:89-125`](../../src/persistence/build.gradle.kts#L89-L125), `onlyIf { System.getenv("JOOQ_JDBC_URL") != null }`).
Переменные: `JOOQ_JDBC_URL`, `JOOQ_JDBC_USER`, `JOOQ_JDBC_PASSWORD`. Генерация не нужна для сборки:
таблицы описаны вручную в [`persistence/adapter/output/persistence/jooq/Tables.kt:6-178`](../../src/persistence/src/main/kotlin/com/simarel/vkbot/persistence/adapter/output/persistence/jooq/Tables.kt#L6-L178).

## Секреты

В репозитории нет ни одного секрета. Обязательные env для prod: `VK_GROUP_ID`, `VK_API_TOKEN`,
`VK_BOT_ID`, `VANE_URL`, `AI_BASE_URL`, `AI_CHAT_MODEL`, `QUARKUS_DATASOURCE_JDBC_URL`,
`QUARKUS_DATASOURCE_USERNAME`, `QUARKUS_DATASOURCE_PASSWORD`; опциональные — `AI_API_KEY` (дефолт
`dummy`), `VK_BOT_MENTION`, `VK_LONGPOLL_ENABLED` (дефолт `true`),
`USER_ANSWER_SYSTEM_PROMPT`, `SUMMARY_SYSTEM_PROMPT`, `OCR_SYSTEM_PROMPT`, `AI_GREETING_SYSTEM_PROMPT`,
`NEWS_DIGEST_SYSTEM_PROMPT`, `AI_PROFILE_SYSTEM_PROMPT`, `SUMMARY_THRESHOLD`, `SUMMARY_BATCH_SIZE`, `GREETINGS_CRON` (дефолт
`0 0 0 * * ?`; `off`/`disabled` выключает расписание), `GREETINGS_TIMEZONE` (дефолт `Europe/Minsk`),
`VK_INBOX_LEASE_TTL` (дефолт `40s`), `VK_INBOX_STANDBY_PAUSE` (дефолт `2s`), `VK_INBOX_RETENTION` (дефолт
`24h`), `VK_INBOX_CLEANUP_CRON` (дефолт `0 0 * * * ?`; `off`/`disabled` выключает очистку).
`VK_SECRET` и `VK_CONFIRMATION_CODE` удалены вместе с Callback-эндпоинтом (ADR 2026-11-05-bots-long-poll-transport).
Для RabbitMQ prod-параметры коннектора задаёт деплой (см. выше).
