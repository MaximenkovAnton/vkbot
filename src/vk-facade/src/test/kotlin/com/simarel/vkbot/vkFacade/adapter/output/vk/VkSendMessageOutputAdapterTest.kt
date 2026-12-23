package com.simarel.vkbot.vkFacade.adapter.output.vk

import com.simarel.vkbot.testfixtures.adapter.output.vk.FakeVkClient
import com.simarel.vkbot.testfixtures.objectProvider.ObjectMapperProvider
import com.simarel.vkbot.testfixtures.port.output.vk.FakeVkSendMessageOutputProvider
import com.simarel.vkbot.testfixtures.vkFacade.FakeVkFacadeProvider
import com.simarel.vkbot.vkFacade.adapter.output.vk.exception.VkException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class VkSendMessageOutputAdapterTest {

    @Test
    fun `send vk message happy path`() {
        val vkClient = FakeVkClient()
        val vkSendMessageOutputAdapter = VkSendMessageOutputAdapter(vkClient, ObjectMapperProvider.create())
        val request = FakeVkSendMessageOutputProvider.createRequest()

        vkSendMessageOutputAdapter.execute(request)

        assertEquals(1, vkClient.sendMessageParameterCalls.size)
        val call = vkClient.sendMessageParameterCalls.first()
        assertEquals(request.messageText.value, call.message)
        assertEquals(request.peerId.value, call.peerId)
        assertEquals(0, call.rand)
        assertEquals(1, call.disableMentions)
    }

    @Test
    fun `send vk message enables mentions when requested`() {
        val vkClient = FakeVkClient()
        val vkSendMessageOutputAdapter = VkSendMessageOutputAdapter(vkClient, ObjectMapperProvider.create())
        val request = FakeVkSendMessageOutputProvider.createRequest(disableMentions = false)

        vkSendMessageOutputAdapter.execute(request)

        assertEquals(0, vkClient.sendMessageParameterCalls.single().disableMentions)
    }

    @Test
    fun `send vk message error handling`() {
        val vkClient = FakeVkClient(
            FakeVkFacadeProvider.createVkResponseDto(FakeVkFacadeProvider.createVkError()),
        )
        val vkSendMessageOutputAdapter = VkSendMessageOutputAdapter(vkClient, ObjectMapperProvider.create())
        val request = FakeVkSendMessageOutputProvider.createRequest()

        assertThrows<VkException> {
            vkSendMessageOutputAdapter.execute(request)
        }
        assertEquals(1, vkClient.sendMessageParameterCalls.size)
        val call = vkClient.sendMessageParameterCalls.first()
        assertEquals(request.messageText.value, call.message)
        assertEquals(request.peerId.value, call.peerId)
        assertEquals(0, call.rand)
    }
}
