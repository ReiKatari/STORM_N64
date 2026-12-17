#include "storm_internal.hpp"
#include <cctype>
#include <cstdio>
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

std::vector<std::string> split_hex_tokens(const std::string& line) {
    std::vector<std::string> tokens;
    std::string tok;
    for (char c : line) {
        if (std::isxdigit(static_cast<unsigned char>(c))) {
            tok.push_back(c);
        } else if (!tok.empty()) {
            tokens.push_back(std::move(tok));
            tok.clear();
        }
    }
    if (!tok.empty()) tokens.push_back(std::move(tok));
    return tokens;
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

        // N64 GameShark format for Mupen64Plus: preserve space in "XXXXXXXX YYYY"
        std::vector<std::string> tokens = split_hex_tokens(line);
        if (tokens.size() >= 2 && (tokens.size() % 2) == 0 && tokens[0].size() == 8) {
            bool all_ok = true;
            for (size_t i = 0; i < tokens.size(); i += 2) {
                if (tokens[i].size() != 8 || tokens[i + 1].empty() || tokens[i + 1].size() > 4) {
                    all_ok = false;
                    break;
                }
            }
            if (all_ok) {
                for (size_t i = 0; i < tokens.size(); i += 2) {
                    NormalizedCheatLine item;
                    item.format = 1; // GameShark N64
                    item.addr = static_cast<uint32_t>(std::strtoul(tokens[i].c_str(), nullptr, 16));
                    item.val = static_cast<uint32_t>(std::strtoul(tokens[i + 1].c_str(), nullptr, 16));
                    char gs_buf[24];
                    std::snprintf(gs_buf, sizeof(gs_buf), "%08X %04X", item.addr, item.val & 0xFFFFu);
                    item.code = gs_buf;
                    out.push_back(std::move(item));
                }
                return;
            }
        }

        // Compact 12-hex GameShark (8033B21E00FF -> "8033B21E 00FF")
        std::string compact;
        compact.reserve(line.size());
        for (char c : line) {
            if (!std::isspace(static_cast<unsigned char>(c)) && c != '-' && c != ':' && c != '=') {
                compact.push_back(c);
            }
        }
        if (compact.size() == 12 && is_hex_str(compact)) {
            NormalizedCheatLine item;
            item.format = 1;
            std::string a = compact.substr(0, 8);
            std::string v = compact.substr(8, 4);
            item.addr = static_cast<uint32_t>(std::strtoul(a.c_str(), nullptr, 16));
            item.val = static_cast<uint32_t>(std::strtoul(v.c_str(), nullptr, 16));
            item.code = a + " " + v;
            out.push_back(std::move(item));
            return;
        }

        // Raw ADDR:VAL or ADDR?CMP:VAL
        auto qmark = line.find('?');
        auto colon = line.find(':');
        if (colon == std::string::npos) colon = line.find('=');
        if (colon != std::string::npos) {
            NormalizedCheatLine item;
            std::string a = (qmark != std::string::npos && qmark < colon)
                ? trim_upper(line.substr(0, qmark))
                : trim_upper(line.substr(0, colon));
            std::string c = (qmark != std::string::npos && qmark < colon)
                ? trim_upper(line.substr(qmark + 1, colon - qmark - 1))
                : std::string();
            std::string v = trim_upper(line.substr(colon + 1));
            if (is_hex_str(a) && is_hex_str(v) && (c.empty() || is_hex_str(c))) {
                item.format = 4;
                item.addr = static_cast<uint32_t>(std::strtoul(a.c_str(), nullptr, 16));
                item.val = static_cast<uint32_t>(std::strtoul(v.c_str(), nullptr, 16));
                if (!c.empty()) {
                    item.cmp = static_cast<uint8_t>(std::strtoul(c.c_str(), nullptr, 16));
                    item.has_cmp = true;
                }
                char gs_buf[24];
                std::snprintf(gs_buf, sizeof(gs_buf), "%08X %04X", item.addr, item.val & 0xFFFFu);
                item.code = gs_buf;
                out.push_back(std::move(item));
                return;
            }
        }

        NormalizedCheatLine fallback;
        fallback.code = line;
        out.push_back(std::move(fallback));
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
