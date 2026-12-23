package com.simarel.vkbot.receiver.adapter.input.vk.mapper

import jakarta.json.Json
import jakarta.json.JsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.StringReader

class MessageMapperTest {

    @Test
    fun `a forwarded message keeps its own reply context`() {
        val message = MessageMapper().toDomain(
            json(
                """
                {
                  "group_id": 232142875,
                  "type": "message_new",
                  "object": {
                    "message": {
                      "date": 1756381457,
                      "from_id": 100,
                      "id": 1,
                      "text": "",
                      "peer_id": 2000000001,
                      "conversation_message_id": 2,
                      "fwd_messages": [
                        {
                          "date": 1756381400,
                          "from_id": 200,
                          "id": 2,
                          "text": "@simarel",
                          "peer_id": 2000000001,
                          "conversation_message_id": 1,
                          "reply_message": {
                            "date": 1756381300,
                            "from_id": 300,
                            "id": 3,
                            "text": "Что нового в чате?",
                            "peer_id": 2000000001,
                            "conversation_message_id": 0
                          }
                        }
                      ]
                    }
                  }
                }
                """.trimIndent(),
            ),
        )

        assertEquals("", message.messageText.value)
        val forwarded = message.forwardedMessages.single()
        assertEquals("@simarel", forwarded.messageText.value)
        val replied = forwarded.forwardedMessages.single()
        assertEquals("Что нового в чате?", replied.messageText.value)
        assertEquals(300L, replied.fromId.value)
    }

    private fun json(text: String): JsonObject = Json.createReader(StringReader(text)).readObject()
}
