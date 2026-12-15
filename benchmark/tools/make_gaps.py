#!/usr/bin/env python3
"""Writes one minimal document for every (attribute, type) pair ingen does not produce.

Usage: make_gaps.py SCHEMA COVERED_DIR OUT_DIR

The documents are derived from the JSON Schema, so they are valid by construction
against it. They complement the ingen fixtures; they do not replace them.
"""
import collections
import glob
import json
import pathlib
import shutil
import sys

schema = json.load(open(sys.argv[1]))
defs = schema['definitions']
UUID = '8c8a1d0e-4f6b-4b52-9a57-0c1e6f3b2a11'
FORMATS = {'date-time': '2026-01-15T10:30:00Z', 'date': '2026-01-15', 'time': '10:30:00',
           'duration': 'P1D', 'uri-reference': 'ehr://example/item', 'uuid': UUID}


def ref(node):
    return node['$ref'].split('/')[-1]


def slot(prop):
    """(allowed types, default type, is array) of an object property."""
    many = prop.get('type') == 'array'
    if many:
        prop = prop['items']
    if '$ref' in prop:
        return [ref(prop)], ref(prop), many
    if 'allOf' in prop:
        allowed, default = [], None
        for branch in prop['allOf'][1:]:
            if 'not' in branch['if']:
                default = ref(branch['then'])
            else:
                allowed.append(ref(branch['then']))
        return allowed, default, many
    return None


roots = [ref(b['then']) for b in schema['allOf'][1:]]
slots = {(n, a): slot(p) for n, d in defs.items()
         for a, p in d.get('properties', {}).items() if a != '_type' and slot(p)}

# Smallest number of objects needed to build each type.
cost = {}
changed = True
while changed:
    changed = False
    for name, d in defs.items():
        total = 1
        for attr in d.get('required', []):
            s = slots.get((name, attr))
            if s:
                total += min((cost.get(t, 10**9) for t in s[0]), default=0)
        if total < cost.get(name, 10**9):
            cost[name], changed = total, True


def primitive(owner, prop):
    if 'const' in prop:
        return prop['const']
    kind = prop.get('type')
    if kind == 'string':
        if owner == 'HIER_OBJECT_ID' and 'pattern' in prop:
            return UUID
        if owner == 'OBJECT_VERSION_ID' and 'pattern' in prop:
            return UUID + '::example.system::1'
        if prop.get('contentEncoding') == 'base64':
            return 'aGVsbG8='
        return FORMATS.get(prop.get('format'), 'text')
    if kind == 'array':
        return [primitive(owner, prop['items'])]
    return {'boolean': True, 'integer': 1, 'number': 1.5, 'object': {}}[kind]


def value(owner, attr, child):
    item = build(child)
    return [item] if slots[(owner, attr)][2] else item


def build(name):
    d = defs[name]
    obj = {'_type': name}
    required = d.get('required', [])
    for attr, prop in d.get('properties', {}).items():
        if attr == '_type':
            continue
        if (name, attr) not in slots:  # every scalar attribute, so all of them get exercised
            obj[attr] = primitive(name, prop)
        elif attr in required:
            obj[attr] = value(name, attr, min(slots[(name, attr)][0], key=cost.get))
    return obj


# Shortest way from a root document to each reachable type.
route = {r: (r, []) for r in roots}
queue = collections.deque(sorted(roots, key=cost.get))
while queue:
    owner = queue.popleft()
    for (o, attr), (allowed, _, _) in slots.items():
        if o == owner:
            for t in allowed:
                if t not in route:
                    route[t] = (route[owner][0], route[owner][1] + [(owner, attr, t)])
                    queue.append(t)


def document(owner, attr, target):
    root, steps = route[owner]
    doc = node = build(root)
    for o, a, child in steps:
        v = value(o, a, child)
        node[a] = v
        node = v[0] if slots[(o, a)][2] else v
    if attr:
        node[attr] = value(owner, attr, target)
    return doc


seen = set()


def walk(obj, name):
    for attr, v in obj.items():
        s = slots.get((name, attr))
        if not s:
            continue
        for item in v if isinstance(v, list) else [v]:
            if isinstance(item, dict):
                t = item.get('_type', s[1])
                if t in s[0]:
                    seen.add((name, attr, t))
                    walk(item, t)


for f in glob.glob(sys.argv[2] + '/**/*.json', recursive=True):
    doc = json.load(open(f))
    if doc.get('_type') in roots:
        seen.add(('ROOT', '', doc['_type']))
        walk(doc, doc['_type'])

out = pathlib.Path(sys.argv[3])
shutil.rmtree(out, ignore_errors=True)
out.mkdir(parents=True)
count = 0
wanted = [('ROOT', '', r) for r in roots]
wanted += [(o, a, t) for (o, a), (allowed, _, _) in slots.items() if o in route for t in allowed]
for owner, attr, target in wanted:
    if (owner, attr, target) in seen:
        continue
    doc = build(target) if owner == 'ROOT' else document(owner, attr, target)
    walk(doc, doc['_type'])
    seen.add(('ROOT', '', doc['_type']))
    name = f'{owner}.{attr}.{target}.json' if attr else f'{target}.json'
    (out / name).write_text(json.dumps(doc, indent=2) + '\n')
    count += 1
print(count, 'gap documents')
