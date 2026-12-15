#!/usr/bin/env python3
"""Writes the coverage Operational Templates into benchmark/opts.

ingen takes only the first alternative of a single-valued attribute, so every
type gets its own node, and there is one template per ITEM_STRUCTURE subtype.
"""
import itertools
import pathlib
from xml.sax.saxutils import escape

OUT = pathlib.Path(__file__).resolve().parent.parent / 'opts'
ids = itertools.count(1)
terms = []


def interval(tag, lower, upper):
    unbounded = upper is None
    return (f'<{tag}><lower_included>true</lower_included>'
            + ('' if unbounded else '<upper_included>true</upper_included>')
            + f'<lower_unbounded>false</lower_unbounded><upper_unbounded>{str(unbounded).lower()}</upper_unbounded>'
            + f'<lower>{lower}</lower>' + ('' if unbounded else f'<upper>{upper}</upper>') + f'</{tag}>')


def term(code, text):
    return f'<term_definitions code="{code}"><items id="text">{text}</items><items id="description">{text}</items></term_definitions>'


def node(rm_type, body='', node_id='', xsi='C_COMPLEX_OBJECT'):
    return (f'<children xsi:type="{xsi}"><rm_type_name>{escape(rm_type)}</rm_type_name>'
            + interval('occurrences', 1, 1)
            + (f'<node_id>{node_id}</node_id>' if node_id else '<node_id />') + body + '</children>')


def named(rm_type, body=''):
    """A LOCATABLE node with its own at code and term."""
    code = f'at{next(ids):04d}'
    terms.append((code, f'{rm_type.title()} {code}'))
    return node(rm_type, body, code)


def single(name, child):
    return (f'<attributes xsi:type="C_SINGLE_ATTRIBUTE"><rm_attribute_name>{name}</rm_attribute_name>'
            + interval('existence', 1, 1) + child + '</attributes>')


def multiple(name, children):
    return (f'<attributes xsi:type="C_MULTIPLE_ATTRIBUTE"><rm_attribute_name>{name}</rm_attribute_name>'
            + interval('existence', 1, 1) + ''.join(children)
            + '<cardinality><is_ordered>false</is_ordered><is_unique>false</is_unique>'
            + interval('interval', 1, None) + '</cardinality></attributes>')


def code_phrase(terminology, *codes):
    return node('CODE_PHRASE', f'<terminology_id><value>{terminology}</value></terminology_id>'
                + ''.join(f'<code_list>{c}</code_list>' for c in codes), xsi='C_CODE_PHRASE')


def coded(terminology, *codes):
    return node('DV_CODED_TEXT', single('defining_code', code_phrase(terminology, *codes)))


def data_values():
    """One constraint per data value type that ingen can generate."""
    for rm_type in ('DV_TEXT', 'DV_DATE_TIME', 'DV_DATE', 'DV_TIME', 'DV_DURATION', 'DV_COUNT',
                    'DV_BOOLEAN', 'DV_PARSABLE', 'DV_IDENTIFIER', 'DV_URI', 'DV_EHR_URI', 'DV_PROPORTION'):
        yield node(rm_type)
    yield coded('local', 'at9001')
    yield node('DV_QUANTITY', '<property><terminology_id><value>openehr</value></terminology_id>'
               '<code_string>124</code_string></property><list><units>mg</units></list>', xsi='C_DV_QUANTITY')
    yield node('DV_ORDINAL', '<list><value>1</value><symbol><value /><defining_code><terminology_id>'
               '<value>local</value></terminology_id><code_string>at9001</code_string></defining_code>'
               '</symbol></list>', xsi='C_DV_ORDINAL')
    yield node('DV_MULTIMEDIA', single('media_type', code_phrase('IANA_media-types', 'image/png')))
    for inner in ('DV_COUNT', 'DV_QUANTITY', 'DV_DATE_TIME', 'DV_DATE'):
        yield node(f'DV_INTERVAL<{inner}>')


def element(value=None):
    return named('ELEMENT', single('value', value or node('DV_TEXT')))


def structure(kind, values=None):
    values = values or [node('DV_TEXT')]
    elements = [element(v) for v in values]
    if kind == 'ITEM_SINGLE':
        return named(kind, single('item', elements[0]))
    if kind == 'ITEM_TABLE':
        return named(kind, multiple('rows', [named('CLUSTER', multiple('items', elements))]))
    if kind == 'ITEM_LIST':
        return named(kind, multiple('items', elements))
    nested = named('CLUSTER', multiple('items', [named('CLUSTER', multiple('items', [element()]))]))
    return named(kind, multiple('items', elements + [nested]))


def entry(rm_type, concept, build):
    """An archetype root with its own term definitions."""
    saved = terms[:]
    terms.clear()
    body = build()
    own = [term('at0000', concept), term('at9001', 'Coded value')] + [term(c, t) for c, t in terms]
    terms[:] = saved
    archetype = f'openEHR-EHR-{rm_type}.{concept}.v1'
    return node(rm_type, body + f'<archetype_id><value>{archetype}</value></archetype_id>' + ''.join(own),
                'at0000', xsi='C_ARCHETYPE_ROOT')


