package com.simarel.vkbot.ai.domain.answer

private const val SEPARATOR_COST = 1
private const val TRUNCATED_SUFFIX = "…"

object ChatHistoryBudget {

    fun takeRecent(blocks: List<String>, maxChars: Int): List<String> {
        if (maxChars <= 0 || blocks.isEmpty()) {
            return blocks
        }
        val selected = ArrayDeque<String>()
        var used = 0
        for (block in blocks.asReversed()) {
            val cost = block.length + if (selected.isEmpty()) 0 else SEPARATOR_COST
            if (used + cost > maxChars) {
                return if (selected.isEmpty()) listOf(truncate(block, maxChars)) else selected.toList()
            }
            selected.addFirst(block)
            used += cost
        }
        return selected.toList()
    }

    private fun truncate(block: String, maxChars: Int): String {
        val keep = (maxChars - TRUNCATED_SUFFIX.length).coerceAtLeast(0)
        return block.take(keep) + TRUNCATED_SUFFIX
    }
}
