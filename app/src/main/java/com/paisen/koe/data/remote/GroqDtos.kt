package com.paisen.koe.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChatCompletionRequestDto(
    val model: String,
    val messages: List<ChatMessageDto>,
    val temperature: Double = 0.1,
    @SerialName("max_tokens")
    val maxTokens: Int = 2048,
)

@Serializable
data class ChatMessageDto(
    val role: String,
    val content: String,
)

@Serializable
data class ChatCompletionResponseDto(
    val choices: List<ChatChoiceDto> = emptyList(),
)

@Serializable
data class ChatChoiceDto(
    val message: ChatMessageDto? = null,
)

@Serializable
data class GroqErrorEnvelopeDto(
    val error: GroqErrorDetailDto? = null,
)

@Serializable
data class GroqErrorDetailDto(
    val message: String? = null,
    val type: String? = null,
)
