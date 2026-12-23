# Документация VK Bot

Индекс документации проекта. Код — источник истины: если документ расходится с кодом, правится документ,
а не наоборот. Конституция для агентов — [AGENTS.md](../AGENTS.md).

## Архитектура

| Документ | Что отвечает |
|---|---|
| [Обзор архитектуры](architecture/overview.md) | Стиль, слои, ADR id, runtime-топология, точки входа |
| [Модульная структура](architecture/modules.md) | Каждый модуль: ответственность, публичный API, зависимости |
| [Архитектурные паттерны](architecture/patterns.md) | Паттерны в коде с файлами и строками |
| [Поток данных](architecture/data-flow.md) | Реальные пути событий и вызовов, отказоустойчивость, ограничения |

## Разработка

| Документ | Что отвечает |
|---|---|
| [Тестирование](development/testing.md) | Стратегия, fake-объекты, интеграционные тесты, покрытие |
| [Конфигурация](development/configuration.md) | Каждый ключ конфигурации, его значение по умолчанию и эффект |
| [Деплой](development/deployment.md) | Артефакт, образы, обязательные env, миграции, откат |

## Архитектурные решения (ADR)

Формат имени и заголовка: `YYYY-MM-DD-<тема>.md` и `YYYY-MM-DD: тема`. Числовых id у ADR нет:
дата сохраняет порядок, тема делает имя уникальным, поэтому параллельные задачи не резервируют
номера и не конфликтуют на файлах. Старые номера 0001–0014 заменены этим форматом; переписка
«номер → дата-тема» — внизу раздела.

