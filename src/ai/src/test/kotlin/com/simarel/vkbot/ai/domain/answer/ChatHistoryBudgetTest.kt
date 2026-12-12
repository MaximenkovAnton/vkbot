package com.simarel.vkbot.ai.domain.answer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val LIMIT = 10

class ChatHistoryBudgetTest {

    @Test
    fun `keeps only the newest blocks that fit`() {
        val blocks = listOf("a".repeat(LIMIT), "b".repeat(LIMIT), "c".repeat(LIMIT))

        val selected = ChatHistoryBudget.takeRecent(blocks, LIMIT * 2 + 1)

        assertEquals(listOf(blocks[1], blocks[2]), selected)
    }

    @Test
    fun `truncates the newest block when it alone exceeds the limit`() {
        val block = "x".repeat(LIMIT * 2)

        val selected = ChatHistoryBudget.takeRecent(listOf(block), LIMIT)

        assertEquals(1, selected.size)
        assertEquals(LIMIT, selected.single().length)
        assertTrue(selected.single().endsWith("…"))
    }

    @Test
    fun `returns all blocks for non-positive limit`() {
        val blocks = listOf("a", "b")

        assertEquals(blocks, ChatHistoryBudget.takeRecent(blocks, 0))
    }
}
