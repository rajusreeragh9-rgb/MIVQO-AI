package com.mivqo.ai

/**
 * Contract for on-device inference.
 *
 * The first Android milestone intentionally reports "not installed" until a
 * real llama.cpp runtime and a compatible model have been bundled/downloaded.
 * Never return a fabricated AI answer from this placeholder.
 */
interface LocalModelRuntime {
    val isReady: Boolean
    suspend fun generate(prompt: String): String
}

class UnavailableLocalModelRuntime : LocalModelRuntime {
    override val isReady: Boolean = false

    override suspend fun generate(prompt: String): String {
        error("Offline AI model is not installed yet.")
    }
}
