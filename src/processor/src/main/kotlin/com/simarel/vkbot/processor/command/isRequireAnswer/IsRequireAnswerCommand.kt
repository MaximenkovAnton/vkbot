package com.simarel.vkbot.processor.command.isRequireAnswer

import com.simarel.vkbot.share.command.Command
import com.simarel.vkbot.share.command.CommandRequest
import com.simarel.vkbot.share.command.CommandResponse
import com.simarel.vkbot.share.domain.model.Message
import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.config.inject.ConfigProperty

interface IsRequireAnswerCommand : Command<IsRequireAnswerCommand.IsRequireAnswerRequest, IsRequireAnswerCommand.IsRequireAnswerResponse> {
    data class IsRequireAnswerRequest(val message: Message) : CommandRequest
    data class IsRequireAnswerResponse(val requiresAnswer: Boolean) : CommandResponse
}

@ApplicationScoped
open class IsRequireAnswerCommandImpl(
    @ConfigProperty(name = "vk.bot.id")
    private val botId: Long,
    @ConfigProperty(name = "vk.bot.mention", defaultValue = "@simarel")
    private val botMention: String,
    @ConfigProperty(name = "vk.group.id")
    private val groupId: Long,
) : IsRequireAnswerCommand {
    override fun execute(request: IsRequireAnswerCommand.IsRequireAnswerRequest): IsRequireAnswerCommand.IsRequireAnswerResponse {
        val message = request.message
        val requiresAnswer = when {
            !message.fromId.isHuman() -> false
            !message.peerId.isGroupChat() -> true
            message.messageText.startsWith("!") || message.messageText.startsWith("\\") -> false
            message.messageText.mentionsBot(botId, botMention, groupId) -> true
            message.forwardedMessages.any { forwarded -> forwarded.addressedToBot(botId, botMention, groupId) } -> true
            else -> false
        }
        return IsRequireAnswerCommand.IsRequireAnswerResponse(requiresAnswer)
    }

    private fun Message.addressedToBot(
        botId: Long,
        botMention: String,
        groupId: Long,
    ): Boolean = fromId.value == botId ||
        messageText.mentionsBot(botId, botMention, groupId) ||
        messageText.isBotReplyRequest(botId, botMention, groupId) ||
        forwardedMessages.any { nested -> nested.addressedToBot(botId, botMention, groupId) }
}
