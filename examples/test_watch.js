'use strict';
const assert = require('node:assert/strict');
const api = require('./holdings');
const root = __dirname + '/fixtures';
assert.deepEqual(api.accounts(root), ['Juniper','Pebble']);
let timer, calls = 0;
const original = global.setInterval;
try {
    global.setInterval = fn => { timer = fn; return 0; };
    const stop = api.watch(root + '/Juniper', s => {
        assert.equal(s.counts.get(42), 7);
        calls++;
    }, assert.fail);
    timer();
    stop();
    assert.equal(calls, 1);
    api.watch(root + '/Pebble', assert.fail, () => calls++)();
    assert.equal(calls, 2);
} finally { global.setInterval = original; }

// Exercise the inline viewer with a minimal DOM and the bundled scenarios.
const vm = require('node:vm');
const html = require('node:fs').readFileSync(__dirname + '/holdings.html', 'utf8');
const script = html.split('<script>')[1].split('</script>')[0];
const controls = {};
const node = () => ({
    childNodes: [], value: '',
    append(...children) { this.childNodes.push(...children); },
    replaceChildren(...children) { this.childNodes = children; }
});
vm.runInNewContext(script, {document: {
    getElementById(id) { return controls[id] ??= node(); },
    createElement: node, createDocumentFragment: node
}});
for (const key of ['observed','cached','disabled','unknown']) {
    controls.scenario.value = key;
    controls.scenario.onchange();
    assert.equal(controls.coverage.textContent.includes('withhold'), key !== 'observed');
}
for (const key of ['Python','JavaScript','C++','Rust']) {
    controls.language.value = key;
    controls.language.onchange();
    assert(controls.snippet.textContent.includes('Juniper'));
}
