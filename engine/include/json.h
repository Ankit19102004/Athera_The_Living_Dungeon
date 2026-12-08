// json.h -- a minimal self-contained JSON value + parser + writer.
// (Hand-written so the engine needs nothing beyond the C++17 standard library.)
// Objects keep insertion order so the output is stable and readable.
#pragma once

#include <cmath>
#include <cstdio>
#include <stdexcept>
#include <string>
#include <vector>

namespace aethra {

// -----------------------------------------------------------------------------
// Json: one JSON value (null, bool, number, string, array or object).
//   Json::parse(text)  -> value (throws std::runtime_error on bad input)
//   value.dump()       -> compact JSON text
//   object access      -> find(key), getString/getInt/getBool with defaults
// -----------------------------------------------------------------------------
class Json {
public:
    enum class Type { Null, Bool, Number, String, Array, Object };

    Json() = default;
    static Json boolean(bool b) { Json j; j.type_ = Type::Bool; j.bool_ = b; return j; }
    static Json number(double d) { Json j; j.type_ = Type::Number; j.num_ = d; return j; }
    static Json string(std::string s) { Json j; j.type_ = Type::String; j.str_ = std::move(s); return j; }
    static Json array() { Json j; j.type_ = Type::Array; return j; }
    static Json object() { Json j; j.type_ = Type::Object; return j; }

    Type type() const { return type_; }
    bool isObject() const { return type_ == Type::Object; }
    bool isArray() const { return type_ == Type::Array; }
    bool isString() const { return type_ == Type::String; }
    bool isNumber() const { return type_ == Type::Number; }
    bool isBool() const { return type_ == Type::Bool; }

    double asNumber() const { return num_; }
    const std::string& asString() const { return str_; }
    bool asBool() const { return bool_; }
    const std::vector<Json>& items() const { return items_; }   // array elements / object values
    const std::vector<std::string>& keys() const { return keys_; }

    // ---- object helpers ----
    const Json* find(const std::string& key) const {
        for (size_t i = 0; i < keys_.size(); ++i)
            if (keys_[i] == key) return &items_[i];
        return nullptr;
    }
    bool has(const std::string& key) const { return find(key) != nullptr; }
    std::string getString(const std::string& key, const std::string& def = "") const {
        const Json* j = find(key);
        return j && j->isString() ? j->str_ : def;
    }
    long long getInt(const std::string& key, long long def = 0) const {
        const Json* j = find(key);
        return j && j->isNumber() ? static_cast<long long>(std::llround(j->num_)) : def;
    }
    bool getBool(const std::string& key, bool def = false) const {
        const Json* j = find(key);
        return j && j->isBool() ? j->bool_ : def;
    }
    Json& set(const std::string& key, Json v) {
        for (size_t i = 0; i < keys_.size(); ++i)
            if (keys_[i] == key) { items_[i] = std::move(v); return *this; }
        keys_.push_back(key);
        items_.push_back(std::move(v));
        return *this;
    }
    Json& push(Json v) { items_.push_back(std::move(v)); return *this; }

    // ---- parsing ----
    static Json parse(const std::string& text) {
        Parser p{text, 0};
        p.skipWs();
        Json v = p.value(0);
        p.skipWs();
        if (p.i != text.size()) p.fail("unexpected trailing characters");
        return v;
    }

    // ---- writing ----
    std::string dump() const {
        std::string out;
        write(out);
        return out;
    }

private:
    struct Parser {
        const std::string& s;
        size_t i;

        [[noreturn]] void fail(const std::string& msg) const {
            throw std::runtime_error("JSON parse error at offset " + std::to_string(i) + ": " + msg);
        }
        void skipWs() { while (i < s.size() && (s[i] == ' ' || s[i] == '\t' || s[i] == '\n' || s[i] == '\r')) ++i; }
        char peek() const { return i < s.size() ? s[i] : '\0'; }
        void expect(char c) { if (peek() != c) fail(std::string("expected '") + c + "'"); ++i; }
        bool lit(const char* w) {
            size_t n = std::char_traits<char>::length(w);
            if (s.compare(i, n, w) == 0) { i += n; return true; }
            return false;
        }

