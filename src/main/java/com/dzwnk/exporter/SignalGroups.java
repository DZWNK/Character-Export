package com.dzwnk.exporter;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;

/** Explicit allowlist. Keep client encodings separate from interpreted values. */
final class SignalGroups
{
    private final Set<Integer> varps = new HashSet<>();
    private final Set<Integer> ids = new HashSet<>();
    private final Map<String, Map<String, Integer>> groups = new LinkedHashMap<>();
    private Map<String, Integer> current;

    SignalGroups group(String name)
    {
        current = new LinkedHashMap<>();
        groups.put(name, current);
        return this;
    }

    SignalGroups bit(String name, int id)
    {
        ids.add(id);
        current.put(name, id);
        return this;
    }

    SignalGroups varp(String name, int id)
    {
        varps.add(id);
        // The complement of a nonnegative ID keeps the two namespaces disjoint.
        current.put(name, ~id);
        return this;
    }

    boolean changed(int bit, int varp)
    {
        return ids.contains(bit) || varps.contains(varp);
    }

    boolean contains(int bit)
    {
        return ids.contains(bit);
    }

    Map<String, Object> read(Client client)
    {
        Map<String, Object> data = new LinkedHashMap<>();
        groups.forEach((name, fields) -> {
            Map<String, Integer> values = new LinkedHashMap<>();
            fields.forEach((key, id) -> values.put(key, id < 0 ? client.getVarpValue(~id) : client.getVarbitValue(id)));
            data.put(name, values);
        });
        return data;
    }
}
