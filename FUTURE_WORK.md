# Future work

Ideas and known gaps that are not part of the current work. Project wide.

## Date/time

- **Conversion API from openEHR date/time values to Java types.** Strict
  conversions with a check method before converting (`canConvert`) and specific
  exceptions when a value can't be converted (invalid value, partial value,
  missing time zone). Built on `com.cabolabs.openehr.temporal.TemporalValue`,
  which keeps the components, the fraction digits as written, the zone and the
  format.
- **Calendar validity at conversion.** The JSON schemas check only the format
  (see `JSON_SCHEMA_DATE_TIME.md`). Days that don't exist in a month
  (`2024-02-30`) are rejected by `Iso8601Parser` during the OPT validation, and
  must also be rejected by the conversion, because the conversion can be
  called on instances that were not validated.
- **#259: `DvDateTime.toDate()` reads the fraction as milliseconds** (`.5` becomes
  5 ms). It should use the fraction digits. Natural first step of the conversion
  API.
- **Conversion gaps:** `DvDateTime.toDate()` fails on partial values and on the
  basic date format. `DvDate.toLocalDate()` fails on `2024`, `2024-10` and
  `20241017`. `DvTime.toLocalTime()` fails on `10`, `1030` and any value with a
  zone.
- **Persistence of partial values (Atomik).** Store a completed full date/time
  plus the precision, and rebuild the original openEHR value from both. Needs a
  completion policy (start or end of the period), a flag for the time zone and
  the number of fraction digits, so the stored value goes back to the same
  openEHR value.
- **`DV_DURATION`.** `format: duration` in the RM 1.0.2/1.0.3 schemas follows
  RFC 3339, which doesn't allow weeks combined with other designators, and
  openEHR does. Review the format and the duration conversion separately from
  the date/time formats.
- **`GENERIC_CONTENT_ITEM.creation_time`, `authorisation_time`** keep
  `format: date-time` in all schemas because they are system values. Review if
  they should accept the openEHR formats.
- **Instance generator ignores date/time patterns.** `RmInstanceGenerator` emits
  full date/times for patterns that forbid parts (`yyyy-mm-ddTXX:XX:XX`) and
  sometimes leaves required values null.

## XML support

- **XML support will be removed from the SDK** (`OpenEhrXmlParser`,
  `OpenEhrXmlSerializer` and the XML instance generators). No XML-versus-JSON
  differences need to be fixed in the meantime. For example, the XML parser reads a
  missing `value` as `''` and the JSON parsers read it as null.
- When it is removed, review the comma as a fraction separator. The parser and
  validator accept it only because the canonical XML fixtures and the XML
  generators use it (`20210718T193321,704-0300`). The JSON schemas already
  reject it. With no XML left, the parser can accept only the dot.

## OPT semantic validity rules

An OPT can be well formed (it parses) and still be invalid because its
constraints contradict each other. This is not about the XML format. These rules
should be recorded here and checked when the OPT is loaded, reporting each
violation to the OPT designer, instead of finding them when validating data.

| Rule | What to tell the designer |
|---|---|
| A container attribute with a lower cardinality bound above 0 (e.g. `1..*`) must have at least one child that is not an `ARCHETYPE_SLOT`. A slot is not resolved by the OPT, so an instance created from the OPT can't fill it. | Lower the cardinality or resolve some of the slots. |

The detection of this rule over a parsed OPT is in
[`OptSemanticRulesTest`](src/test/groovy/com/cabolabs/openehr/opt/OptSemanticRulesTest.groovy),
with the fixture
[`invalid_slot_only_cardinality_en_v1.opt`](src/test/resources/opts_invalid/com.cabolabs.openehr_opt.namespaces.default/invalid_slot_only_cardinality_en_v1.opt) (the container `items` with
cardinality `1..*` and one slot as the only child), which should fail the strict
validation when the check is added to the OPT load. The check must report the
path of each container.

Bundled OPTs that break the rule today (containers counted by template path):

- [amd_treatment.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/amd_treatment.opt): 1 container
- [Resumo de consulta ab_CN1_v1.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/Resumo%20de%20consulta%20ab_CN1_v1.opt): 1 container
- [GECCO_core.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/GECCO_core.opt): 1 container
- [COVID-19_Pneumonia_Diagnosis_and_Treatment__7th_edition.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/COVID-19_Pneumonia_Diagnosis_and_Treatment__7th_edition.opt): 1 container
- [Adverse reaction risk item R1.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/Adverse%20reaction%20risk%20item%20R1.opt): 1 container
- [NDS - SBAR_Care_Home.v0.0.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/NDS%20-%20SBAR_Care_Home.v0.0.opt): 1 container
- [Heart Failure Clinic First Visit Summary_invalid_annotations.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/Heart%20Failure%20Clinic%20First%20Visit%20Summary_invalid_annotations.opt): 3 containers
- [Antenatal - first visit.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/Antenatal%20-%20first%20visit.opt): 3 containers
- [NCD - first visit.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/NCD%20-%20first%20visit.opt): 3 containers
- [aboriginal_and_torres_strait_islander_health_check_master-incomplete_for_ingen.opt](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/aboriginal_and_torres_strait_islander_health_check_master-incomplete_for_ingen.opt): 6 containers

[`aboriginal_and_torres_strait_islander_health_check_master.opt`](src/main/resources/opts/com.cabolabs.openehr_opt.namespaces.default/aboriginal_and_torres_strait_islander_health_check_master.opt)
had 4 and was fixed by setting the lower bound of the cardinality to 0.

## Validation process

The data goes through: JSON schema validation, parse into an RM instance,
validation of the RM instance against the OPT, and the transformation to the
persistent model. The OPT validation must keep checking everything that the
schema checked, because RM instances can be created in memory, with no JSON.

- **Configurable validation strategies.** When the data comes from JSON that
  passed the schema validation, skip in the OPT validation the checks that the
  schema already did (like the date/time format), as an optimization. Default
  stays on full checking.
- **Performance.** Look for small time savings in the validation path, for
  example in `RmValidator2` and in the date/time parsing.

- **Validation error paths (#260).** `RmValidationReport` errors don't have a
  single shape: the two-argument `addError(path, error)` stores the key `path`,
  and the three-argument one stores `dataPath` and `optPath`. The missing value
  error also points to the data value and not to the missing attribute. The
  cause is the report, not the parsers: `RmValidator2` calculates `dataPath` on
  the RM nodes while it validates, so the error paths are the same whichever
  parser (or generator) created the instance.
  openEHR-CLI and EHRServerNG don't read `dataPath` or `path` from the errors:
  both treat each error as an opaque map. The CLI prints it, and EHRServerNG
  turns it into a string with `toString()` for the `details` of the 422
  response (`OpenEhrRestService.validate_locatable`, `ApiResponsesService`).
  So the keys can be changed freely in code, but the text of the errors that the
  API clients see changes with them.

## JSON schemas

- `JsonInstanceValidation.schema_versions` maps `rm_1.0.4` to the
  `openehr_rm_1.0.3_all.json` file. The constructor loads the right file, so
  only `getSelectedSchema()` reports the wrong name.
