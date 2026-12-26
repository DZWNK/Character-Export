// Node.js, no packages. Prints distinct IDs and total owned units.
'use strict';
const fs = require('node:fs');
const path = require('node:path');

function requireValid(valid) {
    if (!valid) throw new Error('Invalid snapshot');
}

function totals(folder) {
    const read = name => JSON.parse(fs.readFileSync(path.join(folder, name), 'utf8'));
    const index = read('manifest.json');
    const data = read('holdings.json');
    requireValid(index.schema_version === 1 && data.schema_version === 1);
    for (const key of ['login_id', 'capture_id']) {
        requireValid(typeof data[key] === 'string' && data[key] && data[key] === index[key]);
    }
    const counts = new Map();
    for (const key of ['bank', 'inventory', 'equipment']) {
        const section = data.datasets[key];
        requireValid(index.datasets[key].status === 'observed' && section.status === 'observed');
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
    return counts;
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
module.exports = {totals};
