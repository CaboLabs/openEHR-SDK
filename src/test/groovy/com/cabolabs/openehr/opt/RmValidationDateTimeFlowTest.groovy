package com.cabolabs.openehr.opt

import com.cabolabs.openehr.formats.OpenEhrJsonParser
import com.cabolabs.openehr.formats.OpenEhrJsonSerializer
import com.cabolabs.openehr.opt.instance_generator.RmInstanceGenerator
import com.cabolabs.openehr.opt.manager.*
import com.cabolabs.openehr.rm_1_0_2.composition.Composition
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time.*
import com.cabolabs.openehr.temporal.TemporalValue.Kind
import com.cabolabs.openehr.validation.*
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.util.GroovyTestCase

/**
 * The validation flow for date, time and date/time values constrained by the OPT:
 *
 *   JSON > JSON schema of the RM > parsed into the RM (the values are Strings) > validated against the OPT
 *
 * The template date_time_constraints.en.v1 has an ELEMENT for each ADL date, time and date/time
 * pattern, and one with no pattern for each type. Each value of DateTimePatternMatrixTest (every
 * precision, with and without time zone, extended and basic formats, and the values that are not
 * ISO 8601) is checked against each pattern, as a RM instance and through the whole flow.
 */
class RmValidationDateTimeFlowTest extends GroovyTestCase {

   static final String TEMPLATE_ID = 'date_time_constraints.en.v1'

   private static final Map CORPUS = [
      (Kind.DATE):      [values: DateTimePatternMatrixTest.DATE_VALUES,      bad: DateTimePatternMatrixTest.BAD_DATES,      dv: DvDate,     components: 3],
      (Kind.TIME):      [values: DateTimePatternMatrixTest.TIME_VALUES,      bad: DateTimePatternMatrixTest.BAD_TIMES,      dv: DvTime,     components: 3],
      (Kind.DATE_TIME): [values: DateTimePatternMatrixTest.DATE_TIME_VALUES, bad: DateTimePatternMatrixTest.BAD_DATE_TIMES, dv: DvDateTime, components: 6]
   ]

   // the ELEMENT names in the template are '<kind> <pattern>' or '<kind> no pattern'
   private static final Map KINDS = [date: Kind.DATE, time: Kind.TIME, date_time: Kind.DATE_TIME]

   private OptManager manager

   protected void setUp()
   {
      manager = OptManager.getInstance()
      manager.init(new OptRepositoryFSImpl(getClass().getResource('/opts_date_time').toURI()))
   }

   // ---- helpers ----

   // the composition with an ELEMENT for each pattern, the values are set by each test
   private Composition composition()
   {
      def opt = manager.getOpt(TEMPLATE_ID)
      def compo = new RmInstanceGenerator().generateVersionFromOPT(opt, true).data
      itemsOf(compo).each { e ->
         e.value = describe(e).corpus.dv.newInstance()
         e.value.value = null
      }
      return compo
   }

   private List itemsOf(Composition compo)
   {
      compo.content[0].data.items
   }

   // [kind, pattern, corpus] of an ELEMENT
   private Map describe(def element)
   {
      def name = element.name.value
      def kind_name = KINDS.keySet().find { name.startsWith(it +' ') }
      def pattern = name.substring(kind_name.size() + 1)
      def kind = KINDS[kind_name]
      return [kind: kind, pattern: (pattern == 'no pattern' ? null : pattern), corpus: CORPUS[kind]]
   }

   // [min, max] number of components allowed by the pattern, null if there is no pattern
   private List allowed(String pattern)
   {
      if (!pattern) return null

      // the components of the pattern without the separators, 'yyyy-mm-ddThh:mm:ss' => [yyyy, mm, dd, hh, mm, ss]
      // (the year is a required component for dates and date/times)
      def comps = pattern.split(/[-T:]/) as List
      def range = DateTimePatternMatrixTest.ranges(comps)
      return [range[0], range[0] + range[1]]
   }

   // [[value, components], ...] where components is null for the values that are not ISO 8601,
   // json: only the values that can be in JSON (with a dot as the decimal separator)
   private List entries(Map corpus, boolean json = false)
   {
      List out = []
      corpus.values.each { components, list -> list.each { out << [it, components] } }
      corpus.bad.each { out << [it, null] }
      return json ? out.findAll { DateTimePatternMatrixTest.jsonValue(it[0]) } : out
   }

   // valid values for the pattern, the ones that can be in JSON
   private List validValues(Map description)
   {
      def range = allowed(description.pattern)
      return entries(description.corpus, true).findAll { value, components ->
         components != null && (range == null || (components >= range[0] && components <= range[1]))
      }.collect { it[0] }
   }

   // the expected error for the value in the element, null if it is valid
   private String expectedError(Map description, String value, Integer components)
   {
      if (components == null) return 'is not a valid ISO 8601'

      def range = allowed(description.pattern)
      if (range == null) return null
      if (components < range[0]) return 'missing components required by'
      if (components > range[1]) return 'has components not allowed by'
      return null
   }

