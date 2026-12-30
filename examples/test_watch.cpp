#include "character_export.hpp"
#include <cassert>

int main()
{
    using namespace character_export;
    assert(accounts("examples/fixtures").size() == 2);
    Watcher watcher;
    int calls = 0;
    auto changed = [&](const Snapshot& capture) {
        assert(capture.counts.at(42) == 7);
        ++calls;
    };
    watcher.poll("examples/fixtures/Juniper", changed);
    watcher.poll("examples/fixtures/Juniper", changed);
    assert(calls == 1);
}
