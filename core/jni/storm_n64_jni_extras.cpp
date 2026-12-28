#ifdef ANDROID

#include "storm_n64_jni_internal.hpp"
#include <algorithm>
#include <vector>

using storm::jni::jstring_to_std;
using storm::jni::safe_new_string_utf;
using storm::jni::sanitize_field;

namespace {

jobjectArray make_url_post_pair(JNIEnv* env, int rc, const char* url, const char* post) {
    if (rc != 0) return nullptr;
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    jobjectArray arr = env->NewObjectArray(2, strCls, nullptr);
    if (!arr || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    jstring jurl = safe_new_string_utf(env, url);
    jstring jpost = safe_new_string_utf(env, post);
    if (jurl) { env->SetObjectArrayElement(arr, 0, jurl); env->DeleteLocalRef(jurl); }
    if (jpost) { env->SetObjectArrayElement(arr, 1, jpost); env->DeleteLocalRef(jpost); }
    return arr;
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeComputeRaHash(JNIEnv* env, jclass, jstring path, jint platform) {
    if (!path) return nullptr;
    char hash[33] = {};
    int rc = storm_n64_compute_ra_hash(jstring_to_std(env, path).c_str(), platform, hash);
    return (rc == 0) ? safe_new_string_utf(env, hash) : nullptr;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeComputeRaHashBuffer(JNIEnv* env, jclass, jbyteArray data, jint platform) {
    if (!data) return nullptr;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return nullptr;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return nullptr;
    char hash[33] = {};
    int rc = storm_n64_compute_ra_hash_buffer(bytes, static_cast<size_t>(len), platform, hash);
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return (rc == 0) ? safe_new_string_utf(env, hash) : nullptr;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_setHardcoreMode(JNIEnv*, jclass, jlong handle, jboolean enabled) {
    return storm_n64_set_hardcore_mode(reinterpret_cast<StormN64Context*>(handle), enabled == JNI_TRUE ? 1 : 0);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_isHardcoreMode(JNIEnv*, jclass, jlong handle) {
    return storm_n64_get_hardcore_mode(reinterpret_cast<StormN64Context*>(handle)) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_raGetLoadedRomHash(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    char hash[33] = {};
    if (storm_n64_get_loaded_ra_hash(ctx, hash) != 0) return nullptr;
    return safe_new_string_utf(env, hash);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_raReset(JNIEnv*, jclass, jlong handle) {
    storm_n64_ra_reset(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_raClearAll(JNIEnv*, jclass, jlong handle) {
    storm_n64_ra_clear_all(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raActivateAchievement(JNIEnv* env, jclass, jlong handle, jint id, jstring memaddr) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !memaddr) return -1;
    return storm_n64_ra_activate_achievement(ctx, static_cast<uint32_t>(id), jstring_to_std(env, memaddr).c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_raDeactivateAchievement(JNIEnv*, jclass, jlong handle, jint id) {
    storm_n64_ra_deactivate_achievement(reinterpret_cast<StormN64Context*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raActivateLeaderboard(JNIEnv* env, jclass, jlong handle, jint id, jstring memaddr, jstring format) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !memaddr) return -1;
    return storm_n64_ra_activate_leaderboard(ctx, static_cast<uint32_t>(id),
                                             jstring_to_std(env, memaddr).c_str(),
                                             jstring_to_std(env, format).c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_raDeactivateLeaderboard(JNIEnv*, jclass, jlong handle, jint id) {
    storm_n64_ra_deactivate_leaderboard(reinterpret_cast<StormN64Context*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raActivateRichPresence(JNIEnv* env, jclass, jlong handle, jstring script) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return -1;
    return storm_n64_ra_activate_rich_presence(ctx, jstring_to_std(env, script).c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_raPollEvent(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    StormN64RaEvent ev{};
    if (storm_n64_ra_poll_event(ctx, &ev) == 0) return nullptr;
    char buf[256];
    std::snprintf(buf, sizeof(buf), "%d|%u|%d|%d|%s",
                  ev.type, ev.id, ev.value, ev.target, sanitize_field(ev.formatted).c_str());
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_raGetRichPresence(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    char buf[512] = {};
    int len = storm_n64_ra_get_rich_presence(ctx, buf, sizeof(buf));
    if (len < 0) return nullptr;
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jlong JNICALL
Java_ru_stormgames_n64_NativeCore_raGetAchievementMeasured(JNIEnv*, jclass, jlong handle, jint id) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return -1L;
    uint32_t val = 0, target = 0;
    if (storm_n64_ra_get_achievement_measured(ctx, static_cast<uint32_t>(id), &val, &target) != 0) return -1L;
    return (static_cast<jlong>(val) << 32) | static_cast<jlong>(target);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raGetAchievementState(JNIEnv*, jclass, jlong handle, jint id) {
    return storm_n64_ra_get_achievement_state(reinterpret_cast<StormN64Context*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jbyteArray JNICALL
Java_ru_stormgames_n64_NativeCore_raSerializeProgress(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    int needed = storm_n64_ra_serialize_progress(ctx, nullptr, 0);
    if (needed <= 0) return nullptr;
    std::vector<uint8_t> buf(static_cast<size_t>(needed));
    int wrote = storm_n64_ra_serialize_progress(ctx, buf.data(), needed);
    if (wrote <= 0) return nullptr;
    jbyteArray arr = env->NewByteArray(wrote);
    if (arr) env->SetByteArrayRegion(arr, 0, wrote, reinterpret_cast<const jbyte*>(buf.data()));
    return arr;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raDeserializeProgress(JNIEnv* env, jclass, jlong handle, jbyteArray data) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !data) return -1;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return -1;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return -1;
    int rc = storm_n64_ra_deserialize_progress(ctx, reinterpret_cast<const uint8_t*>(bytes), static_cast<int>(len));
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return rc;
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildLoginRequest(JNIEnv* env, jclass, jstring username, jstring password, jstring apiToken) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_login_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, password).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildStartSessionRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint gameId, jstring gameHash, jboolean hardcore) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_start_session_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(gameId),
        jstring_to_std(env, gameHash).c_str(),
        hardcore == JNI_TRUE ? 1 : 0,
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildAwardRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint achievementId, jboolean hardcore, jstring gameHash) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_award_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(achievementId),
        hardcore == JNI_TRUE ? 1 : 0,
        jstring_to_std(env, gameHash).c_str(),
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildLboardRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint lboardId, jint score, jstring gameHash) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_lboard_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(lboardId),
        score,
        jstring_to_std(env, gameHash).c_str(),
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildPingRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint gameId, jstring richPresence, jstring gameHash, jboolean hardcore) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_ping_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(gameId),
        jstring_to_std(env, richPresence).c_str(),
        jstring_to_std(env, gameHash).c_str(),
        hardcore == JNI_TRUE ? 1 : 0,
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStartLocal(JNIEnv* env, jclass, jlong handle, jstring gameTitle) {
    return static_cast<jint>(storm_n64_netplay_start_local(
        reinterpret_cast<StormN64Context*>(handle), jstring_to_std(env, gameTitle).c_str()));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStartLanHost(JNIEnv* env, jclass, jlong handle, jstring gameTitle, jstring roomName, jint tcpPort) {
    return static_cast<jint>(storm_n64_netplay_start_lan_host(
        reinterpret_cast<StormN64Context*>(handle),
        jstring_to_std(env, gameTitle).c_str(),
        jstring_to_std(env, roomName).c_str(),
        static_cast<uint16_t>(tcpPort)));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStartLanClient(JNIEnv* env, jclass, jlong handle, jstring hostIp, jint tcpPort) {
    return static_cast<jint>(storm_n64_netplay_start_lan_client(
        reinterpret_cast<StormN64Context*>(handle),
        jstring_to_std(env, hostIp).c_str(),
        static_cast<uint16_t>(tcpPort)));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStartInternet(JNIEnv* env, jclass, jlong handle, jint mode, jstring roomCode, jint playerSlot, jstring gameTitle) {
    return static_cast<jint>(storm_n64_netplay_start_internet(
        reinterpret_cast<StormN64Context*>(handle),
        static_cast<int>(mode),
        jstring_to_std(env, roomCode).c_str(),
        static_cast<int>(playerSlot),
        jstring_to_std(env, gameTitle).c_str(),
        nullptr, nullptr));
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayDiscoverLan(JNIEnv* env, jclass, jint timeoutMs) {
    StormNetplayLanRoom rooms[16]{};
    int n = storm_n64_netplay_discover_lan(rooms, 16, static_cast<int>(timeoutMs));
    if (n < 0) n = 0;
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    jobjectArray arr = env->NewObjectArray(n, strCls, nullptr);
    if (!arr || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    for (int i = 0; i < n; ++i) {
        char line[512]{};
        std::snprintf(line, sizeof(line), "%s|%u|%s|%s|%s|%d",
                      rooms[i].host_ip, static_cast<unsigned>(rooms[i].port),
                      rooms[i].room_name, rooms[i].emulator, rooms[i].game_title, rooms[i].player_count);
        jstring js = safe_new_string_utf(env, line);
        if (js) {
            env->SetObjectArrayElement(arr, i, js);
            env->DeleteLocalRef(js);
        }
    }
    return arr;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayPushRelayPacket(
    JNIEnv* env, jclass, jlong handle, jint frame, jint channel, jint playerSlot, jint flags, jbyteArray payload) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    jbyte* ptr = nullptr;
    jsize len = 0;
    if (payload) {
        len = env->GetArrayLength(payload);
        if (len > 0) {
            ptr = env->GetByteArrayElements(payload, nullptr);
            if (!ptr) return -1;
        }
    }
    int rc = storm_n64_netplay_push_relay_packet(
        ctx, static_cast<uint32_t>(frame), static_cast<uint16_t>(channel),
        static_cast<uint8_t>(playerSlot), static_cast<uint8_t>(flags),
        reinterpret_cast<const uint8_t*>(ptr), static_cast<uint16_t>(len > 0 ? len : 0));
    if (ptr) env->ReleaseByteArrayElements(payload, ptr, JNI_ABORT);
    return static_cast<jint>(rc);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayGetStatus(JNIEnv* env, jclass, jlong handle) {
    StormNetplayStatus st{};
    if (storm_n64_netplay_get_status(reinterpret_cast<StormN64Context*>(handle), &st) != 0) {
        return safe_new_string_utf(env, "");
    }
    char buf[384]{};
    std::snprintf(buf, sizeof(buf), "%d|%d|%d|%d|%d|%d|%llu|%llu|%s|%s",
                  st.mode, st.active, st.connected, st.player_slot, st.player_count, st.ping_ms,
                  static_cast<unsigned long long>(st.tx_packets),
                  static_cast<unsigned long long>(st.rx_packets),
                  st.room_code, st.status_text);
    return safe_new_string_utf(env, buf);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStop(JNIEnv*, jclass, jlong handle) {
    storm_n64_netplay_stop(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplaySetRelayInfo(JNIEnv*, jclass, jlong handle, jint playerCount, jint pingMs) {
    return static_cast<jint>(storm_n64_netplay_set_relay_info(
        reinterpret_cast<StormN64Context*>(handle), static_cast<int>(playerCount), static_cast<int>(pingMs)));
}

JNIEXPORT jbyteArray JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayPollOutboundPacket(JNIEnv* env, jclass, jlong handle) {
    uint32_t frame = 0;
    uint16_t channel = 0;
    uint8_t slot = 0, flags = 0;
    uint8_t payload[256]{};
    uint16_t plen = 0;
    if (!storm_n64_netplay_poll_outbound(reinterpret_cast<StormN64Context*>(handle),
                                         &frame, &channel, &slot, &flags,
                                         payload, static_cast<uint16_t>(sizeof(payload)), &plen)) {
        return nullptr;
    }
    const jsize total = static_cast<jsize>(8 + plen);
    jbyteArray out = env->NewByteArray(total);
    if (!out) return nullptr;
    uint8_t hdr[8] = {
        static_cast<uint8_t>((frame >> 24) & 0xFFu),
        static_cast<uint8_t>((frame >> 16) & 0xFFu),
        static_cast<uint8_t>((frame >> 8) & 0xFFu),
        static_cast<uint8_t>(frame & 0xFFu),
        static_cast<uint8_t>((channel >> 8) & 0xFFu),
        static_cast<uint8_t>(channel & 0xFFu),
        slot,
        flags,
    };
    env->SetByteArrayRegion(out, 0, 8, reinterpret_cast<const jbyte*>(hdr));
    if (plen > 0) env->SetByteArrayRegion(out, 8, plen, reinterpret_cast<const jbyte*>(payload));
    return out;
}

} // extern "C"

#endif // ANDROID
