# Date/time values in the bundled JSON schemas

`DV_DATE.value`, `DV_TIME.value` and `DV_DATE_TIME.value` are Strings in the
openEHR RM, and the RM allows more than the JSON Schema `format` keywords
`date`, `time` and `date-time` (RFC 3339). This page records what each bundled
schema accepts for these three values and why.

## What openEHR allows that RFC 3339 formats do not

| openEHR value | RFC 3339 `format` | Example |
|---|---|---|
| Partial date | rejected | `2024`, `2024-10` |
| Date-time with no time part | rejected | `2024-10-17` as a `DV_DATE_TIME` |
| Date-time with reduced time | rejected | `2024-10-17T10`, `2024-10-17T10:30` |
| Time without a zone (local time) | rejected by `time` and `date-time` | `10:30:45`, `2024-10-17T10:30:45` |
| Partial time | rejected | `10`, `10:30` |
| Basic (compact) format | rejected | `20241017T103045Z` |

The reason is that templates can constrain the precision of a value with an ADL
pattern such as `yyyy-mm-ddTHH:MM:SS` or `yyyy-mm-ddT??:??:??` (the last one
makes the whole time part optional, so `2024-10-17` is a valid DV_DATE_TIME).
Which values are valid depends on the OPT, and a schema can only enforce what is
valid for any OPT.

## Schemas

| Schema | `DV_DATE`, `DV_TIME`, `DV_DATE_TIME` `value` |
|---|---|
| `openehr_rm_1.0.2`, `openehr_rm_1.0.3`, `openehr_api_1.0.2` | Changed: RFC 3339 `format` replaced by an ISO 8601 `pattern` (see below) |
| `openehr_rm_1.0.4`, `openehr_rm_1.1.0`, `openehr_api_1.0.3` | Unchanged: plain `string` |
| `openehr_api_1.0.4`, `openehr_api_1.1.0` | Unchanged: plain `string` with `minLength: 1` |

Only the first group used `format`, so only those three files needed to change.

## What the patterns accept

- Extended and basic ISO 8601, from year precision up to seconds, with an
  optional fraction of a second written with a dot (`10:30:45.5`) and an
  optional zone (`Z`, `+02`, `+0200`, `+02:00`).
- Coarse range checks: month 01-12, day 01-31, hour 00-23, minute and second
  00-59.

What the schema does not check, because a regular expression cannot:

- Days that do not exist in a month (`2024-02-30`, `2023-02-29`). The
  validator (`Iso8601Parser`, used by `RmValidator2`) rejects these.
- The comma as a fraction separator (`10:30:45,5`). ISO 8601 allows it and the
  SDK parser and validator accept it, because the shipped canonical XML and the
  XML generators use it (`20210718T193321,704-0300`). JSON values use the dot,
  so the schemas do not accept the comma.
- Whether the value satisfies the precision constraint of the template. That is
  checked after parsing, against the OPT.

The schema is a first filter and the OPT validation is the final check. The
schema is never stricter than the parser, except for the comma, and is looser
only on calendar days.

## Not changed

- `DV_DURATION.value` still uses `format: duration` in the 1.0.2/1.0.3 schemas.
  RFC 3339 durations do not allow weeks combined with other designators, and
  the openEHR duration format does. Not reviewed yet.
- `GENERIC_CONTENT_ITEM.creation_time` and `authorisation_time` use
  `format: date-time` in all schemas. Not reviewed yet.

## Tests

- `DateTimeJsonSchemaValidationTest`: every schema against the same corpus of
  valid and invalid values, and schema/parser agreement.
- `DateTimePatternMatrixTest`: every ADL date, time and date-time pattern
  against values of every precision.
- `RmValidationDateTimeFlowTest`: JSON, then schema, then parse, then
  `RmValidator2` against an OPT with one ELEMENT per pattern.
