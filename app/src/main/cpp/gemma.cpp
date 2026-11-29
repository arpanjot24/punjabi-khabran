// Bridge between the app (Gemma.java) and llama.cpp: load a GGUF model, answer one prompt at a time.
// Kept deliberately small: one model, one context, greedy-ish sampling, the whole answer returned at the end.

#include <jni.h>
#include <android/log.h>
#include <string>
#include <vector>
#include <mutex>
#include <atomic>

#include "llama.h"

#define LOG(...) __android_log_print(ANDROID_LOG_INFO, "PNGemma", __VA_ARGS__)

static llama_model *g_model = nullptr;
static llama_context *g_ctx = nullptr;
static std::mutex g_lock;
static std::atomic<bool> g_cancel{false};
/** How far the current answer is, 0–1000: reading the story up to 400, then writing. */
static std::atomic<int> g_progress{0};

static std::string str(JNIEnv *env, jstring s) {
    const char *c = env->GetStringUTFChars(s, nullptr);
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

// Java strings are UTF-16; the model's text is UTF-8. NewStringUTF wants "modified UTF-8", which breaks on
// 4-byte characters, so build the string from UTF-8 bytes via java.lang.String(byte[], "UTF-8").
static jstring utf8(JNIEnv *env, const std::string &s) {
    jbyteArray bytes = env->NewByteArray((jsize) s.size());
    env->SetByteArrayRegion(bytes, 0, (jsize) s.size(), (const jbyte *) s.data());
    jclass cls = env->FindClass("java/lang/String");
    jmethodID ctor = env->GetMethodID(cls, "<init>", "([BLjava/lang/String;)V");
    jstring enc = env->NewStringUTF("UTF-8");
    auto out = (jstring) env->NewObject(cls, ctor, bytes, enc);
    env->DeleteLocalRef(bytes);
    env->DeleteLocalRef(enc);
    return out;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_arpanjot_punjabinews_Gemma_nativeLoad(JNIEnv *env, jclass, jstring path, jint threads, jint n_ctx) {
    std::lock_guard<std::mutex> lk(g_lock);
    if (g_ctx) return JNI_TRUE;
    llama_backend_init();
    llama_model_params mp = llama_model_default_params();
    g_model = llama_model_load_from_file(str(env, path).c_str(), mp);
    if (!g_model) { LOG("model load failed"); return JNI_FALSE; }
    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = (uint32_t) n_ctx;
    cp.n_batch = 512;
    cp.n_threads = threads;
    cp.n_threads_batch = threads;
    g_ctx = llama_init_from_model(g_model, cp);
    if (!g_ctx) { LOG("context failed"); llama_model_free(g_model); g_model = nullptr; return JNI_FALSE; }
    LOG("loaded, ctx %d, threads %d", n_ctx, threads);
    return JNI_TRUE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_arpanjot_punjabinews_Gemma_nativeCancel(JNIEnv *, jclass) { g_cancel = true; }

extern "C" JNIEXPORT jint JNICALL
Java_com_arpanjot_punjabinews_Gemma_nativeProgress(JNIEnv *, jclass) { return g_progress; }

/** One user message in, the model's whole reply out ("" on failure). */
extern "C" JNIEXPORT jstring JNICALL
Java_com_arpanjot_punjabinews_Gemma_nativeAsk(JNIEnv *env, jclass, jstring jprompt, jint max_tokens) {
    std::lock_guard<std::mutex> lk(g_lock);
    if (!g_ctx) return utf8(env, "");
    g_cancel = false;
    g_progress = 0;
    const llama_vocab *vocab = llama_model_get_vocab(g_model);

    // the model's own chat format
    std::string prompt = str(env, jprompt);
    llama_chat_message msg{"user", prompt.c_str()};
    const char *tmpl = llama_model_chat_template(g_model, nullptr);
    std::vector<char> buf(prompt.size() * 2 + 512);
    int n = llama_chat_apply_template(tmpl, &msg, 1, true, buf.data(), (int32_t) buf.size());
    if (n > (int) buf.size()) { buf.resize(n + 1); n = llama_chat_apply_template(tmpl, &msg, 1, true, buf.data(), (int32_t) buf.size()); }
    if (n < 0) return utf8(env, "");
    std::string text(buf.data(), n);

    std::vector<llama_token> toks(text.size() + 16);
    int nt = llama_tokenize(vocab, text.c_str(), (int32_t) text.size(), toks.data(), (int32_t) toks.size(), true, true);
    if (nt < 0) { toks.resize(-nt); nt = llama_tokenize(vocab, text.c_str(), (int32_t) text.size(), toks.data(), (int32_t) toks.size(), true, true); }
    if (nt <= 0) return utf8(env, "");
    toks.resize(nt);
    const int n_ctx = (int) llama_n_ctx(g_ctx);
    if (nt + max_tokens > n_ctx) { LOG("prompt too long: %d", nt); return utf8(env, ""); }

    llama_memory_clear(llama_get_memory(g_ctx), true);
    for (int i = 0; i < nt; i += 128) { // the prompt, in batches (small ones, so the progress moves smoothly)
        int len = std::min(128, nt - i);
        if (llama_decode(g_ctx, llama_batch_get_one(toks.data() + i, len)) != 0) { LOG("decode failed"); return utf8(env, ""); }
        if (g_cancel) return utf8(env, "");
        g_progress = 400 * (i + len) / nt;
    }

    llama_sampler *smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(smpl, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(0.9f, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(0.2f));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(1234));

    std::string out;
    for (int i = 0; i < max_tokens && !g_cancel; i++) {
        llama_token t = llama_sampler_sample(smpl, g_ctx, -1);
        if (llama_vocab_is_eog(vocab, t)) break;
        char piece[256];
        int pn = llama_token_to_piece(vocab, t, piece, sizeof(piece), 0, false);
        if (pn > 0) out.append(piece, pn);
        if (llama_decode(g_ctx, llama_batch_get_one(&t, 1)) != 0) break;
        int expect = std::min((int) max_tokens, 220); // a usual answer's length
        g_progress = 400 + 590 * std::min(i + 1, expect) / expect;
    }
    g_progress = 1000;
    llama_sampler_free(smpl);
    return utf8(env, out);
}

extern "C" JNIEXPORT void JNICALL
Java_com_arpanjot_punjabinews_Gemma_nativeFree(JNIEnv *, jclass) {
    std::lock_guard<std::mutex> lk(g_lock);
    if (g_ctx) { llama_free(g_ctx); g_ctx = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
}
