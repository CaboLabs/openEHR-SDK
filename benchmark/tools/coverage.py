#!/usr/bin/env python3
"""Type and (attribute, type) coverage of JSON fixtures against the openEHR JSON Schema.

Usage: coverage.py SCHEMA FIXTURE_DIR [--missing]
"""
import collections
import glob
import json
import sys

schema = json.load(open(sys.argv[1]))
defs = schema['definitions']


def ref(node):
    return node['$ref'].split('/')[-1]


def slot(prop):
    """(allowed types, default type when _type is absent) of an object property."""
    if prop.get('type') == 'array':
        prop = prop['items']
    if '$ref' in prop:
        return [ref(prop)], ref(prop)
    if 'allOf' in prop:
        allowed, default = [], None
        for branch in prop['allOf'][1:]:
            if 'not' in branch['if']:
                default = ref(branch['then'])
            else:
                allowed.append(ref(branch['then']))
        return allowed, default
    return None


roots = [ref(b['then']) for b in schema['allOf'][1:]]
slots = {(name, attr): slot(p)
         for name, d in defs.items()
         for attr, p in d.get('properties', {}).items() if attr != '_type' and slot(p)}

reachable, queue = set(), list(roots)
while queue:
    name = queue.pop()
    if name not in reachable:
        reachable.add(name)
        for (owner, _), (allowed, _) in slots.items():
            if owner == name:
                queue += allowed

pairs = {(o, a, t) for (o, a), (allowed, _) in slots.items() if o in reachable for t in allowed}
seen_types, seen_pairs, unknown = collections.Counter(), collections.Counter(), collections.Counter()


def walk(obj, name):
    seen_types[name] += 1
    for attr, value in obj.items():
        if attr == '_type':
            continue
        s = slots.get((name, attr))
        for item in value if isinstance(value, list) else [value]:
            if not isinstance(item, dict):
                continue
            t = item.get('_type', s[1] if s else None)
            if not s or t not in s[0]:
                unknown[(name, attr, t)] += 1
                continue
            seen_pairs[(name, attr, t)] += 1
            walk(item, t)


files = glob.glob(sys.argv[2] + '/**/*.json', recursive=True)
for f in files:
    doc = json.load(open(f))
    if doc.get('_type') in roots:
        seen_pairs[('ROOT', '', doc['_type'])] += 1
        walk(doc, doc['_type'])
    else:
        unknown[('ROOT', '', doc.get('_type'))] += 1

missing_types = sorted(reachable - set(seen_types))
missing_pairs = sorted(pairs - set(seen_pairs))
print(f'files {len(files)}')
print(f'types {len(reachable & set(seen_types))}/{len(reachable)}')
print(f'pairs {len(pairs & set(seen_pairs))}/{len(pairs)}')
if unknown:
    print('not allowed by schema:', dict(unknown.most_common(15)))
if '--missing' in sys.argv:
    print('missing types:', ' '.join(missing_types))
    grouped = collections.defaultdict(set)
    for o, a, t in missing_pairs:
        if o not in missing_types and t not in missing_types:
            grouped[(a, t)].add(o)
    print('missing pairs between covered types (attribute -> type: owners):')
    for (a, t), owners in sorted(grouped.items()):
        print(f'  {a} -> {t}: {len(owners)} ({", ".join(sorted(owners)[:4])})')
