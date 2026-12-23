package com.simarel.vkbot.share.domain.vo

private const val ID_KIND = "id"
private const val SPACE = " "
private const val LABEL_GROUP_INDEX = 3
private val STRUCTURED_MENTION_REGEX =
    Regex("\\[(id|club|public)(\\d+)\\|([^\\]]*)\\]", RegexOption.IGNORE_CASE)
private val ID_TOKEN_REGEX =
    Regex("(?<![\\p{L}\\p{N}])(id|club|public)(\\d+)(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
private val PUNCTUATION_TO_SPACE = Regex("[!?.,;:]+")
private val WHITESPACE_RUN = Regex("\\s+")
private val REPLY_REQUEST_REGEX = Regex("^(ответь|ответьте)(\\s+(пожалуйста|на это|на сообщение))*$")

@JvmInline
value class MessageText(val value: String) {
    companion object {
        fun of(value: String?): MessageText = MessageText(value ?: "")
    }

    fun startsWith(prefix: String): Boolean = value.startsWith(prefix)
    fun contains(text: String): Boolean = value.contains(text, ignoreCase = true)

    fun mentionsBot(botId: Long, botMention: String, groupId: Long): Boolean {
        if (value.isBlank()) {
            return false
        }
        return withoutBotMentions(value, botId, botMention, groupId) != value
    }

    fun isBotMentionOnly(botId: Long, botMention: String, groupId: Long): Boolean {
        if (value.isBlank()) {
            return false
        }
        return withoutBotMentions(value, botId, botMention, groupId).none { it.isLetterOrDigit() }
    }

    fun isBotReplyRequest(botId: Long, botMention: String, groupId: Long): Boolean {
        val withoutMention = withoutBotMentions(value, botId, botMention, groupId)
        if (withoutMention.isBlank()) {
            return false
        }
        val normalized = withoutMention.lowercase()
            .replace(PUNCTUATION_TO_SPACE, SPACE)
            .replace(WHITESPACE_RUN, SPACE)
            .trim()
        return REPLY_REQUEST_REGEX.matches(normalized)
    }

    override fun toString(): String = value
}

private fun withoutBotMentions(
    value: String,
    botId: Long,
    botMention: String,
    groupId: Long,
): String {
    val mention = botMention.trim()
    val withoutStructured = STRUCTURED_MENTION_REGEX.replace(value) { match ->
        val label = match.groupValues[LABEL_GROUP_INDEX]
        val target = isBotTarget(match.groupValues[1], match.groupValues[2], label, botId, mention, groupId)
        if (target) SPACE else match.value
    }
    val withoutTokens = ID_TOKEN_REGEX.replace(withoutStructured) { match ->
        val target = isBotTarget(match.groupValues[1], match.groupValues[2], null, botId, mention, groupId)
        if (target) SPACE else match.value
    }
    return mention
        .takeIf(String::isNotEmpty)
        ?.let { Regex(Regex.escape(it), RegexOption.IGNORE_CASE).replace(withoutTokens, SPACE) }
        ?: withoutTokens
}

private fun isBotTarget(
    kind: String,
    digits: String,
    label: String?,
    botId: Long,
    botMention: String,
    groupId: Long,
): Boolean {
    if (label != null && label.trim().equals(botMention, ignoreCase = true)) {
        return true
    }
    val value = digits.toLongOrNull() ?: return false
    return if (kind.equals(ID_KIND, ignoreCase = true)) value == botId else value == groupId
}
