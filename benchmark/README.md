# JSON validation benchmark: JSON Schema vs OOJS

Schema under test: `openehr_rm_1.0.2_all.json`.

## Fixtures

Not committed: regenerate them with the commands below (`ingen` output is random).

```
python3 tools/make_opts.py          # opts/*.opt, one set per ITEM_STRUCTURE subtype
tools/ingen.sh 5                    # fixtures/ingen (needs the openEHR CLI: ./gradlew installDist)
python3 tools/make_gaps.py ../src/main/resources/json_schema/openehr_rm_1.0.2_all.json fixtures/ingen fixtures/gaps
python3 tools/coverage.py ../src/main/resources/json_schema/openehr_rm_1.0.2_all.json fixtures --missing
```

- `fixtures/ingen`: random instances produced by `ingen`. Used as realistic payloads.
- `fixtures/gaps`: minimal documents derived from the JSON Schema for every (attribute, type)
  pair `ingen` does not produce. Valid by construction against that schema.

Only the types reachable from the JSON Schema root are covered; the rest cannot be validated by it.

## Known issues in `ingen` output

- Demographic parties (PERSON, ORGANISATION, GROUP, AGENT, ROLE) have no `uid`, which the `rm` JSON Schema requires.
- A FOLDER template that constrains subfolders overflows the stack.
