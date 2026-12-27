#include "character_export.hpp"

int main(int argc, char** argv)
{
    try
    {
        character_export::require(argc == 2);
        const auto data = character_export::snapshot(argv[1]);
        std::cout << data.counts.size() << ' ' << data.total << '\n';
        return 0;
    }
    catch (const std::exception&)
    {
        std::cerr << "Missing, stale or invalid holdings pair\n";
        return 1;
    }
}
