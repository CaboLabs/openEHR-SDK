package com.cabolabs.openehr.opt

import com.cabolabs.openehr.formats.OpenEhrJsonSerializer
import com.cabolabs.openehr.opt.instance_generator.RmInstanceGenerator
import com.cabolabs.openehr.opt.instance_validation.JsonInstanceValidation
import com.cabolabs.openehr.opt.parser.OperationalTemplateParser
import com.cabolabs.openehr.temporal.InvalidTemporalValueException
import com.cabolabs.openehr.temporal.Iso8601Parser
import com.cabolabs.openehr.temporal.TemporalValue.Kind
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.networknt.schema.JsonSchema
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SpecVersion
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.util.GroovyTestCase

/**
 * The first step of the validation flow is the JSON schema of the RM, that doesn't know about the
 * constraints of the OPT, so any valid ISO 8601 date, time and date/time must pass it, including
 * the partial ones (2024, 2024-10, 10:30, ...) and the ones without time zone, and what is not an
 * ISO 8601 value should not pass. The constraints of the OPT are checked after the JSON is parsed
 * into the RM (see RmValidationDateTimeFlowTest).
 *
 * The schemas of RM 1.0.2 and 1.0.3 check the format of the values with a pattern. The schemas of
 * RM 1.0.4 and 1.1.0 just declare the values as strings, so everything that is a string passes.
 */
class DateTimeJsonSchemaValidationTest extends GroovyTestCase {

   static final Map TYPES = [
      DV_DATE:      [kind: Kind.DATE,      values: DateTimePatternMatrixTest.DATE_VALUES,      bad: DateTimePatternMatrixTest.BAD_DATES],
      DV_TIME:      [kind: Kind.TIME,      values: DateTimePatternMatrixTest.TIME_VALUES,      bad: DateTimePatternMatrixTest.BAD_TIMES],
      DV_DATE_TIME: [kind: Kind.DATE_TIME, values: DateTimePatternMatrixTest.DATE_TIME_VALUES, bad: DateTimePatternMatrixTest.BAD_DATE_TIMES]
   ]

   // the schema can't check the days of each month, so these are valid for the schema and checked later by the parser
   static final List CALENDAR_ERRORS = ['2024-02-30', '2023-02-29', '2024-02-30T10:00']

   private static Map instance_cache = [:]

   // a generated composition with date, time and date/time values, as a map
   private Map composition()
   {
      def xml = getClass().getResource('/opts/com.cabolabs.openehr_opt.namespaces.default/test_all_datatypes_en_v1.opt').text
      def opt = new OperationalTemplateParser().parse(xml)
      def compo = new RmInstanceGenerator().generateVersionFromOPT(opt, true).data
      return new JsonSlurper().parseText(new OpenEhrJsonSerializer().serialize(compo))
   }

   // a copy of the composition that has nodes of the type: the generated composition doesn't have all the types,
   // the first DV_DATE is changed to the type if needed (DV_TIME has the same attributes as DV_DATE)
   private Map prepare(Map compo, String type)
   {
      def copy = new JsonSlurper().parseText(JsonOutput.toJson(compo))
      if (!find(copy, type))
      {
         def date = find(copy, 'DV_DATE')
         assert date, "the composition doesn't have a DV_DATE"
         date._type = type
      }
      return copy
   }

   // the first node of the type that has a value
   private Map find(def node, String type)
   {
      if (node instanceof Map)
      {
         if (node._type == type && node.containsKey('value')) return node
         for (def child : node.values())
         {
            def found = find(child, type)
            if (found) return found
         }
      }
      else if (node instanceof List)
      {
         for (def child : node)
         {
            def found = find(child, type)
            if (found) return found
         }
      }
      return null
   }

   // sets the value of all the nodes of the type
   private void setValues(def node, String type, def value)
   {
      if (node instanceof Map)
      {
         if (node._type == type && node.containsKey('value')) node.value = value
         node.values().each { setValues(it, type, value) }
      }
      else if (node instanceof List)
      {
         node.each { setValues(it, type, value) }
      }
   }

   private static Map definition_schemas = [:]

