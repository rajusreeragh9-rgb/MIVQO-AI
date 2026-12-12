package com.mivqo.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** JNI bridge to the local llama.cpp runtime. */
class NativeLlama {
    external fun loadModel(modelPath: String): Boolean
    external fun generate(prompt: String, maxTokens: Int): String
    external fun unload()

    companion object {
        init { System.loadLibrary("mivqo_llama") }
    }
}

interface LocalModelRuntime {
    val isReady: Boolean
    suspend fun load(modelPath: String): Boolean
    suspend fun generate(prompt: String): String
    suspend fun unload()
}

class LlamaCppRuntime : LocalModelRuntime {
    private val native = NativeLlama()
    @Volatile private var loaded = false

    override val isReady: Boolean get() = loaded

    override suspend fun load(modelPath: String): Boolean = withContext(Dispatchers.IO) {
        loaded = native.loadModel(modelPath)
        loaded
    }

    override suspend fun generate(prompt: String): String = withContext(Dispatchers.IO) {
        check(loaded) { "Offline model is not loaded." }
        withTimeout(90_000) { native.generate(prompt, 96) }
    }

    override suspend fun unload() = withContext(Dispatchers.IO) {
        if (loaded) native.unload()
        loaded = false
    }
}
