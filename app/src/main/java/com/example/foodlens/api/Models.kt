package com.example.foodlens.api

import com.google.gson.annotations.SerializedName

// Request Models
data class NvidiaChatRequest(
    @SerializedName("model")
    val model: String = "meta/llama-3.2-90b-vision-instruct",
    @SerializedName("messages")
    val messages: List<Message>,
    @SerializedName("max_tokens")
    val maxTokens: Int = 512,
    @SerializedName("temperature")
    val temperature: Double = 0.2
)

data class Message(
    @SerializedName("role")
    val role: String,
    @SerializedName("content")
    val content: List<Content>
)

data class Content(
    @SerializedName("type")
    val type: String,
    @SerializedName("text")
    val text: String? = null,
    @SerializedName("image_url")
    val imageUrl: ImageUrl? = null
)

data class ImageUrl(
    @SerializedName("url")
    val url: String
)

// Response Models
data class NvidiaChatResponse(
    @SerializedName("id")
    val id: String,
    @SerializedName("choices")
    val choices: List<Choice>
)

data class Choice(
    @SerializedName("index")
    val index: Int,
    @SerializedName("message")
    val message: ResponseMessage
)

data class ResponseMessage(
    @SerializedName("role")
    val role: String,
    @SerializedName("content")
    val content: String
)
