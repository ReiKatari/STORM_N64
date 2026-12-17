#include "storm_netplay_transport.hpp"
#include <algorithm>
#include <chrono>
#include <cstring>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <winsock2.h>
#include <ws2tcpip.h>
using storm_sock_len_t = int;
#define STORM_CLOSE_SOCKET(s) closesocket(static_cast<SOCKET>(s))
#else
#include <arpa/inet.h>
#include <fcntl.h>
#include <netdb.h>
#include <netinet/in.h>
#include <netinet/tcp.h>
#include <sys/select.h>
#include <sys/socket.h>
#include <unistd.h>
using storm_sock_len_t = socklen_t;
#define STORM_CLOSE_SOCKET(s) close(static_cast<int>(s))
#endif

namespace storm {

namespace {

constexpr uint16_t kLanBeaconUdpPort = 54321;
constexpr uint8_t kWireMagic0 = 0x53; // 'S'
constexpr uint8_t kWireMagic1 = 0x4D; // 'M'

std::mutex g_wsa_mu;
int g_wsa_ref = 0;

void net_startup() {
#ifdef _WIN32
    std::lock_guard<std::mutex> lk(g_wsa_mu);
    if (g_wsa_ref == 0) {
        WSADATA wsa{};
        WSAStartup(MAKEWORD(2, 2), &wsa);
    }
    ++g_wsa_ref;
#endif
}

void net_shutdown() {
#ifdef _WIN32
    std::lock_guard<std::mutex> lk(g_wsa_mu);
    if (g_wsa_ref > 0 && --g_wsa_ref == 0) {
        WSACleanup();
    }
#endif
}

void set_socket_nodelay(int64_t s) {
    if (s < 0) return;
    int one = 1;
#ifdef _WIN32
    setsockopt(static_cast<SOCKET>(s), IPPROTO_TCP, TCP_NODELAY, reinterpret_cast<const char*>(&one), sizeof(one));
#else
    setsockopt(static_cast<int>(s), IPPROTO_TCP, TCP_NODELAY, &one, sizeof(one));
#endif
}

void set_socket_nonblocking(int64_t s, bool nb) {
    if (s < 0) return;
#ifdef _WIN32
    u_long mode = nb ? 1UL : 0UL;
    ioctlsocket(static_cast<SOCKET>(s), FIONBIO, &mode);
#else
    int flags = fcntl(static_cast<int>(s), F_GETFL, 0);
    if (flags >= 0) {
        fcntl(static_cast<int>(s), F_SETFL, nb ? (flags | O_NONBLOCK) : (flags & ~O_NONBLOCK));
    }
#endif
}

} // namespace

StormNetplayTransport::StormNetplayTransport() {
    net_startup();
}

StormNetplayTransport::~StormNetplayTransport() {
    stop();
    net_shutdown();
}

void StormNetplayTransport::close_sockets() {
    if (listen_sock_ >= 0) {
        STORM_CLOSE_SOCKET(listen_sock_);
        listen_sock_ = -1;
    }
    if (client_sock_ >= 0) {
        STORM_CLOSE_SOCKET(client_sock_);
        client_sock_ = -1;
    }
    for (int64_t s : peer_socks_) {
        if (s >= 0) STORM_CLOSE_SOCKET(s);
    }
    peer_socks_.clear();
}

void StormNetplayTransport::stop() {
    running_.store(false, std::memory_order_release);
    close_sockets();
    if (net_thread_.joinable()) net_thread_.join();
    if (beacon_thread_.joinable()) beacon_thread_.join();

    mode_.store(STORM_MP_NONE, std::memory_order_release);
    connected_.store(false, std::memory_order_release);
    player_slot_.store(0, std::memory_order_release);
    player_count_.store(1, std::memory_order_release);
    ping_ms_.store(0, std::memory_order_release);

    {
        std::lock_guard<std::mutex> lk(mu_);
        relay_push_cb_ = nullptr;
        room_code_.clear();
    }
    {
        std::lock_guard<std::mutex> lk(rx_mu_);
        rx_queue_.clear();
    }
    {
        std::lock_guard<std::mutex> lk(tx_mu_);
        tx_queue_.clear();
    }
}

bool StormNetplayTransport::start_local_loopback(const std::string& emulator_name, const std::string& game_title) {
    stop();
    {
        std::lock_guard<std::mutex> lk(mu_);
        emulator_name_ = emulator_name;
        game_title_ = game_title;
        room_code_ = "LOCAL";
    }
    mode_.store(STORM_MP_LOCAL, std::memory_order_release);
    running_.store(true, std::memory_order_release);
    connected_.store(true, std::memory_order_release);
    player_slot_.store(0, std::memory_order_release);
    player_count_.store(2, std::memory_order_release);
    ping_ms_.store(0, std::memory_order_release);
    return true;
}

bool StormNetplayTransport::start_lan_host(const std::string& emulator_name, const std::string& game_title,
                                           const std::string& room_name, uint16_t tcp_port) {
    stop();
    {
        std::lock_guard<std::mutex> lk(mu_);
        emulator_name_ = emulator_name;
        game_title_ = game_title;
        room_name_ = room_name.empty() ? "STORM Room" : room_name;
        port_ = tcp_port;
        room_code_ = "LAN:" + std::to_string(tcp_port);
    }

#ifdef _WIN32
    SOCKET ls = socket(AF_INET, SOCK_STREAM, IPPROTO_TCP);
    if (ls == INVALID_SOCKET) return false;
#else
    int ls = socket(AF_INET, SOCK_STREAM, 0);
    if (ls < 0) return false;
#endif
    int reuse = 1;
    setsockopt(ls, SOL_SOCKET, SO_REUSEADDR, reinterpret_cast<const char*>(&reuse), sizeof(reuse));

    sockaddr_in addr{};
    addr.sin_family = AF_INET;
    addr.sin_addr.s_addr = htonl(INADDR_ANY);
    addr.sin_port = htons(tcp_port);

    if (bind(ls, reinterpret_cast<const sockaddr*>(&addr), sizeof(addr)) != 0 || listen(ls, 4) != 0) {
        STORM_CLOSE_SOCKET(ls);
        return false;
    }

    set_socket_nonblocking(static_cast<int64_t>(ls), true);
    listen_sock_ = static_cast<int64_t>(ls);

    mode_.store(STORM_MP_LAN_HOST, std::memory_order_release);
    running_.store(true, std::memory_order_release);
    connected_.store(false, std::memory_order_release);
    player_slot_.store(0, std::memory_order_release);
    player_count_.store(1, std::memory_order_release);

    net_thread_ = std::thread(&StormNetplayTransport::lan_host_thread_fn, this);
    beacon_thread_ = std::thread(&StormNetplayTransport::lan_beacon_thread_fn, this);
    return true;
}

bool StormNetplayTransport::start_lan_client(const std::string& host_ip, uint16_t tcp_port) {
    stop();
    {
        std::lock_guard<std::mutex> lk(mu_);
        host_ip_ = host_ip.empty() ? "127.0.0.1" : host_ip;
        port_ = tcp_port;
        room_code_ = host_ip_ + ":" + std::to_string(tcp_port);
    }

#ifdef _WIN32
    SOCKET cs = socket(AF_INET, SOCK_STREAM, IPPROTO_TCP);
    if (cs == INVALID_SOCKET) return false;
#else
    int cs = socket(AF_INET, SOCK_STREAM, 0);
    if (cs < 0) return false;
#endif

    sockaddr_in addr{};
    addr.sin_family = AF_INET;
    addr.sin_port = htons(tcp_port);
    if (inet_pton(AF_INET, host_ip_.c_str(), &addr.sin_addr) != 1) {
        STORM_CLOSE_SOCKET(cs);
        return false;
    }
    if (connect(cs, reinterpret_cast<const sockaddr*>(&addr), sizeof(addr)) != 0) {
        STORM_CLOSE_SOCKET(cs);
        return false;
    }

    set_socket_nodelay(static_cast<int64_t>(cs));
    set_socket_nonblocking(static_cast<int64_t>(cs), true);
    client_sock_ = static_cast<int64_t>(cs);

    mode_.store(STORM_MP_LAN_CLIENT, std::memory_order_release);
    running_.store(true, std::memory_order_release);
    connected_.store(true, std::memory_order_release);
    player_slot_.store(1, std::memory_order_release);
    player_count_.store(2, std::memory_order_release);

    net_thread_ = std::thread(&StormNetplayTransport::lan_client_thread_fn, this);
    return true;
}

bool StormNetplayTransport::start_internet_room(int mode, const std::string& room_code, int player_slot,
                                                const std::string& emulator_name, const std::string& game_title,
                                                RelaySendFn relay_push_cb) {
    stop();
    {
        std::lock_guard<std::mutex> lk(mu_);
        room_code_ = room_code;
        emulator_name_ = emulator_name;
        game_title_ = game_title;
        relay_push_cb_ = std::move(relay_push_cb);
    }
    mode_.store(mode, std::memory_order_release);
    running_.store(true, std::memory_order_release);
    connected_.store(true, std::memory_order_release);
    player_slot_.store(player_slot, std::memory_order_release);
    player_count_.store(player_slot > 0 ? player_slot + 1 : 1, std::memory_order_release);
    return true;
}

std::vector<uint8_t> StormNetplayTransport::serialize_wire(const StormMpPacket& pkt) {
    const uint16_t pay_len = static_cast<uint16_t>(std::min<size_t>(pkt.payload.size(), 60000u));
    std::vector<uint8_t> buf(10 + pay_len);
    buf[0] = kWireMagic0;
    buf[1] = kWireMagic1;
    buf[2] = pkt.player_slot;
    buf[3] = pkt.flags;
    buf[4] = static_cast<uint8_t>(pkt.channel & 0xFFu);
    buf[5] = static_cast<uint8_t>((pkt.channel >> 8) & 0xFFu);
    buf[6] = static_cast<uint8_t>(pkt.frame & 0xFFu);
    buf[7] = static_cast<uint8_t>((pkt.frame >> 8) & 0xFFu);
    buf[8] = static_cast<uint8_t>(pay_len & 0xFFu);
    buf[9] = static_cast<uint8_t>((pay_len >> 8) & 0xFFu);
    if (pay_len > 0) {
        std::memcpy(buf.data() + 10, pkt.payload.data(), pay_len);
    }
    return buf;
}

bool StormNetplayTransport::send_all_bytes(int64_t sock, const uint8_t* data, size_t len) {
    if (sock < 0 || !data || len == 0) return false;
    size_t sent = 0;
    int retries = 0;
    while (sent < len) {
#ifdef _WIN32
        int n = send(static_cast<SOCKET>(sock), reinterpret_cast<const char*>(data + sent), static_cast<int>(len - sent), 0);
#else
        ssize_t n = send(static_cast<int>(sock), data + sent, len - sent, MSG_NOSIGNAL);
#endif
        if (n > 0) {
            sent += static_cast<size_t>(n);
            retries = 0;
            continue;
        }
        if (++retries > 20) return false;
        std::this_thread::sleep_for(std::chrono::microseconds(250));
    }
    return true;
}

bool StormNetplayTransport::recv_wire_packet(int64_t sock, StormMpPacket& out_pkt) {
    if (sock < 0) return false;
    uint8_t hdr[10]{};
#ifdef _WIN32
    int n = recv(static_cast<SOCKET>(sock), reinterpret_cast<char*>(hdr), 10, MSG_PEEK);
#else
    ssize_t n = recv(static_cast<int>(sock), hdr, 10, MSG_PEEK);
#endif
    if (n < 10) return false;
    if (hdr[0] != kWireMagic0 || hdr[1] != kWireMagic1) {
        uint8_t trash = 0;
#ifdef _WIN32
        recv(static_cast<SOCKET>(sock), reinterpret_cast<char*>(&trash), 1, 0);
#else
        recv(static_cast<int>(sock), reinterpret_cast<char*>(&trash), 1, 0);
#endif
        return false;
    }
    const uint16_t pay_len = static_cast<uint16_t>(hdr[8]) | (static_cast<uint16_t>(hdr[9]) << 8);
    if (pay_len > 60000u) return false;

    std::vector<uint8_t> full(10 + pay_len);
    size_t got = 0;
    int spins = 0;
    while (got < full.size()) {
#ifdef _WIN32
        int r = recv(static_cast<SOCKET>(sock), reinterpret_cast<char*>(full.data() + got), static_cast<int>(full.size() - got), 0);
#else
        ssize_t r = recv(static_cast<int>(sock), full.data() + got, full.size() - got, 0);
#endif
        if (r > 0) {
            got += static_cast<size_t>(r);
        } else {
            if (++spins > 50) return false;
            std::this_thread::sleep_for(std::chrono::microseconds(200));
        }
    }

    out_pkt.player_slot = full[2];
    out_pkt.flags = full[3];
    out_pkt.channel = static_cast<uint16_t>(full[4]) | (static_cast<uint16_t>(full[5]) << 8);
    out_pkt.frame = static_cast<uint32_t>(full[6]) | (static_cast<uint32_t>(full[7]) << 8);
    out_pkt.payload.assign(full.begin() + 10, full.end());
    return true;
}

void StormNetplayTransport::enqueue_rx(const StormMpPacket& pkt) {
    std::lock_guard<std::mutex> lk(rx_mu_);
    if (rx_queue_.size() > 512) rx_queue_.pop_front();
    rx_queue_.push_back(pkt);
    rx_packets_.fetch_add(1, std::memory_order_relaxed);
}

bool StormNetplayTransport::send_packet(const StormMpPacket& pkt) {
    if (!running_.load(std::memory_order_acquire)) return false;
    const int m = mode_.load(std::memory_order_acquire);
    tx_packets_.fetch_add(1, std::memory_order_relaxed);

    if (m == STORM_MP_LOCAL) {
        enqueue_rx(pkt);
        return true;
    }
    if (m == STORM_MP_INTERNET_HOST || m == STORM_MP_INTERNET_CLIENT ||
        m == STORM_MP_LOCAL_NET_HOST || m == STORM_MP_LOCAL_NET_CLIENT) {
        RelaySendFn cb;
        std::string code;
        {
            std::lock_guard<std::mutex> lk(mu_);
            cb = relay_push_cb_;
            code = room_code_;
        }
        if (cb) return cb(code, pkt);
        {
            std::lock_guard<std::mutex> lk(tx_mu_);
            if (tx_queue_.size() > 128) tx_queue_.pop_front();
            tx_queue_.push_back(pkt);
        }
        return true;
    }

    auto wire = serialize_wire(pkt);
    std::lock_guard<std::mutex> lk(mu_);
    bool ok = false;
    if (m == STORM_MP_LAN_HOST) {
        for (int64_t ps : peer_socks_) {
            if (ps >= 0 && send_all_bytes(ps, wire.data(), wire.size())) ok = true;
        }
    } else if (m == STORM_MP_LAN_CLIENT && client_sock_ >= 0) {
        ok = send_all_bytes(client_sock_, wire.data(), wire.size());
    }
    return ok;
}

bool StormNetplayTransport::poll_packet(StormMpPacket& out_pkt) {
    std::lock_guard<std::mutex> lk(rx_mu_);
    if (rx_queue_.empty()) return false;
    out_pkt = std::move(rx_queue_.front());
    rx_queue_.pop_front();
    return true;
}

bool StormNetplayTransport::poll_outbound_packet(StormMpPacket& out_pkt) {
    std::lock_guard<std::mutex> lk(tx_mu_);
    if (tx_queue_.empty()) return false;
    out_pkt = std::move(tx_queue_.front());
    tx_queue_.pop_front();
    return true;
}

bool StormNetplayTransport::send_input_state(uint32_t frame, uint8_t player_slot, uint32_t pad_mask,
                                             int16_t stick_x, int16_t stick_y) {
    StormMpPacket pkt{};
    pkt.frame = frame;
    pkt.channel = 0;
    pkt.player_slot = player_slot;
    const uint16_t ux = static_cast<uint16_t>(stick_x);
    const uint16_t uy = static_cast<uint16_t>(stick_y);
    pkt.payload = {
        static_cast<uint8_t>(pad_mask & 0xFFu),
        static_cast<uint8_t>((pad_mask >> 8) & 0xFFu),
        static_cast<uint8_t>((pad_mask >> 16) & 0xFFu),
        static_cast<uint8_t>((pad_mask >> 24) & 0xFFu),
        static_cast<uint8_t>(ux & 0xFFu),
        static_cast<uint8_t>((ux >> 8) & 0xFFu),
        static_cast<uint8_t>(uy & 0xFFu),
        static_cast<uint8_t>((uy >> 8) & 0xFFu),
    };
    return send_packet(pkt);
}

bool StormNetplayTransport::poll_remote_input(uint32_t& out_frame, uint8_t& out_player_slot, uint32_t& out_pad_mask,
                                              int16_t* out_stick_x, int16_t* out_stick_y) {
    StormMpPacket pkt{};
    if (!poll_packet(pkt) || pkt.channel != 0 || pkt.payload.size() < 4) return false;
    out_frame = pkt.frame;
    out_player_slot = pkt.player_slot;
    out_pad_mask = static_cast<uint32_t>(pkt.payload[0]) |
                   (static_cast<uint32_t>(pkt.payload[1]) << 8) |
                   (static_cast<uint32_t>(pkt.payload[2]) << 16) |
                   (static_cast<uint32_t>(pkt.payload[3]) << 24);
    if (pkt.payload.size() >= 8) {
        const uint16_t ux = static_cast<uint16_t>(pkt.payload[4]) |
                            (static_cast<uint16_t>(pkt.payload[5]) << 8);
        const uint16_t uy = static_cast<uint16_t>(pkt.payload[6]) |
                            (static_cast<uint16_t>(pkt.payload[7]) << 8);
        if (out_stick_x) *out_stick_x = static_cast<int16_t>(ux);
        if (out_stick_y) *out_stick_y = static_cast<int16_t>(uy);
    } else {
        if (out_stick_x) *out_stick_x = 0;
        if (out_stick_y) *out_stick_y = 0;
    }
    return true;
}

void StormNetplayTransport::push_incoming_relay_packet(const StormMpPacket& pkt) {
    enqueue_rx(pkt);
}

void StormNetplayTransport::set_relay_player_count(int count, int ping_ms) {
    player_count_.store(std::max(1, count), std::memory_order_release);
    ping_ms_.store(std::max(0, ping_ms), std::memory_order_release);
    connected_.store(count >= 2, std::memory_order_release);
}

StormMpStatus StormNetplayTransport::get_status() const {
    StormMpStatus st{};
    st.mode = mode_.load(std::memory_order_acquire);
    st.active = running_.load(std::memory_order_acquire);
    st.connected = connected_.load(std::memory_order_acquire);
    st.player_slot = player_slot_.load(std::memory_order_acquire);
    st.player_count = player_count_.load(std::memory_order_acquire);
    st.ping_ms = ping_ms_.load(std::memory_order_acquire);
    st.tx_packets = tx_packets_.load(std::memory_order_relaxed);
    st.rx_packets = rx_packets_.load(std::memory_order_relaxed);
    std::lock_guard<std::mutex> lk(mu_);
    st.room_code = room_code_;
    st.status_text = st.connected ? "Connected" : (st.active ? "Waiting for peer" : "Offline");
    return st;
}

void StormNetplayTransport::lan_host_thread_fn() {
    while (running_.load(std::memory_order_acquire)) {
        if (listen_sock_ >= 0) {
            sockaddr_in peer_addr{};
            storm_sock_len_t slen = sizeof(peer_addr);
#ifdef _WIN32
            SOCKET acc = accept(static_cast<SOCKET>(listen_sock_), reinterpret_cast<sockaddr*>(&peer_addr), &slen);
            if (acc != INVALID_SOCKET) {
#else
            int acc = accept(static_cast<int>(listen_sock_), reinterpret_cast<sockaddr*>(&peer_addr), &slen);
            if (acc >= 0) {
#endif
                set_socket_nodelay(static_cast<int64_t>(acc));
                set_socket_nonblocking(static_cast<int64_t>(acc), true);
                std::lock_guard<std::mutex> lk(mu_);
                peer_socks_.push_back(static_cast<int64_t>(acc));
                connected_.store(true, std::memory_order_release);
                player_count_.store(static_cast<int>(peer_socks_.size()) + 1, std::memory_order_release);
            }
        }
        std::vector<int64_t> copy_peers;
        {
            std::lock_guard<std::mutex> lk(mu_);
            copy_peers = peer_socks_;
        }
        bool any_rx = false;
        for (int64_t ps : copy_peers) {
            StormMpPacket pkt{};
            while (recv_wire_packet(ps, pkt)) {
                enqueue_rx(pkt);
                any_rx = true;
            }
        }
        if (!any_rx) std::this_thread::sleep_for(std::chrono::milliseconds(2));
    }
}

void StormNetplayTransport::lan_client_thread_fn() {
    while (running_.load(std::memory_order_acquire)) {
        StormMpPacket pkt{};
        bool any_rx = false;
        while (recv_wire_packet(client_sock_, pkt)) {
            enqueue_rx(pkt);
            any_rx = true;
        }
        if (!any_rx) std::this_thread::sleep_for(std::chrono::milliseconds(2));
    }
}

void StormNetplayTransport::lan_beacon_thread_fn() {
#ifdef _WIN32
    SOCKET us = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    if (us == INVALID_SOCKET) return;
#else
    int us = socket(AF_INET, SOCK_DGRAM, 0);
    if (us < 0) return;
#endif
    int bcast = 1;
    setsockopt(us, SOL_SOCKET, SO_BROADCAST, reinterpret_cast<const char*>(&bcast), sizeof(bcast));
    sockaddr_in dst{};
    dst.sin_family = AF_INET;
    dst.sin_addr.s_addr = htonl(INADDR_BROADCAST);
    dst.sin_port = htons(kLanBeaconUdpPort);

    while (running_.load(std::memory_order_acquire)) {
        std::string msg;
        {
            std::lock_guard<std::mutex> lk(mu_);
            msg = "STORM_LAN|" + std::to_string(port_) + "|" + emulator_name_ + "|" + room_name_ + "|" + game_title_ + "|" + std::to_string(player_count_.load());
        }
        sendto(us, msg.c_str(), static_cast<int>(msg.size()), 0, reinterpret_cast<const sockaddr*>(&dst), sizeof(dst));
        for (int i = 0; i < 10 && running_.load(std::memory_order_acquire); ++i) {
            std::this_thread::sleep_for(std::chrono::milliseconds(100));
        }
    }
    STORM_CLOSE_SOCKET(us);
}

std::vector<StormMpLanRoom> StormNetplayTransport::discover_lan_rooms(int timeout_ms) {
    net_startup();
    std::vector<StormMpLanRoom> out;
#ifdef _WIN32
    SOCKET us = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    if (us == INVALID_SOCKET) { net_shutdown(); return out; }
#else
    int us = socket(AF_INET, SOCK_DGRAM, 0);
    if (us < 0) { net_shutdown(); return out; }
#endif
    int reuse = 1;
    setsockopt(us, SOL_SOCKET, SO_REUSEADDR, reinterpret_cast<const char*>(&reuse), sizeof(reuse));
    sockaddr_in bind_addr{};
    bind_addr.sin_family = AF_INET;
    bind_addr.sin_addr.s_addr = htonl(INADDR_ANY);
    bind_addr.sin_port = htons(kLanBeaconUdpPort);
    if (bind(us, reinterpret_cast<const sockaddr*>(&bind_addr), sizeof(bind_addr)) != 0) {
        STORM_CLOSE_SOCKET(us);
        net_shutdown();
        return out;
    }
    set_socket_nonblocking(static_cast<int64_t>(us), true);

    const auto deadline = std::chrono::steady_clock::now() + std::chrono::milliseconds(std::clamp(timeout_ms, 100, 3000));
    while (std::chrono::steady_clock::now() < deadline) {
        char buf[512]{};
        sockaddr_in src{};
        storm_sock_len_t srclen = sizeof(src);
        int n = static_cast<int>(recvfrom(us, buf, sizeof(buf) - 1, 0, reinterpret_cast<sockaddr*>(&src), &srclen));
        if (n > 10) {
            std::string s(buf, static_cast<size_t>(n));
            if (s.rfind("STORM_LAN|", 0) == 0) {
                char ip_str[64]{};
                inet_ntop(AF_INET, &src.sin_addr, ip_str, sizeof(ip_str));
                // Parse pipe fields
                std::vector<std::string> parts;
                size_t start = 0;
                while (start <= s.size()) {
                    size_t pos = s.find('|', start);
                    if (pos == std::string::npos) { parts.push_back(s.substr(start)); break; }
                    parts.push_back(s.substr(start, pos - start));
                    start = pos + 1;
                }
                if (parts.size() >= 6) {
                    StormMpLanRoom r{};
                    r.host_ip = ip_str;
                    r.port = static_cast<uint16_t>(std::atoi(parts[1].c_str()));
                    r.emulator = parts[2];
                    r.room_name = parts[3];
                    r.game_title = parts[4];
                    r.player_count = std::atoi(parts[5].c_str());
                    out.push_back(r);
                }
            }
        } else {
            std::this_thread::sleep_for(std::chrono::milliseconds(20));
        }
    }
    STORM_CLOSE_SOCKET(us);
    net_shutdown();
    return out;
}

} // namespace storm
