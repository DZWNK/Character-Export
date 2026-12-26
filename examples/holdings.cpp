// C++17 with nlohmann/json. Prints distinct IDs and total owned units.
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <limits>
#include <map>
#include <set>
#include <stdexcept>
#include <nlohmann/json.hpp>

using json = nlohmann::json;
using Count = std::uint64_t;

static void require(bool valid)
{
    if (!valid) throw std::invalid_argument("invalid snapshot");
}

static Count number(const json& value)
{
    require(value.is_number_unsigned());
    return value.get<Count>();
}

int main(int argc, char** argv)
{
    try
    {
        require(argc == 2);
        const std::filesystem::path folder(argv[1]);
        const auto index = json::parse(std::ifstream(folder / "manifest.json"));
        const auto data = json::parse(std::ifstream(folder / "holdings.json"));
        require(number(index.at("schema_version")) == 1 && number(data.at("schema_version")) == 1);
        for (const auto key : {"login_id", "capture_id"})
        {
            require(!data.at(key).get<std::string>().empty() && data.at(key) == index.at(key));
        }
        std::map<Count, Count> counts;
        Count total = 0;
        for (const auto key : {"bank", "inventory", "equipment"})
        {
            const auto& section = data.at("datasets").at(key);
            require(section.at("status") == "observed" && section.at("items").is_array());
            require(index.at("datasets").at(key).at("status") == "observed");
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
        std::cout << counts.size() << ' ' << total << '\n';
        return 0;
    }
    catch (const std::exception&)
    {
        std::cerr << "Missing, stale or invalid holdings pair\n";
        return 1;
    }
}