        Json value(int depth) {
            if (depth > 64) fail("nesting too deep");
            skipWs();
            char c = peek();
            if (c == '{') return object(depth);
            if (c == '[') return arr(depth);
            if (c == '"') return Json::string(str());
            if (c == '-' || (c >= '0' && c <= '9')) return num();
            if (lit("true")) return Json::boolean(true);
            if (lit("false")) return Json::boolean(false);
            if (lit("null")) return Json();
            fail("unexpected character");
        }
        Json object(int depth) {
            Json j = Json::object();
            expect('{'); skipWs();
            if (peek() == '}') { ++i; return j; }
            for (;;) {
                skipWs();
                std::string k = str();
                skipWs(); expect(':');
                j.set(k, value(depth + 1));
                skipWs();
                if (peek() == ',') { ++i; continue; }
                expect('}');
                return j;
            }
        }
        Json arr(int depth) {
            Json j = Json::array();
            expect('['); skipWs();
            if (peek() == ']') { ++i; return j; }
            for (;;) {
                j.push(value(depth + 1));
                skipWs();
                if (peek() == ',') { ++i; continue; }
                expect(']');
                return j;
            }
        }
        Json num() {
            size_t start = i;
            if (peek() == '-') ++i;
            while (peek() >= '0' && peek() <= '9') ++i;
            if (peek() == '.') { ++i; while (peek() >= '0' && peek() <= '9') ++i; }
            if (peek() == 'e' || peek() == 'E') {
                ++i;
                if (peek() == '+' || peek() == '-') ++i;
                while (peek() >= '0' && peek() <= '9') ++i;
            }
            try { return Json::number(std::stod(s.substr(start, i - start))); }
            catch (...) { fail("bad number"); }
        }
        static void utf8(std::string& out, unsigned cp) {
            if (cp < 0x80) out += static_cast<char>(cp);
            else if (cp < 0x800) { out += static_cast<char>(0xC0 | (cp >> 6)); out += static_cast<char>(0x80 | (cp & 0x3F)); }
            else { out += static_cast<char>(0xE0 | (cp >> 12)); out += static_cast<char>(0x80 | ((cp >> 6) & 0x3F)); out += static_cast<char>(0x80 | (cp & 0x3F)); }
        }
        std::string str() {
            std::string out;
            expect('"');
            for (;;) {
                if (i >= s.size()) fail("unterminated string");
                char c = s[i++];
                if (c == '"') return out;
                if (c != '\\') { out += c; continue; }
                if (i >= s.size()) fail("bad escape");
                char e = s[i++];
                switch (e) {
                    case '"': out += '"'; break;   case '\\': out += '\\'; break;
                    case '/': out += '/'; break;   case 'b': out += '\b'; break;
                    case 'f': out += '\f'; break;  case 'n': out += '\n'; break;
                    case 'r': out += '\r'; break;  case 't': out += '\t'; break;
                    case 'u': {
                        if (i + 4 > s.size()) fail("bad \\u escape");
                        unsigned cp = 0;
                        for (int k = 0; k < 4; ++k) {
                            char h = s[i++]; cp <<= 4;
                            if (h >= '0' && h <= '9') cp |= h - '0';
                            else if (h >= 'a' && h <= 'f') cp |= h - 'a' + 10;
                            else if (h >= 'A' && h <= 'F') cp |= h - 'A' + 10;
                            else fail("bad hex digit");
                        }
                        utf8(out, cp);   // BMP only (no surrogate pairs) is plenty here
                        break;
                    }
                    default: fail("unknown escape");
                }
            }
        }
    };

    static void writeString(std::string& out, const std::string& s) {
        out += '"';
        for (unsigned char c : s) {
            switch (c) {
                case '"': out += "\\\""; break;  case '\\': out += "\\\\"; break;
                case '\n': out += "\\n"; break;  case '\r': out += "\\r"; break;
                case '\t': out += "\\t"; break;
                default:
                    if (c < 0x20) { char buf[8]; std::snprintf(buf, sizeof buf, "\\u%04x", c); out += buf; }
                    else out += static_cast<char>(c);
            }
        }
        out += '"';
    }
    void write(std::string& out) const {
        switch (type_) {
            case Type::Null: out += "null"; break;
            case Type::Bool: out += bool_ ? "true" : "false"; break;
            case Type::Number: {
                char buf[40];
                if (num_ == std::floor(num_) && std::fabs(num_) < 1e15) std::snprintf(buf, sizeof buf, "%lld", static_cast<long long>(num_));
                else std::snprintf(buf, sizeof buf, "%.10g", num_);
                out += buf;
                break;
            }
            case Type::String: writeString(out, str_); break;
            case Type::Array:
                out += '[';
                for (size_t k = 0; k < items_.size(); ++k) { if (k) out += ','; items_[k].write(out); }
                out += ']';
                break;
            case Type::Object:
                out += '{';
                for (size_t k = 0; k < items_.size(); ++k) {
                    if (k) out += ',';
                    writeString(out, keys_[k]);
                    out += ':';
                    items_[k].write(out);
                }
                out += '}';
                break;
        }
    }

    Type type_ = Type::Null;
    bool bool_ = false;
    double num_ = 0;
    std::string str_;
    std::vector<std::string> keys_;   // object keys (parallel to items_)
    std::vector<Json> items_;         // array elements or object values
};

}  // namespace aethra
