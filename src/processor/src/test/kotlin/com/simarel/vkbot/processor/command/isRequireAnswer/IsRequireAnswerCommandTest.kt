package com.simarel.vkbot.processor.command.isRequireAnswer

import com.simarel.vkbot.share.domain.model.Message
import com.simarel.vkbot.share.domain.vo.FromId
import com.simarel.vkbot.share.domain.vo.PeerId
import com.simarel.vkbot.testfixtures.domain.FakeMessageProvider
import com.simarel.vkbot.testfixtures.domain.FakeVoProvider
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class IsRequireAnswerCommandTest {

    @Test
    fun `a private chat always requires an answer from a human`() {
        assertTrue(requires(message(peerId = FakeVoProvider.createPeerId(123_456_789))))
    }

    @Test
    fun `a non-human author never requires an answer`() {
        assertFalse(requires(message(fromId = FakeVoProvider.createGroupFromId())))
    }

    @Test
    fun `a bang-prefixed message never requires an answer`() {
        assertFalse(requires(message(text = "!help")))
        assertFalse(requires(message(text = "\\help")))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "@testbot привет",
            "[club232142875|@testbot] вопрос",
            "[id9000001|бот] вопрос",
            "club232142875",
        ],
    )
    fun `an own mention in a group chat requires an answer`(text: String) {
        assertTrue(requires(message(text = text)))
    }

    @Test
    fun `a forwarded message that only mentions the bot requires an answer`() {
        val forwarded = message(text = "@testbot")
        val outer = message(text = "", forwardedMessages = listOf(forwarded))

        assertTrue(requires(outer))
    }

    @Test
    fun `a forwarded message from the bot requires an answer`() {
        val forwarded = message(text = "ответ бота", fromId = FakeVoProvider.createFromId(BOT_ID))
        val outer = message(text = "", forwardedMessages = listOf(forwarded))

        assertTrue(requires(outer))
    }

    @ParameterizedTest
    @ValueSource(strings = ["ответь", "ответьте", "@testbot ответь", "ответь, пожалуйста"])
    fun `a forwarded message asking the bot to answer requires an answer`(text: String) {
        val forwarded = message(text = text)
        val outer = message(text = "", forwardedMessages = listOf(forwarded))

        assertTrue(requires(outer))
    }

    @Test
    fun `a nested forwarded message addressed to the bot requires an answer`() {
        val nested = message(text = "@testbot")
        val forwarded = message(text = "", forwardedMessages = listOf(nested))
        val outer = message(text = "", forwardedMessages = listOf(forwarded))

        assertTrue(requires(outer))
    }

    @Test
    fun `a forwarded ordinary message does not require an answer`() {
        val forwarded = message(text = "обычное сообщение")
        val outer = message(text = "", forwardedMessages = listOf(forwarded))

        assertFalse(requires(outer))
    }

    private fun requires(message: Message): Boolean {
        val response = command.execute(IsRequireAnswerCommand.IsRequireAnswerRequest(message))
        return response.requiresAnswer
    }

    private fun message(
        fromId: FromId = FakeVoProvider.createHumanFromId(),
        peerId: PeerId = FakeVoProvider.createPeerId(GROUP_CHAT_PEER_ID),
        text: String = "обычное сообщение",
        forwardedMessages: List<Message> = emptyList(),
    ): Message = FakeMessageProvider.createMessage(
        fromId = fromId,
        peerId = peerId,
        messageText = FakeVoProvider.createMessageText(text),
        forwardedMessages = forwardedMessages,
    )

    private companion object {
        const val BOT_ID = 9_000_001L
        const val BOT_MENTION = "@testbot"
        const val GROUP_ID = 232_142_875L
        const val GROUP_CHAT_PEER_ID = 2_000_000_001L
        val command = IsRequireAnswerCommandImpl(BOT_ID, BOT_MENTION, GROUP_ID)
    }
}
