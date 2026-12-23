package com.simarel.vkbot.share.domain.vo

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

private const val BOT_ID = 9_000_001L
private const val BOT_MENTION = "@simarel"
private const val GROUP_ID = 232_142_875L

class MessageTextTest {

    @Test
    fun `of creates MessageText with valid value`() {
        // Given
        val value = "Hello, world!"

        // When
        val result = MessageText.of(value)

        // Then
        assertEquals(value, result.value)
        assertEquals(value, result.toString())
    }

    @Test
    fun `of throws ValidationException when value is null`() {
        // Given
        val value: String? = null

        // When & Then
        val result = MessageText.of(value)

        assertEquals("", result.value)
    }

    @Test
    fun `startsWith returns true when message starts with prefix`() {
        // Given
        val messageText = MessageText.of("Hello, world!")

        // When
        val result = messageText.startsWith("Hello")

        // Then
        assertTrue(result)
    }

    @Test
    fun `startsWith returns false when message does not start with prefix`() {
        // Given
        val messageText = MessageText.of("Hello, world!")

        // When
        val result = messageText.startsWith("World")

        // Then
        assertFalse(result)
    }

    @Test
    fun `contains returns true when message contains text`() {
        // Given
        val messageText = MessageText.of("Hello, world!")

        // When
        val result = messageText.contains("world")

        // Then
        assertTrue(result)
    }

    @Test
    fun `contains returns false when message does not contain text`() {
        // Given
        val messageText = MessageText.of("Hello, world!")

        // When
        val result = messageText.contains("universe")

        // Then
        assertFalse(result)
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
    fun `isBotMentionOnly returns true for a message that is only the bot mention`(value: String) {
        assertTrue(MessageText.of(value).isBotMentionOnly(BOT_ID, BOT_MENTION, GROUP_ID))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "",
            "   ",
            "@simarel привет",
            "@simarel, что нового?",
            "что ты знаешь о @simarel",
            "[id7600001|@pasha] @simarel",
        ],
    )
    fun `isBotMentionOnly returns false when the bot mention is part of a request`(value: String) {
        assertFalse(MessageText.of(value).isBotMentionOnly(BOT_ID, BOT_MENTION, GROUP_ID))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "@simarel",
            "привет @simarel",
            "[club232142875|@simarel]",
            "[id9000001|@bot]",
            "club232142875",
        ],
    )
    fun `mentionsBot returns true for every own mention form`(value: String) {
        assertTrue(MessageText.of(value).mentionsBot(BOT_ID, BOT_MENTION, GROUP_ID))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "",
            "привет",
            "[id7600001|@pasha]",
            "@pasha",
        ],
    )
    fun `mentionsBot returns false without an own mention`(value: String) {
        assertFalse(MessageText.of(value).mentionsBot(BOT_ID, BOT_MENTION, GROUP_ID))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "ответь",
            "Ответьте!",
            "@simarel ответь",
            "ответь, пожалуйста",
            "[club232142875|@simarel], ответь",
            "ответь на это",
        ],
    )
    fun `isBotReplyRequest returns true for a request to answer`(value: String) {
        assertTrue(MessageText.of(value).isBotReplyRequest(BOT_ID, BOT_MENTION, GROUP_ID))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "",
            "привет",
            "я ответил вчера",
            "@simarel что нового?",
        ],
    )
    fun `isBotReplyRequest returns false for ordinary messages`(value: String) {
        assertFalse(MessageText.of(value).isBotReplyRequest(BOT_ID, BOT_MENTION, GROUP_ID))
    }
}
