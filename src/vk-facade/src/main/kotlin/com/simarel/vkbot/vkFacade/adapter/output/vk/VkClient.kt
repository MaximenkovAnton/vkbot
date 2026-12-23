package com.simarel.vkbot.vkFacade.adapter.output.vk

import com.simarel.vkbot.vkFacade.adapter.output.vk.dto.VkGroupsResponseDto
import com.simarel.vkbot.vkFacade.adapter.output.vk.dto.VkResponseDto
import com.simarel.vkbot.vkFacade.adapter.output.vk.dto.VkUsersResponseDto
import io.quarkus.rest.client.reactive.ClientQueryParam
import jakarta.ws.rs.FormParam
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient

@RegisterRestClient(configKey = "vk")
@ClientQueryParam(name = "v", value = ["\${vk.api.version}"])
@ClientQueryParam(name = "dont_parse_links", value = ["1"])
interface VkClient {

    @POST
    @Path("/messages.send")
    fun sendMessage(
        @FormParam("peer_id") peerId: Long,
        @FormParam("message") message: String,
        @FormParam("random_id") rand: Int,
        @FormParam("forward") forwardMessages: String?,
        @FormParam("disable_mentions") disableMentions: Int,
    ): VkResponseDto

    @POST
    @Path("/users.get")
    fun getUsers(
        @FormParam("user_ids") userIds: String,
        @FormParam("fields") fields: String,
    ): VkUsersResponseDto

    @POST
    @Path("/groups.getById")
    fun getGroups(
        @FormParam("group_ids") groupIds: String,
    ): VkGroupsResponseDto
}