   // The schema of a DV_ type taken from the schema file, so the corpus of values doesn't need a
   // whole composition for each value (that is slow), the whole composition is validated in testWholeComposition()
   private JsonSchema definitionSchema(String flavor, String version, String type)
   {
      String key = flavor +'_'+ version +'_'+ type
      if (!definition_schemas[key])
      {
         def mapper = new ObjectMapper()
         def file = getClass().getResourceAsStream("/json_schema/openehr_${flavor}_${version}_all.json")
         def tree = mapper.readTree(file)

         ObjectNode wrapper = mapper.createObjectNode()
         wrapper.set('definitions', tree.get('definitions'))
         wrapper.put('$ref', '#/definitions/'+ type)

         definition_schemas[key] = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V7).getSchema(wrapper)
      }
      return definition_schemas[key]
   }

   private boolean schemaAccepts(String flavor, String version, String type, def value)
   {
      def node = new ObjectMapper().valueToTree([_type: type, value: value])
      return definitionSchema(flavor, version, type).validate(node).isEmpty()
   }

   private boolean parses(Kind kind, String value)
   {
      try
      {
         Iso8601Parser.parse(value, kind)
         return true
      }
      catch (InvalidTemporalValueException e)
      {
         return false
      }
   }

   // the composition used by the tests is valid for all the schema versions
   void testBaselineIsValid()
   {
      def compo = composition()
      ['1.0.2', '1.0.3', '1.0.4', '1.1.0'].each { v ->
         def errors = new JsonInstanceValidation('rm', v).validate(JsonOutput.toJson(compo))
         assert errors.isEmpty(), "the generated composition is not valid for the RM ${v} schema: ${errors.take(3)}"
      }
   }

   // RM 1.0.2 and 1.0.3 check the format: it passes the schema if and only if it is an ISO 8601 value (except the days of the month)
   void testSchemasWithFormatChecks()
   {
      [['rm', '1.0.2'], ['rm', '1.0.3'], ['api', '1.0.2']].each { flavor, version ->
         TYPES.each { type, spec ->
            // valid, including all the partial values and the values with no time zone
            spec.values.each { components, list ->
               list.each { v ->
                  // the comma as decimal separator is valid ISO 8601 and is used in the openEHR XML, but JSON uses the dot
                  boolean expected = DateTimePatternMatrixTest.jsonValue(v)
                  assert schemaAccepts(flavor, version, type, v) == expected, "${v} should ${expected ? '' : 'not '}pass the ${flavor} ${version} schema as ${type}"
               }
            }

            // not valid
            spec.bad.each { v ->
               boolean expected = CALENDAR_ERRORS.contains(v)
               assert schemaAccepts(flavor, version, type, v) == expected, "${v} should ${expected ? '' : 'not '}pass the ${flavor} ${version} schema as ${type}"
            }
         }
      }
   }

   // the schema and the parser agree on all the values (the schema is less strict only on the days of the month)
   void testSchemaAndParserAgree()
   {
      TYPES.each { type, spec ->
         def all = spec.values.values().flatten() + spec.bad
         all.each { v ->
            boolean parser = parses(spec.kind, v)
            boolean schema = schemaAccepts('rm', '1.0.2', type, v)
            if (schema && !parser) assert CALENDAR_ERRORS.contains(v), "${v} passes the schema as ${type} but it is not parsed"
            if (parser && !schema) assert !DateTimePatternMatrixTest.jsonValue(v), "${v} is parsed as ${type} but the schema doesn't accept it"
         }
      }
   }

   // RM 1.0.4 and 1.1.0 declare the values as strings, the constraint is checked when validating against the OPT
   void testSchemasWithStringValues()
   {
      [['rm', '1.0.4'], ['rm', '1.1.0'], ['api', '1.0.4'], ['api', '1.1.0']].each { flavor, version ->
         TYPES.each { type, spec ->
            (spec.values.values().flatten() + spec.bad).each { v ->
               // the API schemas require at least 1 character
               boolean expected = !(flavor == 'api' && v == '')
               assert schemaAccepts(flavor, version, type, v) == expected, "'${v}' should ${expected ? '' : 'not '}pass the ${flavor} ${version} schema as ${type}"
            }
         }
      }
   }

   // all the schema versions need a string
   void testNonStringValues()
   {
      [['rm', '1.0.2'], ['rm', '1.0.3'], ['rm', '1.0.4'], ['rm', '1.1.0'], ['api', '1.0.2'], ['api', '1.0.3'], ['api', '1.0.4'], ['api', '1.1.0']].each { flavor, version ->
         TYPES.keySet().each { type ->
            [2024, true, 10.5, null, [], [:]].each { v ->
               assert !schemaAccepts(flavor, version, type, v), "${v} should not pass the ${flavor} ${version} schema as ${type}"
            }
         }
      }
   }

   // the real flow: a whole composition with partial values in all the date, time and date/time nodes
   void testWholeComposition()
   {
      def compo = composition()
      def partial = [DV_DATE: '2024-10', DV_TIME: '10:30', DV_DATE_TIME: '2024-10-17T10']

      ['1.0.2', '1.0.3', '1.0.4', '1.1.0'].each { version ->
         def validator = new JsonInstanceValidation('rm', version)

         partial.each { type, value ->
            def copy = prepare(compo, type)
            setValues(copy, type, value)
            def errors = validator.validate(JsonOutput.toJson(copy))
            assert errors.isEmpty(), "${value} should pass the whole composition validation of the RM ${version} schema as ${type}: ${errors.take(3)}"
         }

         // and one that is not an ISO 8601 value is rejected when the schema checks the format
         if (['1.0.2', '1.0.3'].contains(version))
         {
            def copy = prepare(compo, 'DV_DATE_TIME')
            setValues(copy, 'DV_DATE_TIME', '2024-10-17 10:30')
            assert !validator.validate(JsonOutput.toJson(copy)).isEmpty()
         }
      }
   }
}
