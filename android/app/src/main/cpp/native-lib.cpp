#include <jni.h>
#include <android/log.h>
#include <algorithm>
#include <chrono>
#include <mutex>
#include <string>
#include <vector>
#include "llama.h"

#define LOG_TAG "MIVQO-Llama"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {
std::mutex g_mutex;
llama_model * g_model = nullptr;
llama_context * g_context = nullptr;
bool g_backend_ready = false;

void release_model() {
    if (g_context) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
}

std::string to_string(JNIEnv * env, jstring value) {
    if (!value) return {};
    const char * chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_mivqo_ai_NativeLlama_loadModel(JNIEnv * env, jobject, jstring model_path) {
    std::lock_guard<std::mutex> lock(g_mutex);
    const std::string path = to_string(env, model_path);
    if (path.empty()) return JNI_FALSE;

    release_model();
    if (!g_backend_ready) {
        llama_backend_init();
        g_backend_ready = true;
    }

    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0; // Snapdragon 855+ uses the portable CPU backend.
    g_model = llama_model_load_from_file(path.c_str(), model_params);
    if (!g_model) {
        LOGE("Could not load GGUF model: %s", path.c_str());
        return JNI_FALSE;
    }

    llama_context_params context_params = llama_context_default_params();
    context_params.n_ctx = 2048;
    context_params.n_batch = 512;
    context_params.n_ubatch = 512;
    context_params.n_threads = 4;
    context_params.n_threads_batch = 4;
    g_context = llama_init_from_model(g_model, context_params);
    if (!g_context) {
        LOGE("Could not create inference context");
        llama_model_free(g_model);
        g_model = nullptr;
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_mivqo_ai_NativeLlama_generate(JNIEnv * env, jobject, jstring user_prompt, jint max_tokens) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model || !g_context) {
        return env->NewStringUTF("Offline model is not loaded.");
    }

    const auto generation_start = std::chrono::steady_clock::now();
    LOGI("Generation started");
    const std::string question = to_string(env, user_prompt);
    const std::string prompt =
        "<|im_start|>system\nYou are MIVQO AI. Answer clearly and helpfully. "
        "Use Malayalam when the user writes in Malayalam. Be honest when unsure.<|im_end|>\n"
        "<|im_start|>user\n" + question + "<|im_end|>\n"
        "<|im_start|>assistant\n";

    const llama_vocab * vocab = llama_model_get_vocab(g_model);
    std::vector<llama_token> tokens(std::max<size_t>(prompt.size() + 16, 256));
    int32_t token_count = llama_tokenize(vocab, prompt.c_str(),
        static_cast<int32_t>(prompt.size()), tokens.data(),
        static_cast<int32_t>(tokens.size()), false, true);
    if (token_count < 0) {
        tokens.resize(static_cast<size_t>(-token_count) + 16);
        token_count = llama_tokenize(vocab, prompt.c_str(),
            static_cast<int32_t>(prompt.size()), tokens.data(),
            static_cast<int32_t>(tokens.size()), false, true);
    }
    if (token_count <= 0) {
        LOGE("Prompt tokenization failed: %d", token_count);
        return env->NewStringUTF("Could not tokenize the prompt.");
    }
    LOGI("Prompt tokenized: %d tokens", token_count);
    tokens.resize(static_cast<size_t>(token_count));

    llama_memory_clear(llama_get_memory(g_context), true);
    if (token_count >= static_cast<int32_t>(llama_n_ctx(g_context)) - 8) {
        return env->NewStringUTF("ചോദ്യം വളരെ നീളമുള്ളതാണ്. ചുരുക്കി വീണ്ടും അയക്കൂ.");
    }

    llama_batch batch = llama_batch_get_one(tokens.data(), token_count);
    LOGI("Prompt decode started");
    if (llama_decode(g_context, batch) != 0) {
        LOGE("Prompt decode failed for %d tokens", token_count);
        return env->NewStringUTF("ചോദ്യം പ്രോസസ് ചെയ്യാൻ കഴിഞ്ഞില്ല. കുറച്ച് ചുരുക്കി വീണ്ടും അയക്കൂ.");
    }

    LOGI("Prompt decode completed");
    llama_sampler_chain_params sampler_params = llama_sampler_chain_default_params();
    llama_sampler * sampler = llama_sampler_chain_init(sampler_params);
    llama_sampler_chain_add(sampler, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.9f, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    std::string answer;
    const int limit = std::clamp(static_cast<int>(max_tokens), 1, 384);
    for (int i = 0; i < limit; ++i) {
        const llama_token token = llama_sampler_sample(sampler, g_context, -1);
        if (i == 0 || (i + 1) % 8 == 0) LOGI("Generated token %d/%d", i + 1, limit);
        if (llama_vocab_is_eog(vocab, token)) break;

        char piece[512];
        const int piece_size = llama_token_to_piece(vocab, token, piece,
            static_cast<int32_t>(sizeof(piece)), 0, true);
        if (piece_size > 0) answer.append(piece, static_cast<size_t>(piece_size));

        llama_batch next = llama_batch_get_one(const_cast<llama_token *>(&token), 1);
        if (llama_decode(g_context, next) != 0) break;
    }

    llama_sampler_free(sampler);
    if (answer.empty()) {
        LOGE("Generation returned an empty answer");
        return env->NewStringUTF("Offline AI മറുപടി സൃഷ്ടിച്ചില്ല. വീണ്ടും ചോദിക്കൂ.");
    }
    const auto elapsed_ms = std::chrono::duration_cast<std::chrono::milliseconds>(
        std::chrono::steady_clock::now() - generation_start).count();
    LOGI("Generation completed: %zu bytes in %lld ms", answer.size(), static_cast<long long>(elapsed_ms));
    return env->NewStringUTF(answer.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_mivqo_ai_NativeLlama_unload(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_model();
}
