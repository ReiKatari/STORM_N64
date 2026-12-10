#include "storm_internal.hpp"
#include <cctype>
#include <cstdlib>
#include <string>
#include <vector>

namespace storm {

namespace {

std::string trim_upper(const std::string& s) {
    size_t a = 0;
    while (a < s.size() && std::isspace(static_cast<unsigned char>(s[a]))) ++a;
    size_t b = s.size();
    while (b > a && std::isspace(static_cast<unsigned char>(s[b - 1]))) --b;
    std::string out;
    out.reserve(b - a);
    for (size_t i = a; i < b; ++i) {
        out.push_back(static_cast<char>(std::toupper(static_cast<unsigned char>(s[i]))));
    }
    return out;
}

bool is_hex_str(const std::string& s) {
    if (s.empty()) return false;
    for (char c : s) {
        if (!std::isxdigit(static_cast<unsigned char>(c))) return false;
    }
    return true;
}

int gg_letter_val(char c) {
    static const char* kGgAlphabet = "APZLGITYEOXUKSVN";
    for (int i = 0; i < 16; ++i) {
        if (kGgAlphabet[i] == c) return i;
    }
    return -1;
}

bool decode_nes_game_genie(const std::string& gg, NormalizedCheatLine& out) {
    if (gg.size() != 6 && gg.size() != 8) return false;
    int n[8] = {};
    for (size_t i = 0; i < gg.size(); ++i) {
        n[i] = gg_letter_val(gg[i]);
        if (n[i] < 0) return false;
    }
    uint32_t addr = 0x8000u +
        static_cast<uint32_t>(((n[3] & 7) << 12) | ((n[5] & 7) << 8) | ((n[4] & 8) << 8) |
                              ((n[2] & 7) << 4) | ((n[1] & 8) << 4) | (n[4] & 7) | (n[3] & 8));
    uint32_t val = 0;
    if (gg.size() == 6) {
        val = static_cast<uint32_t>(((n[1] & 7) << 4) | ((n[0] & 8) << 4) | (n[0] & 7) | (n[5] & 8));
        out.has_cmp = false;
    } else {
        val = static_cast<uint32_t>(((n[1] & 7) << 4) | ((n[0] & 8) << 4) | (n[0] & 7) | (n[7] & 8));
        out.cmp = static_cast<uint8_t>(((n[7] & 7) << 4) | ((n[6] & 8) << 4) | (n[6] & 7) | (n[5] & 8));
        out.has_cmp = true;
    }
    out.format = 3;
    out.addr = addr;
    out.val = val;
    out.code = gg;
    return true;
}

} // namespace

std::vector<NormalizedCheatLine> parse_and_normalize_cheat_lines(const char* raw_code, int /*platform*/) {
    std::vector<NormalizedCheatLine> out;
    if (!raw_code) return out;

    std::string cur;
    auto flush = [&]() {
        std::string line = trim_upper(cur);
        cur.clear();
        if (line.empty()) return;

        std::string compact;
        compact.reserve(line.size());
        for (char c : line) {
            if (!std::isspace(static_cast<unsigned char>(c)) && c != '-') {
                compact.push_back(c);
            }
        }
        if (compact.empty()) return;

        NormalizedCheatLine item;
        item.code = compact;

        // Raw ADDR?CMP:VAL or ADDR:VAL or ADDR=VAL
        auto qmark = compact.find('?');
        auto colon = compact.find(':');
        if (colon == std::string::npos) colon = compact.find('=');
        if (colon != std::string::npos) {
            if (qmark != std::string::npos && qmark < colon) {
                std::string a = compact.substr(0, qmark);
                std::string c = compact.substr(qmark + 1, colon - qmark - 1);
                std::string v = compact.substr(colon + 1);
                if (is_hex_str(a) && is_hex_str(c) && is_hex_str(v)) {
                    item.format = 4;
                    item.addr = static_cast<uint32_t>(std::strtoul(a.c_str(), nullptr, 16));
                    item.cmp = static_cast<uint8_t>(std::strtoul(c.c_str(), nullptr, 16));
                    item.val = static_cast<uint32_t>(std::strtoul(v.c_str(), nullptr, 16));
                    item.has_cmp = true;
                    out.push_back(std::move(item));
                    return;
                }
            } else {
                std::string lhs = compact.substr(0, colon);
                std::string rhs = compact.substr(colon + 1);
                if (is_hex_str(lhs) && is_hex_str(rhs)) {
                    item.format = 4;
                    item.addr = static_cast<uint32_t>(std::strtoul(lhs.c_str(), nullptr, 16));
                    item.val = static_cast<uint32_t>(std::strtoul(rhs.c_str(), nullptr, 16));
                    out.push_back(std::move(item));
                    return;
                }
            }
        }

        // NES Game Genie (6 or 8 letters from APZLGITYEOXUKSVN)
        if (decode_nes_game_genie(compact, item)) {
            out.push_back(std::move(item));
            return;
        }

        // Pro Action Rocky (8 hex digits) -> pass directly to libretro core
        if (compact.size() == 8 && is_hex_str(compact)) {
            item.format = 1;
            out.push_back(std::move(item));
            return;
        }

        out.push_back(std::move(item));
    };

    for (const char* p = raw_code; *p; ++p) {
        char c = *p;
        if (c == '\n' || c == '\r' || c == '+' || c == ';' || c == ',') {
            flush();
        } else {
            cur.push_back(c);
        }
    }
    flush();

    return out;
}

} // namespace storm