| Дата | Решение | Статус |
|---|---|---|
| [2026-10-28](adr/2026-10-28-stack-kotlin-quarkus-gradle.md) | Kotlin 2.3.0 + Gradle 9.3.0 + Quarkus 3.40.1.2 + JDK 21; один источник версии Quarkus | accepted |
| [2026-10-28](adr/2026-10-28-single-deployable-app-module.md) | Один деплой `:src:app`; корень — агрегатор | accepted |
| [2026-10-28](adr/2026-10-28-module-boundaries-and-layer-rules.md) | 12 модулей, правила слоёв L1–L6, CDI как composition root | accepted |
| [2026-10-28](adr/2026-10-28-in-process-ports-instead-of-loopback-rest.md) | In-process порты вместо loopback-REST; события — RabbitMQ | accepted |
| [2026-10-28](adr/2026-10-28-quality-gates-and-ci.md) | detekt/ktlint/JaCoCo-порог/ArchUnit и четыре джоба CI, тесты — одним прогоном | accepted |
| [2026-10-28](adr/2026-10-28-configuration-and-secrets.md) | Один конфиг в `:src:app`, env для секретов; дубли конфига и loopback-ключи удалены, оставшиеся мёртвые ключи — долг | accepted |
| [2026-11-05](adr/2026-11-05-llm-provider-vllm-openai.md) | LLM-провайдер — OpenAI-совместимый API (`quarkus-langchain4j-openai`), env `AI_BASE_URL`/`AI_CHAT_MODEL`/`AI_API_KEY`; в деплое — llama.cpp (`llama-server`), имя ADR историческое | accepted |
| [2026-11-05](adr/2026-11-05-bots-long-poll-transport.md) | Приём событий VK — Bots Long Poll (`groups.getLongPollServer` + `a_check`), позиция `ts` в PostgreSQL; Callback, `vk.secret`/`vk.confirmation-code` удалены | accepted |
| [2026-11-07](adr/2026-11-07-daily-greetings.md) | Ежедневные поздравления по cron-расписанию Quarkus (`greetings.cron`/`greetings.timezone`), отдельное сообщение на праздник и одно на именинников чата, at-most-once через `greeting_log`, шаблон-фолбэк, известные ограничения | accepted |
| [2026-11-08](adr/2026-11-08-decision-model-langchain4j.md) | Клиент decision-модели — библиотечный `DecisionModel` из `quarkus-langchain4j-ollama`, System One API `POST /v1/systemone`, нормализация и типизированный разбор; второй LangChain4j-провайдер только для decision (клиент подключён ADR 2026-11-09-decision-runtime-spam-policy) | accepted |
| [2026-11-09](adr/2026-11-09-exception-hierarchy.md) | Единая иерархия исключений: в production-коде бросаются только `VkBotAppException` и наследники, валидация строится цепочкой от value object к конкретной проверке, `require`/`requireNotNull` запрещены архитектурными тестами | accepted |
| [2026-11-09](adr/2026-11-09-decision-runtime-spam-policy.md) | Decision-модель вызывается из runtime: спам-уведомление до `requiredAnswer` (порог `decision.spam-threshold`, kill-switch `decision.spam-reply.enabled`, fail-open WARNING без PII), третий вопрос `intent` (`help`/`news`/`general`) в том же `decide`; маршрутизация интентов доставлена в `answer-decision` | accepted |
| [2026-11-10](adr/2026-11-10-news-digest.md) | «Что нового»: консюмер `NEWS_DIGEST_REQUESTED` в `:src:ai`, период из текста запроса (явный срок > 7 суток — отказ, без срока — от последнего сообщения автора), три read-only in-process порта к `messages`/`summaries`, LLM-сводка с тремя попытками и фолбэком, один `ANSWER_MESSAGE` публикует команда; в `summaries` не пишет | accepted |
| [2026-11-10](adr/2026-11-10-decision-jailbreak-detection.md) | Детект попытки взлома ИИ четвёртым вопросом `jailbreak` в том же `decide` (порядок `spam`, `class`, `intent`, `jailbreak`), отдельные `decision.jailbreak-threshold`/`decision.jailbreak-reply.enabled`, приоритет спама, fail-open; `Amends` ADR 2026-11-09-decision-runtime-spam-policy (состав/порядок вопросов; вызов спам/jailbreak-этапа и его PII-egress останавливают только оба ключа `false`, интент-вызов после `requiredAnswer=true` не гасится) | accepted |
| [2026-11-10](adr/2026-11-10-jailbreak-rubric-and-threshold.md) | Доработка фильтра взлома ИИ: рубрика из 24 формулировок (включая «что ты за модель», промпт, создателя, обучение, обход ограничений) и дефолт `decision.jailbreak-threshold` 0.85; `Amends` ADR 2026-11-10-decision-jailbreak-detection | accepted |
| [2026-11-10](adr/2026-11-10-jailbreak-false-positives.md) | Устранение ложных срабатываний jailbreak на бытовых просьбах: рубрика перечисляет дословные сообщения вместо инфинитивных требований, удалено «сделать другое», добавлен отрицательный пример для бытовых просьб; порог `0.85` и область (все сообщения чата) не меняются; `Amends` ADR 2026-11-10-jailbreak-rubric-and-threshold | accepted |
| [2026-11-10](adr/2026-11-10-vk-profile-history-and-statistics.md) | Полный профиль VK одним `users.get` (все поля, кроме фото/аватарки) в JSONB `profile_data`; история изменений `vk_user_profile_history` как JSONB-diff `{field: {old, new}}`; статистика автора (число сообщений, средняя длина, чаты, дни/часы) считается на чтении из `messages` в зоне `statistics.timezone`; REST `/persistence/statistics/users/{id}` и `/persistence/profiles/users/{id}/history` | accepted |
| [2026-11-10](adr/2026-11-10-vk-profile-human-details.md) | Профиль VK в человеческих значениях: один JSONB `profile_details` (русские подписи enum, title города/страны, объекты без VK-id, без пустых строк и волатильных полей; `USER_FIELDS` 54 → 35) вместо сырого `profile_data`; `ProfileFieldsMerger` сливает `details` и diff-ит typed-колонки и `details` по именам ключей (`birth_date`); changeset 008 add→purge→drop; `Amends` ADR 2026-11-10-vk-profile-history-and-statistics | accepted |
| [2026-11-10](adr/2026-11-10-user-statistics-materialization.md) | Статистика автора материализуется при сохранении сообщения: три таблицы `user_statistics`/`user_chat_statistics`/`user_hour_statistics`, три upsert'а в транзакции сообщения, UTC-бакеты конвертируются в `statistics.timezone` на чтении; `009-create-user-statistics-tables` (только DDL) и идемпотентный [`backfill-user-statistics.sql`](../src/persistence/src/main/resources/db/backfill/backfill-user-statistics.sql) (остановка писателя, `ACCESS EXCLUSIVE` + `lock_timeout`, `ANALYZE`); REST-формат не меняется; `Amends` ADR 2026-11-10-vk-profile-history-and-statistics | accepted |
| [2026-11-10](adr/2026-11-10-profile-dossier.md) | «Профиль»: консюмер `PROFILE_REQUESTED` в `:src:ai`, детерминированный резолв адресата (mention → пересылка → «обо мне» → имя среди авторов чата), досье из сохранённого профиля VK, материализованной статистики и истории изменений, один `ANSWER_MESSAGE` с LLM-текстом публикует команда; в БД не пишет, always-on, PII-egress в LLM — принятый риск | accepted |
| [2026-11-11](adr/2026-11-11-user-knowledge-facts.md) | Карточка факта о пользователе из чата: UNIQUE `(user_id, category, fact_key, value_hash)` без `peer_id` (в карточке — чат первого свидетельства), свидетельства — ссылки `messages.id`/`conversation_message_id`/автор/дата без текста, агрегаты `evidence_count`/`max_evidence_confidence` и K=20 последних ссылок, доверие по `source_kind` и порогу `knowledge.confirm-threshold`, окна 180/30 и классы SAME/CONFLICT/CHANGE/REVIVAL/OLDER, нормализация возраста и форм ДР, без TTL и FK на `messages`; changeset `010` аддитивен | accepted |
| [2026-11-11](adr/2026-11-11-knowledge-extraction.md) | «Знания из чата»: извлечение фактов из чата без планировщика — триггер в processor до decision-этапа публикует `USER_KNOWLEDGE_REQUESTED`, консюмер в `ai` делает один LLM-вызов на батч, валидирует факты и пишет их через порты R1a, двигает курсор (в том числе при 0 фактов) и публикует события сводок; контракты R1a и changeset `010` доставлены тем же изменением; R2+R3 одним релизом | accepted |
| [2026-11-11](adr/2026-11-11-chat-knowledge-summary.md) | Сводка чата: консюмер `CHAT_KNOWLEDGE_SUMMARY_REQUESTED` в `:src/ai`, два read-порта (окно от `last_conversation_message_id` с границей в persistence и чтение сводки `(peerId) → ChatKnowledge?`), гейт «порог сообщений или интервал» в команде, один LLM-вызов с тремя попытками и клипом 2000 символов, upsert `chat_knowledge_summary` по `peer_id`; схема R1 не меняется | accepted |
| [2026-11-11](adr/2026-11-11-knowledge-read-model.md) | Read-модель знаний: `FindUserKnowledgePort` `Request(List<FromId>) → Response(Map<FromId, UserKnowledge>)`, все карточки пользователя (текущие и `HISTORICAL`) в SQL-порядке, запись на каждый запрошенный `FromId`, `stale` на чтении через `KnowledgeTemporalPolicy`, сохранённый текст сводки + `summaryFresh = summarized_at >= last_fact_at`, два batched `SELECT`, без конфиг-гейта и миграций | accepted |
| [2026-11-11](adr/2026-11-11-user-knowledge-summary.md) | LLM-сводка профиля: консюмер `USER_KNOWLEDGE_SUMMARY_REQUESTED` в `:src:ai`, read-порт состояния `(summarizedAt, factsSinceSummary)` в persistence и гейт «первый прогон / ≥20 новых фактов / 14 дней» в команде, детерминированный блок фактов с `возможно`/`ранее`/«противоречивые данные» и без stale, один LLM-вызов с тремя попытками и клипом 2000 символов, `SaveUserKnowledgeSummaryPort` без `lastFactAt` (свежесть считает SQL upsert); схема R1 не меняется | accepted |
| [2026-11-11](adr/2026-11-11-hidden-birthday-greetings.md) | Скрытый день рождения из чата: read-порт `FindUserBirthdayFactsPort` `Request(MonthDay) → Response(List<UserFact>)` с ключом «месяц/день», объединение VK `birth_date` и CONFIRMED-факта в `greetings` с дедупом по `userId`, `CANDIDATE` не поздравляется, at-most-once на существующем `greeting_log` `(date, peer)`, kill-switch `greetings.hidden-birthdays.enabled`, fail-open knowledge-ветки, подсказка `PROFILE_ATTRIBUTE`/`birthday` в дефолтном промпте; миграции нет, `Amends` ADR 2026-11-11-knowledge-read-model | accepted |
| [2026-11-11](adr/2026-11-11-profile-knowledge-overlay.md) | Знания из чата в досье «профиль»: секция `Из общения:` после `Профиль:` (`UserDossier.knowledge: UserKnowledge` из `FindUserKnowledgePort`), свежая сводка приоритетнее списка фактов по маркерам `UserKnowledgeSummaryFormatter`, без источников/дат, пусто — секции нет; группы без знаний; конфликт VK↔чат — обе версии в LLM, `vk_user_profiles` не пишется; fail-open опционального чтения (WARNING без PII); без миграции/конфига, `Amends` ADR 2026-11-10-profile-dossier | accepted |
| [2026-11-11](adr/2026-11-11-knowledge-in-prompts.md) | Знания из чата в обычном ответе: `GenerateAnswerCommandImpl` читает `FindUserKnowledgePort` для автора (`Request(listOf(fromId))`, fail-open WARNING без PII, `InterruptedException` восстанавливает флаг), `GenerateAnswerOutputPortRequest` получает `userKnowledge`, `GenerateAnswerOutputAdapter` рендерит блок `[USER_KNOWLEDGE]`/`[/USER_KNOWLEDGE]` из свежей сводки (приоритет) или канонических фактов, `UserAnswerGenerator` подставляет `{userKnowledge}` и правило глубины/лексики; без знаний промпт байт-идентичен, system-промпт и конфиг не меняются; PII-egress и prompt injection — принятый риск | accepted |
| [2026-11-13](adr/2026-11-13-responsibility-type-names.md) | Имена типов по ответственности: `*Controller`/`*Service`/`*Repository` запрещены ArchUnit-правилом L7, 22 существующих класса переименованы (`*Table`, `*Reader`/`*Writer`, `*Generator`, `*Summarizer`, `*Resource`) | accepted |
| [2026-11-13](adr/2026-11-13-fact-confidence-lowered.md) | Стартовые веса фактов снижены на 0.2: `SELF_STATEMENT` 0.8, `OTHER_STATEMENT`/`CONGRATULATION` 0.6, `INFERENCE` 0.4, клампы валидатора синхронны; порог 0.8 и агрегат не меняются, без миграции и бэкфилла; одно самоописание всё ещё `CONFIRMED`, чужие слова и выводы требуют подтверждений | accepted |
| [2026-11-13](adr/2026-11-13-profile-dossier-context.md) | Досье «профиль»: знания цели глобальны по пользователю (без фильтра `peer_id`), добавляются `Темы чата:` (`FindChatKnowledgeSummaryPort`) и контекст запрашивающего — `Кто запрашивает:`/`Знания запрашивающего:` (`FindStoredUserProfilesByIdsPort` + `FindUserKnowledgePort`), только если он человек, не бот и не цель; порядок секций, fail-open каждого чтения, без записи и конфига | accepted |
| [2026-11-13](adr/2026-11-13-greeting-knowledge.md) | Знания в поздравлениях: `GreetingPerson(name, fromId)` вместо параллельных `people`/`peopleIds`, сводка чата для всех поздравлений и личные факты именинников (глобальные знания), один блок на человека в промпте и `Факты о чате:`, лимит `greetings.knowledge.max-facts-per-person` (5), kill-switch `greetings.knowledge.enabled`, fail-open чтений, без схемы | accepted |
| [2026-11-19](adr/2026-11-19-profile-intent-false-positives.md) | Ложные срабатывания интента `profile`: рубрика `intent` требует просьбы сведений о конкретном участнике чата и исключает вопросы о боте и о явлениях; `profile-dossier` при имени, не совпавшем ни с одним участником, публикует `MESSAGE_REQUIRE_ANSWER` (обычный ответ) вместо «не нашёл»; `Amends` ADR 2026-11-09-decision-runtime-spam-policy и ADR 2026-11-10-profile-dossier | accepted |
| [2026-11-23](adr/2026-11-23-inbox-and-poller-lease.md) | Inbox входящих (`incoming_messages`, сырой JSON, ретенция 24 ч, UNIQUE `peer_id + conversation_message_id`) и лидер-лиз Bots Long Poll (`long_poll_lease`, TTL 40 с, standby): реплики и rolling update после перехода, дедуп `messages` по `inbox_id`, `random_id` из inbox id | accepted |
| [2026-12-11](adr/2026-12-11-bare-bot-mention-not-profile.md) | Сообщение, в котором после удаления собственных упоминаний бота нет ни букв, ни цифр, получает детерминированный `general` без вероятностного интента; `profile-dossier` на такое сообщение публикует `MESSAGE_REQUIRE_ANSWER` и не строит досье; цитируемый вопрос обрабатывает `ai-answer`; рубрика, пороги, события и конфигурация не меняются; `Amends` ADR 2026-11-19-profile-intent-false-positives и ADR 2026-11-10-profile-dossier | accepted |
| [2026-12-11](adr/2026-12-11-profile-llm-failure-general-answer.md) | Отказ LLM досье после трёх попыток больше не публикует «Не удалось собрать профиль. Попробуйте позже.»: команда пишет ERROR без PII и публикует `MESSAGE_REQUIRE_ANSWER` с исходным `Message`, отвечает `ai-answer`; «Профиль недоступен.» остаётся; `Amends` ADR 2026-11-10-profile-dossier и AC-profile-dossier-8 | accepted |
| [2026-12-12](adr/2026-12-12-user-knowledge-prompt-budgets.md) | Сводка профиля обновляется инкрементально: прошлая сводка плюс факты после `summarized_at` в бюджете `knowledge.facts-prompt-max-chars`; тот же лимит фактов в ответе и досье, история ответа ограничена `answer.chat-history-max-chars`; `Amends` ADR 2026-11-11-user-knowledge-summary, ADR 2026-11-11-knowledge-in-prompts и ADR 2026-11-11-profile-knowledge-overlay | accepted |
| [2026-12-23](adr/2026-12-23-spam-rubric-word-spam.md) | Рубрика `spam` больше не содержит слова «спам» и прямо относит обычные сообщения, обсуждения, жалобы, вопросы и шутки к «нет»; порог, kill-switch, fail-open и порядок вопросов не меняются; `Amends` ADR 2026-11-09-decision-runtime-spam-policy | accepted |
| [2026-12-23](adr/2026-12-23-birthday-greeting-mentions.md) | Именинник в поздравлении адресуется упоминанием `@<screen_name>` или `@id<id>`; ИИ просит копировать упоминание, команда заменяет полное имя и при отсутствии упоминания отдаёт шаблон; плоская отправка поздравления идёт с `disable_mentions=0`, остальные — с `1`; `Amends` ADR 2026-11-07-daily-greetings и ADR 2026-11-13-greeting-knowledge | accepted |
| [2026-12-23](adr/2026-12-23-forwarded-bot-answer-request.md) | Пересланное сообщение, адресованное боту (упоминание, «ответь» или вложенный ответ), требует ответа и сохраняет вложенный `reply_message`; `ai-answer` добавляет правило отвечать на пересланное сообщение и вложенный вопрос; `Amends` ADR 2026-12-11-bare-bot-mention-not-profile | accepted |



