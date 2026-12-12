package com.simarel.vkbot.ai.domain.knowledge

import com.simarel.vkbot.share.domain.model.knowledge.UserFact
import com.simarel.vkbot.share.domain.model.knowledge.UserFactCategory
import com.simarel.vkbot.share.domain.model.knowledge.UserFactStatus

object UserKnowledgeSummaryFormatter {

    fun format(facts: List<UserFact>): String = CATEGORY_ORDER
        .mapNotNull { category ->
            val lines = facts
                .asSequence()
                .filter { fact -> fact.category == category && !fact.stale }
                .map { fact -> line(fact) }
                .toList()
            if (lines.isEmpty()) null else (listOf(HEADERS.getValue(category)) + lines).joinToString("\n")
        }
        .joinToString("\n")

    fun formatWithin(facts: List<UserFact>, maxChars: Int): String {
        if (maxChars <= 0) {
            return format(facts)
        }
        val budget = (maxChars - HEADER_RESERVE).coerceAtLeast(0)
        val selected = mutableListOf<UserFact>()
        var used = 0
        for (fact in facts.filter { !it.stale }.sortedWith(PRIORITY)) {
            val cost = line(fact).length + LINE_SEPARATOR_COST
            if (used + cost > budget) {
                if (selected.isEmpty()) {
                    selected.add(fact)
                }
                return format(selected)
            }
            selected.add(fact)
            used += cost
        }
        return format(selected)
    }

    private fun line(fact: UserFact): String = when {
        fact.conflict -> CONFLICT_PREFIX + fact.value
        fact.status == UserFactStatus.HISTORICAL -> HISTORICAL_PREFIX + fact.value
        fact.status == UserFactStatus.CANDIDATE -> CANDIDATE_PREFIX + fact.value
        else -> PLAIN_PREFIX + fact.value
    }

    private val CATEGORY_ORDER: List<UserFactCategory> = listOf(
        UserFactCategory.INTEREST,
        UserFactCategory.HABIT,
        UserFactCategory.KNOWLEDGE,
        UserFactCategory.PROFILE_ATTRIBUTE,
        UserFactCategory.SOCIAL,
        UserFactCategory.EVENT,
    )

    private val HEADERS: Map<UserFactCategory, String> = mapOf(
        UserFactCategory.INTEREST to "Интересы и увлечения:",
        UserFactCategory.HABIT to "Привычки и рутина:",
        UserFactCategory.KNOWLEDGE to "Знания и уровень:",
        UserFactCategory.PROFILE_ATTRIBUTE to "Атрибуты профиля:",
        UserFactCategory.SOCIAL to "Социальные связи:",
        UserFactCategory.EVENT to "События и планы:",
    )

    private const val PLAIN_PREFIX = "- "
    private const val CONFLICT_PREFIX = "- возможно, противоречивые данные: "
    private const val HISTORICAL_PREFIX = "- ранее: "
    private const val CANDIDATE_PREFIX = "- возможно: "
    private const val HEADER_RESERVE = 200
    private const val LINE_SEPARATOR_COST = 1

    private val PRIORITY: Comparator<UserFact> = compareBy<UserFact> { statusRank(it.status) }
        .thenByDescending { it.confidence }
        .thenByDescending { it.lastConfirmedAt }

    private fun statusRank(status: UserFactStatus): Int = when (status) {
        UserFactStatus.CONFIRMED -> 0
        UserFactStatus.CANDIDATE -> 1
        UserFactStatus.HISTORICAL -> 2
    }
}
