package com.simarel.vkbot.processor.command.resolveIntent

import com.simarel.vkbot.processor.domain.decision.MessageIntent
import com.simarel.vkbot.testfixtures.domain.FakeVoProvider
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

private const val BOT_ID = 9_000_001L
private const val BOT_MENTION = "@simarel"
private const val GROUP_ID = 232_142_875L

class ResolveMessageIntentCommandTest {

    @ParameterizedTest
    @CsvSource("/help", "' /help'", "'/help '", "/HELP", "/Помощь", "/помощь")
    fun `execute returns HELP for an exact slash command`(messageText: String) {
        assertEquals(MessageIntent.HELP, resolve(messageText))
    }

    @ParameterizedTest
    @CsvSource("/help что нового", "/help@simarel", "/HELP extra")
    fun `execute returns GENERAL for a help command with arguments`(messageText: String) {
        assertEquals(MessageIntent.GENERAL, resolve(messageText))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "@simarel",
            " @simarel ",
            "@SIMAREL",
            "@simarel!",
            "[club232142875|@simarel]",
            "[id9000001|@bot]",
            "[club232142875|@community]",
            "club232142875",
        ],
    )
    fun `execute returns GENERAL for a message that is only the bot mention`(messageText: String) {
        assertEquals(MessageIntent.GENERAL, resolve(messageText))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "@simarel привет",
            "@simarel, что нового?",
            "что ты знаешь о @simarel",
            "[id7600001|@pasha] @simarel",
        ],
    )
    fun `execute returns null when the bot mention is part of a request`(messageText: String) {
        assertNull(resolve(messageText))
    }

    @ParameterizedTest
    @CsvSource("!help", "/start", "help", "что ты умеешь", "''")
    fun `execute returns null for anything that is not a help command`(messageText: String) {
        assertNull(resolve(messageText))
    }

    private fun resolve(messageText: String): MessageIntent? = ResolveMessageIntentCommandImpl(
        botId = BOT_ID,
        botMention = BOT_MENTION,
        groupId = GROUP_ID,
    ).execute(
        ResolveMessageIntentCommand.ResolveMessageIntentRequest(FakeVoProvider.createMessageText(messageText)),
    ).intent
}