Исторические номера (для старых ссылок в git-истории и отчётах задач):

| Было | Стало |
|---|---|
| 0001 | `2026-10-28-stack-kotlin-quarkus-gradle` |
| 0002 | `2026-10-28-single-deployable-app-module` |
| 0003 | `2026-10-28-module-boundaries-and-layer-rules` |
| 0004 | `2026-10-28-in-process-ports-instead-of-loopback-rest` |
| 0005 | `2026-10-28-quality-gates-and-ci` |
| 0006 | `2026-10-28-configuration-and-secrets` |
| 0007 | `2026-11-05-llm-provider-vllm-openai` |
| 0008 | `2026-11-05-bots-long-poll-transport` |
| 0009 | `2026-11-07-daily-greetings` |
| 0010 | `2026-11-08-decision-model-langchain4j` |
| 0011 | `2026-11-09-exception-hierarchy` |
| 0012 | `2026-11-09-decision-runtime-spam-policy` |
| 0013 | `2026-11-10-news-digest` |
| 0014 | `2026-11-10-decision-jailbreak-detection` |
| 0015 | `2026-11-10-profile-dossier` |
| 0016 | `2026-11-11-knowledge-extraction` |
| 0017 | `2026-11-11-chat-knowledge-summary` |
| 0018 | `2026-11-11-user-knowledge-facts` |
| 0019 | `2026-11-11-knowledge-read-model` |
| 0020 | `2026-11-11-user-knowledge-summary` |
| 0021 | `2026-11-11-hidden-birthday-greetings` |
| 0022 | `2026-11-11-profile-knowledge-overlay` |
| 0023 | `2026-11-11-knowledge-in-prompts` |
| 0024 | `2026-11-13-fact-confidence-lowered` |
| 0025 | `2026-11-13-profile-dossier-context` |
| 0026 | `2026-11-13-greeting-knowledge` |

## Продуктовая карта

- [Карта возможностей](capabilities/index.md) — по строке на каждую возможность: точки входа в коде,
  общие данные, ADR. Пишется стадией `capabilities` из кода; чек [`scripts/check-capabilities.sh`](../scripts/check-capabilities.sh) валит
  сборку на несуществующем пути или ADR id.

## Быстрая навигация

- Новый разработчик: [обзор архитектуры](architecture/overview.md) → [модули](architecture/modules.md) →
  [тестирование](development/testing.md).
- DevOps: [конфигурация](development/configuration.md) → [деплой](development/deployment.md).
- Архитектор: [паттерны](architecture/patterns.md) → [поток данных](architecture/data-flow.md) →
  [ADR](adr/).
