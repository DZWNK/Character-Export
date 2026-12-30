// Node.js, no packages. Prints distinct IDs and total owned units.
'use strict';
const fs = require('node:fs');
const path = require('node:path');

function requireValid(valid) {
    if (!valid) throw new Error('Invalid snapshot');
}

function snapshot(folder) {
    const read = name => JSON.parse(fs.readFileSync(path.join(folder, name), 'utf8'));
    const index = read('manifest.json');
    const data = read('holdings.json');
    requireValid(index.schema_version === 1 && data.schema_version === 1);
    requireValid(index.file === 'holdings.json' && !('file' in data));
    for (const key of ['login_id', 'capture_id', 'captured_at', 'plugin_version']) {
        requireValid(typeof data[key] === 'string' && data[key] && data[key] === index[key]);
    }
    const counts = new Map();
    for (const key of ['bank', 'inventory', 'equipment']) {
        const section = data.datasets[key];
        requireValid(index.datasets[key].status === 'observed' && section.status === 'observed');
        requireValid(!('items' in index.datasets[key]) && section.last_observed === data.captured_at
            && index.datasets[key].last_observed === data.captured_at);
        requireValid(Array.isArray(section.items));
        const slots = new Set();
        for (const item of section.items) {
            const {slot, id, quantity, owned_quantity: owned, placeholder = false} = item;
            requireValid([slot, id, quantity, owned].every(Number.isSafeInteger));
            requireValid(slot >= 0 && !slots.has(slot) && id > 0 && quantity > 0);
            requireValid(typeof placeholder === 'boolean' && owned === (placeholder ? 0 : quantity));
            slots.add(slot);
            if (owned) counts.set(id, (counts.get(id) || 0) + owned);
        }
    }
    requireValid(Number.isSafeInteger([...counts.values()].reduce((a,b) => a+b, 0)));
    return {counts, capturedAt: data.captured_at, id: data.capture_id};
}

function totals(folder) { return snapshot(folder).counts; }

function accounts(root) {
    return fs.readdirSync(root, {withFileTypes: true}).filter(e => e.isDirectory() &&
        ['character.json','manifest.json','bank.json'].some(f => fs.existsSync(path.join(root,e.name,f))))
        .map(e => e.name).sort();
}

// Return a stop function. A partial publication is retried on the next poll.
function watch(folder, notify, unavailable, ms = 1000) {
    requireValid(Number.isFinite(ms) && ms >= 100 && typeof unavailable === 'function');
    let last;
    function poll() {
        let current;
        try { current = snapshot(folder); }
        catch (error) { if (last !== null) unavailable(error); last = null; return; }
        if (current.id !== last) { last = current.id; notify(current); }
    }
    poll();
    const timer = setInterval(poll, ms);
    return () => clearInterval(timer);
}

if (require.main === module) {
    try {
        const counts = totals(process.argv[2]);
        const total = Array.from(counts.values()).reduce((a, b) => a + b, 0);
        requireValid(Number.isSafeInteger(total));
        console.log(counts.size, total);
    } catch {
        console.error('Missing, stale or invalid holdings pair');
        process.exitCode = 1;
    }
}
module.exports = {totals, snapshot, accounts, watch};