def entries(kind):
    def history(*events):
        return lambda: named('HISTORY', single('period', node('DV_DURATION')) + multiple('events', events)
                             + single('summary', structure(kind)))

    def observation():
        point = named('POINT_EVENT', single('data', structure(kind, list(data_values())))
                      + single('state', structure(kind)))
        span = named('INTERVAL_EVENT', single('data', structure(kind)) + single('state', structure(kind))
                     + single('width', node('DV_DURATION'))
                     + single('math_function', coded('openehr', '146')))
        return single('data', history(point, span)()) + single('state', history(named(
            'POINT_EVENT', single('data', structure(kind))))()) + single('protocol', structure(kind))

    def action():
        transition = node('ISM_TRANSITION', single('current_state', coded('openehr', '245'))
                          + single('transition', coded('openehr', '540'))
                          + single('careflow_step', coded('local', 'at9001')))
        return (single('description', structure(kind)) + single('protocol', structure(kind))
                + multiple('ism_transition', [transition]))

    def instruction():
        activity = named('ACTIVITY', single('description', structure(kind)))
        return (single('narrative', node('DV_TEXT')) + multiple('activities', [activity])
                + single('protocol', structure(kind)))

    yield entry('OBSERVATION', 'obs', observation)
    yield entry('EVALUATION', 'eval', lambda: single('data', structure(kind)) + single('protocol', structure(kind)))
    yield entry('INSTRUCTION', 'instr', instruction)
    yield entry('ACTION', 'action', action)
    yield entry('ADMIN_ENTRY', 'admin', lambda: single('data', structure(kind)))


def template(template_id, rm_type, build):
    terms.clear()
    body = build()
    own = term('at0000', template_id) + term('at9001', 'Coded value') + ''.join(term(c, t) for c, t in terms)
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           '<template xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xmlns="http://schemas.openehr.org/v1">'
           '<language><terminology_id><value>ISO_639-1</value></terminology_id><code_string>en</code_string></language>'
           '<description><original_author id="name">Benchmark</original_author><lifecycle_state>Draft</lifecycle_state>'
           '<details><language><terminology_id><value>ISO_639-1</value></terminology_id><code_string>en</code_string></language>'
           '<purpose>Schema coverage</purpose></details></description>'
           f'<template_id><value>{template_id}</value></template_id><concept>{template_id}</concept>'
           f'<definition><rm_type_name>{rm_type}</rm_type_name>' + interval('occurrences', 1, 1)
           + '<node_id>at0000</node_id>' + body
           + f'<archetype_id><value>openEHR-{"DEMOGRAPHIC" if rm_type in PARTIES else "EHR"}-{rm_type}.{template_id}.v1</value></archetype_id>'
           + f'<template_id><value>{template_id}</value></template_id>' + own + '</definition></template>\n')
    (OUT / f'{template_id}.opt').write_text(xml)


PARTIES = ('PERSON', 'ORGANISATION', 'GROUP', 'AGENT', 'ROLE', 'PARTY_RELATIONSHIP')
STRUCTURES = ('ITEM_TREE', 'ITEM_LIST', 'ITEM_SINGLE', 'ITEM_TABLE')


def composition(kind, category):
    body = single('category', coded('openehr', category))
    if category == '433':
        body += single('context', node('EVENT_CONTEXT', single('other_context', structure(kind))))
    nested = named('SECTION', multiple('items', list(entries(kind))))
    return body + multiple('content', list(entries(kind)) + [named('SECTION', multiple('items', [nested]))])


def party(kind, rm_type):
    def build():
        identity = named('PARTY_IDENTITY', single('details', structure(kind)))
        address = named('ADDRESS', single('details', structure(kind)))
        contact = named('CONTACT', multiple('addresses', [address]))
        body = (single('details', structure(kind, list(data_values())))
                + multiple('identities', [identity]) + multiple('contacts', [contact]))
        if rm_type == 'ROLE':
            body += multiple('capabilities', [named('CAPABILITY', single('credentials', structure(kind)))])
        return body
    return build


OUT.mkdir(parents=True, exist_ok=True)
for kind in STRUCTURES:
    suffix = kind.lower()
    template(f'compo_{suffix}', 'COMPOSITION', lambda: composition(kind, '433'))
    template(f'ehr_status_{suffix}', 'EHR_STATUS', lambda: single('other_details', structure(kind)))
    for rm_type in PARTIES[:-1]:
        template(f'{rm_type.lower()}_{suffix}', rm_type, party(kind, rm_type))
    template(f'relationship_{suffix}', 'PARTY_RELATIONSHIP', lambda: single('details', structure(kind)))
template('compo_persistent', 'COMPOSITION', lambda: composition('ITEM_TREE', '431'))
# No subfolders: generate_FOLDER in the SDK recurses forever on them
template('folder', 'FOLDER', lambda: '')
print(len(list(OUT.glob('*.opt'))), 'templates')
