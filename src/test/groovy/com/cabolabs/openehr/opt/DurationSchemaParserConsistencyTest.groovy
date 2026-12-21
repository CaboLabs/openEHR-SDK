package com.cabolabs.openehr.opt

import groovy.json.JsonOutput
import groovy.util.GroovyTestCase
import com.cabolabs.openehr.formats.JsonParseException
import com.cabolabs.openehr.formats.OpenEhrJsonParser
import com.cabolabs.openehr.formats.OpenEhrJsonParserQuick
import com.cabolabs.openehr.opt.instance_validation.JsonInstanceValidation
import com.cabolabs.openehr.rm_1_0_2.support.date_time.Iso8601Duration

/**
 * DV_DURATION.value is checked twice: by the JSON Schema pattern (when schemaValidate is true) and by the
 * JSON parsers (Iso8601Duration). Both follow the openEHR rules, with one known difference: the schema accepts
 * ',' as the decimal sign of the seconds, the parsers only accept '.'. These tests fix that difference, so any
 * other one, or a change of this one, shows up as a failure.
 */
class DurationSchemaParserConsistencyTest extends GroovyTestCase {

   private static String PS = System.getProperty("file.separator")

   // the schemas that constrain the format of DV_DURATION.value
   private static final List SCHEMAS = [['rm', '1.0.2'], ['rm', '1.0.3']]

   private static final List VALID = [
      'P1D', 'P2W', 'P1W2D', 'P2W14D', 'P12M51W14D', 'P1Y2W', 'P1WT1H', 'P1Y2M3DT4H5M6S', 'PT36H',
      'PT0.5S', 'PT10.123S', 'PT0S', 'P0D', 'PT1M', 'P1M', '-P1D', '-P3M', '-PT0.5S'
   ]

   private static final List INVALID = [
      'P', 'PT', '-P', '-PT', 'P1YT', 'P1DT', '1Y', 'P1.5Y2M', 'P1.5Y', 'PT1.5H', 'PT1.5M', 'P1D2W', 'PT1S1H',
      'PT.5S', 'PT1.S', '+P1D', 'p1d', 'P-1D', 'two days', ''
   ]

   // valid for the JSON Schema, invalid for the parsers
   private static final List COMMA_FRACTION = ['PT0,5S', 'PT1,25S', '-PT0,5S', 'P1DT2H3M4,5S']

   private String referralWithDuration(String duration)
   {
      String path = PS +"canonical_json"+ PS +"referral.json"
      String json = new File(getClass().getResource(path).toURI()).text
      assert json.contains('"value": "PT30M"')
      return json.replace('"value": "PT30M"', '"value": '+ JsonOutput.toJson(duration))
   }

   private boolean schemaValid(String flavor, String version, String duration)
   {
      return new JsonInstanceValidation(flavor, version).validate(referralWithDuration(duration)).isEmpty()
   }

   private List<String> causeMessages(Throwable e)
   {
      def messages = []
      for (Throwable t = e; t != null; t = t.cause) messages << t.message
      return messages
   }

   void testSchemaAndParserAgree()
   {
      SCHEMAS.each { flavor, version ->

         VALID.each { duration ->
            assert schemaValid(flavor, version, duration), "schema $flavor $version should accept '$duration'"
            assert Iso8601Duration.isValid(duration), "parser should accept '$duration'"
         }

         INVALID.each { duration ->
            assert !schemaValid(flavor, version, duration), "schema $flavor $version should reject '$duration'"
            assert !Iso8601Duration.isValid(duration), "parser should reject '$duration'"
         }
      }
   }

   void testCommaFractionOnlyValidForSchema()
   {
      SCHEMAS.each { flavor, version ->

         COMMA_FRACTION.each { duration ->
            assert schemaValid(flavor, version, duration), "schema $flavor $version should accept '$duration'"
            assert !Iso8601Duration.isValid(duration), "parser should reject '$duration'"
         }
      }
   }

   // with schemaValidate, a comma fraction passes the schema and then fails in the parser
   void testCommaFractionWithSchemaValidation()
   {
      COMMA_FRACTION.each { duration ->

         [new OpenEhrJsonParser(true), new OpenEhrJsonParserQuick(true)].each { parser ->

            parser.setSchemaFlavorRM()

            Throwable e = null
            try
            {
               parser.parseJson(referralWithDuration(duration))
            }
            catch (JsonParseException ex)
            {
               e = ex
            }

            String name = parser.getClass().simpleName
            assert e, "$name should fail for '$duration'"
            assert !parser.getJsonValidationErrors(), "$name schema should accept '$duration'"
            assert causeMessages(e).any{ it?.contains("DV_DURATION.value '${duration}' is not a valid ISO 8601 duration") }
         }
      }
   }

   // with schemaValidate, an invalid value is reported by the schema and never reaches the parser
   void testInvalidWithSchemaValidation()
   {
      ['P', 'P1YT', 'P1.5Y2M', 'P1D2W'].each { duration ->

         [new OpenEhrJsonParser(true), new OpenEhrJsonParserQuick(true)].each { parser ->

            parser.setSchemaFlavorRM()

            String name = parser.getClass().simpleName
            assert parser.parseJson(referralWithDuration(duration)) == null, "$name should not parse '$duration'"
            assert parser.getJsonValidationErrors(), "$name schema should reject '$duration'"
         }
      }
   }

   void testValidWithSchemaValidation()
   {
      ['PT30M', 'P2W3D', '-P3M', 'PT0.5S', 'P1Y2M3DT4H5M6S'].each { duration ->

         [new OpenEhrJsonParser(true), new OpenEhrJsonParserQuick(true)].each { parser ->

            parser.setSchemaFlavorRM()

            String name = parser.getClass().simpleName
            assert parser.parseJson(referralWithDuration(duration)), "$name should parse '$duration'"
            assert !parser.getJsonValidationErrors(), "$name schema should accept '$duration'"
         }
      }
   }

   // without schemaValidate, the parsers are the only check
   void testWithoutSchemaValidation()
   {
      [new OpenEhrJsonParser(), new OpenEhrJsonParserQuick()].each { parser ->

         String name = parser.getClass().simpleName

         VALID.each { duration ->
            assert parser.parseJson(referralWithDuration(duration)), "$name should parse '$duration'"
         }

         (INVALID + COMMA_FRACTION).each { duration ->
            shouldFail(JsonParseException) { parser.parseJson(referralWithDuration(duration)) }
         }
      }
   }
}
