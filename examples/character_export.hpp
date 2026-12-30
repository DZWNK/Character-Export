#pragma once
#include <vector>
#include <string>
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <limits>
#include <map>
#include <set>
#include <stdexcept>
#include <nlohmann/json.hpp>

namespace character_export {
using json = nlohmann::json;
using Count = std::uint64_t;

inline void require(bool valid)
{
    if (!valid) throw std::invalid_argument("invalid snapshot");
}

inline Count number(const json& value)
{
    require(value.is_number_unsigned());
    return value.get<Count>();
}

struct Snapshot {
    std::string captureId, capturedAt;
    std::map<Count, Count> counts;
    Count total;
};

inline std::vector<std::filesystem::path> accounts(const std::filesystem::path& root)
{
    std::vector<std::filesystem::path> found;
    for (const auto& entry : std::filesystem::directory_iterator(root))
        if (!entry.is_symlink() && entry.is_directory() && std::filesystem::is_regular_file(entry.path() / "manifest.json"))
            found.push_back(entry.path());
    return found;
}

inline Snapshot snapshot(const std::filesystem::path& folder)
{
    const auto index = json::parse(std::ifstream(folder / "manifest.json"));
    const auto data = json::parse(std::ifstream(folder / "holdings.json"));
    require(number(index.at("schema_version")) == 1 && number(data.at("schema_version")) == 1);
    require(index.at("file") == "holdings.json" && !data.contains("file"));
    for (const auto key : {"login_id", "capture_id", "captured_at", "plugin_version"})
    {
        require(!data.at(key).get<std::string>().empty() && data.at(key) == index.at(key));
    }
    std::map<Count, Count> counts;
    Count total = 0;
    for (const auto key : {"bank", "inventory", "equipment"})
    {
        const auto& section = data.at("datasets").at(key);
        require(section.at("status") == "observed" && section.at("items").is_array());
        const auto& meta = index.at("datasets").at(key);
        require(meta.at("status") == "observed" && !meta.contains("items"));
        require(section.at("last_observed") == data.at("captured_at")
            && meta.at("last_observed") == data.at("captured_at"));
        std::set<Count> slots;
        for (const auto& item : section.at("items"))
        {
            require(slots.insert(number(item.at("slot"))).second);
            const auto id = number(item.at("id"));
            const auto qty = number(item.at("quantity"));
            const auto owned = number(item.at("owned_quantity"));
            require(id && qty && owned == (item.value("placeholder", false) ? 0 : qty));
            require(owned <= std::numeric_limits<Count>::max() - total);
            total += owned;
            if (owned) counts[id] += owned;
        }
    }
    return {data.at("capture_id").get<std::string>(), data.at("captured_at").get<std::string>(), std::move(counts), total};
}

// One poll per call. The caller owns the timer and any error reporting.
class Watcher {
    std::string last;
public:
    template<class Callback> void poll(const std::filesystem::path& folder, Callback notify)
    {
        auto current = snapshot(folder);
        if (last != current.captureId) { notify(current); last = current.captureId; }
    }
};
}
