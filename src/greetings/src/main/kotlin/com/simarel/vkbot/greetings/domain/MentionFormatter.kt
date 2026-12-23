package com.simarel.vkbot.greetings.domain

import com.simarel.vkbot.share.domain.model.VkUserProfile

object MentionFormatter {
    fun format(profile: VkUserProfile): String {
        val screenName = profile.screenName
            ?.trim()
            ?.trimStart('@')
            ?.takeIf(String::isNotEmpty)
        return screenName?.let { "@$it" } ?: "@id${profile.id.value}"
    }
}
