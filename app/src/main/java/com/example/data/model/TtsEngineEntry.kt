package com.example.data.model

data class TtsEngineEntry(
    val id: String,
    val name: String,
    val provider: String, // "system", "google", "elevenlabs", "openai", "local", "custom"
    val baseUrl: String = "",
    val apiKey: String = "",
    val isActive: Boolean = false,
    val packageName: String = "",
    val voice: String = "",
    val language: String = "es-ES"
)
