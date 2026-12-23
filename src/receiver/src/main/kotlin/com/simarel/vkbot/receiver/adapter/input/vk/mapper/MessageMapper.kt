package com.simarel.vkbot.receiver.adapter.input.vk.mapper

import com.simarel.vkbot.receiver.adapter.input.dto.MessageDto
import com.simarel.vkbot.receiver.adapter.input.dto.WallAttachmentDto
import com.simarel.vkbot.share.domain.model.Message
import jakarta.enterprise.context.ApplicationScoped
import jakarta.json.JsonObject
import java.time.Instant
import java.time.ZoneOffset

@ApplicationScoped
open class MessageMapper {
    open fun toDomain(body: JsonObject): Message {
        var messageJson = body.getJsonObject("object")
        if (messageJson.contains("message")) {
            messageJson = messageJson?.getJsonObject("message")
        }
        val messageDto = messageJson?.let { MessageDto.fromJson(it) }
        val groupId = body.getJsonNumber("group_id")?.longValue()

        val forwardedMessages = messageDto?.let { forwardedMessages(it, groupId) } ?: emptyList()

        return Message.of(
            groupId = groupId,
            date = messageDto?.date?.let {
                Instant.ofEpochSecond(it).atOffset(ZoneOffset.UTC)
            },
            fromId = messageDto?.fromId,
            peerId = messageDto?.peerId,
            conversationMessageId = messageJson?.getJsonNumber("conversation_message_id")?.longValue(),
            messageText = messageDto?.text,
            forwardedMessages = forwardedMessages,
        )
    }

    private fun toDomainMessage(messageDto: MessageDto, groupId: Long?): Message = Message.of(
        groupId = groupId,
        date = Instant.ofEpochSecond(messageDto.date).atOffset(ZoneOffset.UTC),
        fromId = messageDto.fromId,
        peerId = messageDto.peerId,
        conversationMessageId = messageDto.conversationMessageId,
        messageText = messageDto.text.ifEmpty { null },
        forwardedMessages = forwardedMessages(messageDto, groupId),
    )

    private fun forwardedMessages(
        messageDto: MessageDto,
        groupId: Long?,
    ): List<Message> = (messageDto.fwdMessages?.map { toDomainMessage(it, groupId) } ?: emptyList()) +
        listOfNotNull(messageDto.replyTo?.let { toDomainMessage(it, groupId) }) +
        messageDto.wallAttachments.map { toDomainMessage(it, groupId) }

    private fun toDomainMessage(wall: WallAttachmentDto, groupId: Long?): Message = Message.of(
        groupId = groupId,
        date = Instant.now().atOffset(ZoneOffset.UTC),
        fromId = wall.fromId,
        peerId = null,
        conversationMessageId = null,
        messageText = wall.text.ifEmpty { "[пост недоступен]" },
        forwardedMessages = emptyList(),
    )
}
