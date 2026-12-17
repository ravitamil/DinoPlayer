#include "cactus.h"
#include <jni.h>
#include <cstring>
#include <vector>

// Whistle uses process-global state. Java serializes calls and holds the weights
// while this process lives, even after the originating package lease ends.
static std::vector<unsigned char> weights;

static void fail(JNIEnv* env, const char* message) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), message);
}

extern "C" JNIEXPORT void JNICALL
Java_com_brouken_player_Whistle_load(JNIEnv* env, jclass, jbyteArray archive) {
    if (!weights.empty()) return;
    weights.resize(env->GetArrayLength(archive));
    env->GetByteArrayRegion(archive, 0, weights.size(), reinterpret_cast<jbyte*>(weights.data()));
    cactus_set_threads(2);
    if (cactus_load(weights.data(), weights.size()) < 0 || !(cactus_models() & CACTUS_SPEECH)) {
        weights.clear();
        fail(env, "Could not initialize Whistle");
    }
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_brouken_player_Whistle_recognize(JNIEnv* env, jclass, jfloatArray audio, jstring language) {
    const int count = env->GetArrayLength(audio);
    std::vector<float> pcm(count);
    env->GetFloatArrayRegion(audio, 0, count, pcm.data());
    std::vector<char> result(65536, 0);
    const char* lang = env->GetStringUTFChars(language, nullptr);
    if (!lang) return nullptr;
    int code = cactus_transcribe(pcm.data(), count, *lang ? lang : nullptr, nullptr, 0, result.data(), result.size());
    env->ReleaseStringUTFChars(language, lang);
    if (code < 0) {
        fail(env, "Whistle transcription failed");
        return nullptr;
    }
    jsize size = strnlen(result.data(),result.size());
    jbyteArray bytes = env->NewByteArray(size);
    if (bytes) env->SetByteArrayRegion(bytes,0,size,reinterpret_cast<jbyte*>(result.data()));
    return bytes;
}