   private RmValidationReport validate(Composition compo)
   {
      new RmValidator2(manager).dovalidate(compo, OptManager.DEFAULT_NAMESPACE)
   }

   // the errors by the index of the ELEMENT in the data of the evaluation
   private Map errorsByItem(RmValidationReport report)
   {
      Map out = [:].withDefault { [] }
      report.errors.each { error ->
         def m = (error.dataPath =~ /items\((\d+)\)/)
         assert m.find(), "error outside of the items: ${error.dataPath} ${error.error}"
         out[Integer.parseInt(m.group(1))] << error
      }
      return out
   }

   // JSON > schema validation > RM, null if the schema validation fails
   private Composition parseJson(Composition compo, String rm_version, OpenEhrJsonParser parser)
   {
      def map = new JsonSlurper().parseText(new OpenEhrJsonSerializer().serialize(compo))
      map.archetype_details.rm_version = rm_version
      return parser.parseJson(JsonOutput.toJson(map))
   }

   // ---- the template ----

   void testTemplate()
   {
      def compo = composition()
      def descriptions = itemsOf(compo).collect { describe(it) }

      assert descriptions.size() == 40

      // every ADL pattern is there: R*O*F* of the components that follow the year
      assert descriptions.findAll { it.kind == Kind.DATE }.size() == 7           // 6 patterns + no pattern
      assert descriptions.findAll { it.kind == Kind.TIME }.size() == 10          // 9 patterns (not all the components forbidden) + no pattern
      assert descriptions.findAll { it.kind == Kind.DATE_TIME }.size() == 23     // 21 patterns + upper case + no pattern
      assert descriptions.collect { it.pattern }.findAll().toSet().size() == 37

      // the patterns come from the OPT
      def opt = manager.getOpt(TEMPLATE_ID)
      def patterns = opt.nodes.values().flatten().findAll {
         it.type == 'C_PRIMITIVE_OBJECT' && it.item?.hasProperty('pattern') && it.item.pattern
      }
      assert patterns.size() == 37
   }

   // ---- RM instances: all the values against all the patterns ----

   void testAllValuesAgainstAllPatterns()
   {
      def compo = composition()
      def items = itemsOf(compo)
      def descriptions = items.collect { describe(it) }

      int slots = CORPUS.values().collect { entries(it).size() }.max()
      int checked = 0

      for (int slot = 0; slot < slots; slot++)
      {
         // the same slot of the corpus of the type is set on all the ELEMENTs of the type
         def current = [:]
         CORPUS.each { kind, corpus ->
            def list = entries(corpus)
            current[kind] = list[slot % list.size()]
         }

         items.eachWithIndex { e, i -> e.value.value = current[descriptions[i].kind][0] }

         def errors = errorsByItem(validate(compo))

         items.eachWithIndex { e, i ->
            def (value, components) = current[descriptions[i].kind]
            def expected = expectedError(descriptions[i], value, components)
            def label = "'${value}' (${components} components) in the ELEMENT '${e.name.value}'"

            if (expected)
            {
               assert errors[i].size() == 1, "${label} should have an error: ${errors[i]*.error}"
               assert errors[i][0].error.contains(expected), "${label}: ${errors[i][0].error}"
            }
            else
            {
               assert !errors[i], "${label} should be valid: ${errors[i]*.error}"
            }
            checked++
         }
      }

      // all the values of each type were checked on all the ELEMENTs of the type
      assert checked >= 40 * 28
   }

   // ---- JSON flow ----

   // valid values for each pattern, all the valid precisions, formats and time zones, go through the schema, the parser and the validator
   void testValidValuesThroughTheFlow()
   {
      def compo = composition()
      def items = itemsOf(compo)
      def descriptions = items.collect { describe(it) }
      def valid = descriptions.collect { validValues(it) }

      int runs = valid*.size().max()

      ['1.0.2', '1.0.3', '1.0.4', '1.1.0'].each { rm_version ->
         def parser = new OpenEhrJsonParser(true)

         for (int run = 0; run < runs; run++)
         {
            def values = []
            items.eachWithIndex { e, i ->
               values[i] = valid[i][run % valid[i].size()]
               e.value.value = values[i]
            }

            def parsed = parseJson(compo, rm_version, parser)
            assert parsed, "the values of the run ${run} didn't pass the RM ${rm_version} schema: ${parser.jsonValidationErrors?.take(3)}"

            // the values are Strings, they are not changed by the parser
            assert itemsOf(parsed)*.value*.value == values

            def report = validate(parsed)
            assert !report.hasErrors(), "run ${run}, RM ${rm_version}: " + report.errors.collect { it.dataPath +' '+ it.error }.take(5)
         }
      }
   }

