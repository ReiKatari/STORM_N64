#ifndef STORM_NETPLAY_TRANSPORT_HPP
#define STORM_NETPLAY_TRANSPORT_HPP

#include <atomic>
#include <cstdint>
#include <deque>
#include <functional>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

namespace storm {

enum StormMpMode : int {
    STORM_MP_NONE                = 0,
    STORM_MP_LOCAL               = 1,
    STORM_MP_LAN_HOST            = 2,
    STORM_MP_LAN_CLIENT          = 3,
    STORM_MP_INTERNET_HOST       = 4,
    STORM_MP_INTERNET_CLIENT     = 5,
    STORM_MP_LOCAL_NET_HOST      = 6, // Local Link / Wireless / LAN tunnel over Internet
    STORM_MP_LOCAL_NET_CLIENT    = 7,
};

struct StormMpPacket {
    uint32_t frame = 0;
    uint16_t channel = 0; // 0=pad_input, 1=link_byte, 2=link_block, 3=ping, 4=pong, 5=state_sync
    uint8_t player_slot = 0;
    uint8_t flags = 0;
    std::vector<uint8_t> payload;
};

struct StormMpStatus {
    int mode = STORM_MP_NONE;
    bool active = false;
    bool connected = false;
    int player_slot = 0;
    int player_count = 1;
    int ping_ms = 0;
    uint64_t tx_packets = 0;
    uint64_t rx_packets = 0;
    std::string room_code;
    std::string status_text;
};

struct StormMpLanRoom {
    std::string host_ip;
    uint16_t port = 54325;
    std::string room_name;
    std::string emulator;
    std::string game_title;
    int player_count = 1;
};

/**
 * Lock-free SPSC/triple-buffer helper for zero-wait video frame publication.
 */
template <typename FrameT>
class StormTripleBuffer {
public:
    void reset() {
        ready_state_.store(1u, std::memory_order_relaxed);
        write_idx_ = 0;
        read_idx_ = 2;
    }

    FrameT& begin_write() { return slots_[write_idx_]; }

    void publish_write() {
        uint32_t next_ready = (static_cast<uint32_t>(write_idx_) & 0x3u) | 0x8u; // bit 3 = fresh frame
        uint32_t prev = ready_state_.exchange(next_ready, std::memory_order_acq_rel);
        write_idx_ = static_cast<int>(prev & 0x3u);
    }

    bool try_acquire_read(FrameT** out_frame) {
        uint32_t cur = ready_state_.load(std::memory_order_acquire);
        if ((cur & 0x8u) == 0) {
            return false;
        }
        uint32_t desired_swap = (static_cast<uint32_t>(read_idx_) & 0x3u); // clear fresh bit
        uint32_t prev = ready_state_.exchange(desired_swap, std::memory_order_acq_rel);
        read_idx_ = static_cast<int>(prev & 0x3u);
        *out_frame = &slots_[read_idx_];
        return true;
    }

    const FrameT& current_read() const { return slots_[read_idx_]; }

private:
    FrameT slots_[3]{};
    int write_idx_ = 0;
    int read_idx_ = 2;
    std::atomic<uint32_t> ready_state_{1u}; // middle spare slot = 1
};

/**
 * Cross-platform Local / LAN UDP+TCP / Internet Room Relay / Local-over-Internet
 * virtual link & lockstep input transport engine.
 */
class StormNetplayTransport {
public:
    using RelaySendFn = std::function<bool(const std::string& room_code, const StormMpPacket& pkt)>;

    StormNetplayTransport();
    ~StormNetplayTransport();

    // Start local/LAN session directly in C++ sockets (port default 54325)
    bool start_local_loopback(const std::string& emulator_name, const std::string& game_title);
    bool start_lan_host(const std::string& emulator_name, const std::string& game_title,
                        const std::string& room_name, uint16_t tcp_port = 54325);
    bool start_lan_client(const std::string& host_ip, uint16_t tcp_port = 54325);

    // Start Internet or Local-over-Internet session backed by external Kotlin/C# HTTP relay
    // or built-in direct TCP/UDP punch + relay bridge
    bool start_internet_room(int mode, const std::string& room_code, int player_slot,
                             const std::string& emulator_name, const std::string& game_title,
                             RelaySendFn relay_push_cb = nullptr);

    void stop();

    bool send_packet(const StormMpPacket& pkt);
    bool poll_packet(StormMpPacket& out_pkt);
    bool poll_outbound_packet(StormMpPacket& out_pkt);

    // Convenience helper for deterministic 32-bit pad + analog stick exchange per frame
    bool send_input_state(uint32_t frame, uint8_t player_slot, uint32_t pad_mask,
                          int16_t stick_x = 0, int16_t stick_y = 0);
    bool poll_remote_input(uint32_t& out_frame, uint8_t& out_player_slot, uint32_t& out_pad_mask,
                           int16_t* out_stick_x = nullptr, int16_t* out_stick_y = nullptr);

    // Inject incoming packet fetched from HTTP/JSON Internet Relay (stormgamesworld.ru)
    void push_incoming_relay_packet(const StormMpPacket& pkt);
    void set_relay_player_count(int count, int ping_ms);

    StormMpStatus get_status() const;

    static std::vector<StormMpLanRoom> discover_lan_rooms(int timeout_ms = 600);

private:
    void close_sockets();
    void lan_host_thread_fn();
    void lan_client_thread_fn();
    void lan_beacon_thread_fn();
    void enqueue_rx(const StormMpPacket& pkt);

    static std::vector<uint8_t> serialize_wire(const StormMpPacket& pkt);
    static bool send_all_bytes(int64_t sock, const uint8_t* data, size_t len);
    static bool recv_wire_packet(int64_t sock, StormMpPacket& out_pkt);

    mutable std::mutex mu_;
    std::atomic<int> mode_{STORM_MP_NONE};
    std::atomic<bool> running_{false};
    std::atomic<bool> connected_{false};
    std::atomic<int> player_slot_{0};
    std::atomic<int> player_count_{1};
    std::atomic<int> ping_ms_{0};
    std::atomic<uint64_t> tx_packets_{0};
    std::atomic<uint64_t> rx_packets_{0};

    uint16_t port_ = 54325;
    std::string host_ip_;
    std::string room_code_;
    std::string room_name_;
    std::string emulator_name_;
    std::string game_title_;

    RelaySendFn relay_push_cb_;

    int64_t listen_sock_ = -1;
    int64_t client_sock_ = -1;
    std::vector<int64_t> peer_socks_;

    std::mutex rx_mu_;
    std::deque<StormMpPacket> rx_queue_;
    std::mutex tx_mu_;
    std::deque<StormMpPacket> tx_queue_;

    std::thread net_thread_;
    std::thread beacon_thread_;
};

} // namespace storm

#endif // STORM_NETPLAY_TRANSPORT_HPP
