package com.simarel.vkbot.processor.command.resolveIntent

import com.simarel.vkbot.processor.domain.decision.MessageIntent
import com.simarel.vkbot.share.command.Command
import com.simarel.vkbot.share.command.CommandRequest
import com.simarel.vkbot.share.command.CommandResponse
import com.simarel.vkbot.share.domain.vo.MessageText
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import org.eclipse.microprofile.config.inject.ConfigProperty

private const val DEFAULT_BOT_ID = 0L
private const val DEFAULT_BOT_MENTION = "@simarel"
private const val DEFAULT_GROUP_ID = 0L

interface ResolveMessageIntentCommand :
    Command<
        ResolveMessageIntentCommand.ResolveMessageIntentRequest,
        ResolveMessageIntentCommand.ResolveMessageIntentResponse,
        > {
    data class ResolveMessageIntentRequest(val messageText: MessageText) : CommandRequest
    data class ResolveMessageIntentResponse(val intent: MessageIntent?) : CommandResponse
}

@ApplicationScoped
open class ResolveMessageIntentCommandImpl @Inject constructor(
    @ConfigProperty(name = "vk.bot.id")
    private val botId: Long,
    @ConfigProperty(name = "vk.bot.mention", defaultValue = DEFAULT_BOT_MENTION)
    private val botMention: String,
    @ConfigProperty(name = "vk.group.id")
    private val groupId: Long,
) : ResolveMessageIntentCommand {

    constructor() : this(DEFAULT_BOT_ID, DEFAULT_BOT_MENTION, DEFAULT_GROUP_ID)
    override fun execute(
        request: ResolveMessageIntentCommand.ResolveMessageIntentRequest,
    ): ResolveMessageIntentCommand.ResolveMessageIntentResponse {
        val normalizedText = request.messageText.value.trim().lowercase()
        val intent = when {
            normalizedText in HELP_COMMANDS -> MessageIntent.HELP
            HELP_COMMANDS.any { normalizedText.startsWith(it) } -> MessageIntent.GENERAL
            normalizedText.isNotEmpty() &&
                request.messageText.isBotMentionOnly(botId, botMention, groupId) -> MessageIntent.GENERAL
            else -> null
        }
        return ResolveMessageIntentCommand.ResolveMessageIntentResponse(intent)
    }

    private companion object {
        val HELP_COMMANDS = listOf("/help", "/помощь")
    }
}
