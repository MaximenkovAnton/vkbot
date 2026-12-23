package com.simarel.vkbot.vkFacade.command.sendVkMessage

import com.simarel.vkbot.vkFacade.port.output.vk.VkSendMessageOutputPort
import com.simarel.vkbot.vkFacade.port.output.vk.VkSendMessageOutputRequest
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class SendVkMessageCommandImpl(private val vkSendMessageOutputPort: VkSendMessageOutputPort) : SendVkMessageCommand {
    private val response = SendVkMessageCommandResponse()
    override fun execute(request: SendVkMessageCommandRequest): SendVkMessageCommandResponse {
        vkSendMessageOutputPort.execute(
            VkSendMessageOutputRequest(
                peerId = request.peerId,
                messageText = request.message,
                forwardedMessage = request.forwardedMessages,
                rand = request.rand,
                disableMentions = request.disableMentions,
            ),
        )
        return response
    }
}