   // a value that doesn't comply with the pattern passes the schema (it doesn't know about the OPT) and is rejected by the validation against the OPT
   void testPatternViolationsThroughTheFlow()
   {
      def compo = composition()
      def items = itemsOf(compo)
      def descriptions = items.collect { describe(it) }

      int violations = 0

      ['1.0.2', '1.1.0'].each { rm_version ->
         def parser = new OpenEhrJsonParser(true)

         items.eachWithIndex { target, t ->
            // a value of the ELEMENT that is ISO 8601 but not allowed by its pattern
            def candidates = entries(descriptions[t].corpus, true).findAll { value, components ->
               components != null && expectedError(descriptions[t], value, components)
            }
            if (!candidates) return // all the precisions are allowed by this pattern

            candidates.each { value, components ->
               items.eachWithIndex { e, i -> e.value.value = validValues(descriptions[i])[0] }
               target.value.value = value

               def parsed = parseJson(compo, rm_version, parser)
               assert parsed, "'${value}' should pass the RM ${rm_version} schema: ${parser.jsonValidationErrors?.take(3)}"
               assert itemsOf(parsed)[t].value.value == value

               def errors = errorsByItem(validate(parsed))
               assert errors.keySet() == [t].toSet(), "'${value}' in '${target.name.value}': ${errors}"
               assert errors[t].size() == 1
               assert errors[t][0].error.contains(expectedError(descriptions[t], value, components))
               assert errors[t][0].error.contains("pattern '${descriptions[t].pattern}'")
               violations++
            }
         }
      }

      assert violations > 100
   }

   // a value that is not ISO 8601 is rejected by the schemas of all the RM versions, and by the validation against the OPT if the schema validation is skipped
   void testNotIso8601ThroughTheFlow()
   {
      def bad = [(Kind.DATE): '2024-1', (Kind.TIME): '10:3', (Kind.DATE_TIME): '2024-10-17 10:30']

      def compo = composition()
      def items = itemsOf(compo)
      def descriptions = items.collect { describe(it) }

      items.eachWithIndex { e, i -> e.value.value = validValues(descriptions[i])[0] }
      int first_date = descriptions.findIndexOf { it.kind == Kind.DATE }
      int first_time = descriptions.findIndexOf { it.kind == Kind.TIME }
      int first_date_time = descriptions.findIndexOf { it.kind == Kind.DATE_TIME }

      [first_date, first_time, first_date_time].each { t ->
         def kind = descriptions[t].kind
         def original = items[t].value.value
         items[t].value.value = bad[kind]

         ['1.0.2', '1.0.3', '1.0.4', '1.1.0'].each { rm_version ->
            def parser = new OpenEhrJsonParser(true)
            assert parseJson(compo, rm_version, parser) == null, "'${bad[kind]}' should not pass the RM ${rm_version} schema"
            assert parser.jsonValidationErrors
            assert parser.jsonValidationErrors.any { it.message.contains(bad[kind]) || it.message.contains('pattern') }
         }

         def parser = new OpenEhrJsonParser(false) // no schema validation
         def parsed = parseJson(compo, '1.1.0', parser)
         assert parsed, "'${bad[kind]}' should be parsed when the schema validation is skipped"

         def errors = errorsByItem(validate(parsed))
         assert errors.keySet() == [t].toSet()
         assert errors[t][0].error.contains('is not a valid ISO 8601')

         items[t].value.value = original
      }
   }

   // RM instances created in memory (no JSON, no schema validation) are fully checked by the OPT validation:
   // a missing value (null) is reported for each ELEMENT
   void testMissingValuesInMemory()
   {
      def compo = composition() // all the values are null
      def report = validate(compo)
      def missing = report.errors.findAll { it.error.contains('is required by existence') }
      assert missing.size() == itemsOf(compo).size(), "${missing.size()} errors for ${itemsOf(compo).size()} ELEMENTs: ${report.errors*.error.take(3)}"
   }

   // the days of the month are not checked by the schemas, only by the validation
   void testCalendarErrorsThroughTheFlow()
   {
      def compo = composition()
      def items = itemsOf(compo)
      def descriptions = items.collect { describe(it) }
      items.eachWithIndex { e, i -> e.value.value = validValues(descriptions[i])[0] }

      def t = descriptions.findIndexOf { it.kind == Kind.DATE && it.pattern == null }
      def u = descriptions.findIndexOf { it.kind == Kind.DATE_TIME && it.pattern == null }
      items[t].value.value = '2024-02-30'
      items[u].value.value = '2023-02-29T10:00'

      ['1.0.2', '1.0.3', '1.0.4', '1.1.0'].each { rm_version ->
         def parser = new OpenEhrJsonParser(true)
         def parsed = parseJson(compo, rm_version, parser)
         assert parsed, "the RM ${rm_version} schema should accept the day of the month: ${parser.jsonValidationErrors?.take(3)}"

         def errors = errorsByItem(validate(parsed))
         assert errors.keySet() == [t, u].toSet()
         assert errors[t][0].error.contains('is not a valid ISO 8601 date')
         assert errors[u][0].error.contains('is not a valid ISO 8601 datetime')
      }
   }
}
