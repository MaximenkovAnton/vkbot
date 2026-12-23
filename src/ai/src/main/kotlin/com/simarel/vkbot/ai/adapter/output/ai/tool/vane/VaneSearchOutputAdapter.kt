package com.simarel.vkbot.ai.adapter.output.ai.tool.vane

import com.simarel.vkbot.ai.adapter.output.ai.tool.vane.exception.VaneProviderNotConfiguredException
import com.simarel.vkbot.ai.port.output.vane.VaneSearchOutputPort
import com.simarel.vkbot.ai.port.output.vane.VaneSearchRequest
import com.simarel.vkbot.ai.port.output.vane.VaneSearchResponse
import com.simarel.vkbot.ai.port.output.vane.VaneSource
import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.rest.client.inject.RestClient

@ApplicationScoped
class VaneSearchOutputAdapter(
    @RestClient private val vaneClient: VaneSearchClient,
) : VaneSearchOutputPort {

    override fun execute(request: VaneSearchRequest): VaneSearchResponse {
        val providers = getProviders()
        val chatProvider = selectChatProvider(providers)
        val embeddingProvider = selectEmbeddingProvider(providers)
        val chatModel = chatProvider.usableChatModels.first()

        val vaneRequest = VaneSearchRequest(
            chatModel = VaneModelConfig(
                providerId = chatProvider.id,
                key = chatModel.key,
            ),
            embeddingModel = VaneModelConfig(
                providerId = embeddingProvider.id,
                key = embeddingProvider.embeddingModels.first().key,
            ),
            optimizationMode = request.optimizationMode,
            sources = request.sources,
            query = request.query,
        )

        val response = vaneClient.search(vaneRequest)

        return VaneSearchResponse(
            message = response.message,
            sources = response.sources?.map {
                VaneSource(
                    content = it.content,
                    title = it.metadata.title,
                    url = it.metadata.url,
                )
            } ?: emptyList(),
        )
    }

    private fun selectChatProvider(providers: List<ProviderInfo>): ProviderInfo = providers
        .firstOrNull { it.usableChatModels.isNotEmpty() }
        ?: throw VaneProviderNotConfiguredException()

    private fun selectEmbeddingProvider(providers: List<ProviderInfo>): ProviderInfo = providers
        .firstOrNull { it.embeddingModels.isNotEmpty() && it.chatModels.isNotEmpty() }
        ?: providers.firstOrNull { it.embeddingModels.isNotEmpty() }
        ?: throw VaneProviderNotConfiguredException()

    private fun getProviders(): List<ProviderInfo> {
        val response = vaneClient.getProviders()

        return response.providers.map { provider ->
            ProviderInfo(
                id = provider.id,
                name = provider.name,
                chatModels = provider.chatModels?.map {
                    ModelInfo(name = it.name, key = it.key)
                } ?: emptyList(),
                embeddingModels = provider.embeddingModels?.map {
                    ModelInfo(name = it.name, key = it.key)
                } ?: emptyList(),
            )
        }
    }

    private data class ProviderInfo(
        val id: String,
        val name: String,
        val chatModels: List<ModelInfo>,
        val embeddingModels: List<ModelInfo>,
    ) {
        val usableChatModels: List<ModelInfo> = chatModels.filter { chatModel ->
            embeddingModels.none { embeddingModel -> embeddingModel.key == chatModel.key }
        }
    }

    private data class ModelInfo(
        val name: String,
        val key: String,
    )
}
