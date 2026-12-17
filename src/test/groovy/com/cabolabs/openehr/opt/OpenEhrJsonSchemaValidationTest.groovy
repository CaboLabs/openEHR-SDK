package com.cabolabs.openehr.opt

import groovy.json.JsonSlurper
import com.cabolabs.openehr.opt.instance_validation.JsonInstanceValidation
import com.networknt.schema.*

class OpenEhrJsonSchemaValidationTest extends GroovyTestCase {

   private static String PS = System.getProperty("file.separator")

   void testValidation102AllValid()
   {
      //def uri = 'https://gist.githubusercontent.com/pieterbos/81651d2d7a5041a130ecb21b0a852e39/raw/2f31b9c7067bccf192256358da868ee8fbc7239a/OpenEHR%2520RM%2520json%2520schema,%2520with%2520default%2520instances%2520of%2520objects%2520addedcorrectly.json'
      //def jsonValidator = new JsonInstanceValidation(uri)
      def jsonValidator = new JsonInstanceValidation('rm', '1.0.2') // TODO: obtain from file?

      // these files are loaded from the resources included from the JAR in the classpath
      def files = [
         'canonical_json/admin.json',
         'canonical_json/amd_assessment.en.v1.json',
         'canonical_json/diagnose.de.v1.json',
         'canonical_json/experimental_respiratory_parameters_document.json',
         'canonical_json/intensivmedizinisches_monitoring_korpertemperatur.json',
         'canonical_json/lab_order.json',
         'canonical_json/lab_results.json',
         'canonical_json/minimal_action_2.en.v1_instance_6866896.json',
         'canonical_json/minimal_action.json',
         'canonical_json/minimal_evaluation.json',
         'canonical_json/minimal_observation.en.v1_instance_7696347.json',
         'canonical_json/nested.json',
         'canonical_json/opt_tester.en.v1_instance_1482167.json',
         'canonical_json/oximetria_obs.json',
         'canonical_json/physical_activity.json',
         'canonical_json/prozedur.json',
         'canonical_json/referral.json',
         'canonical_json/test_all_datatypes_en.json',
         'canonical_json/vital_signs_pathfinder_demo.en.v1_instance_3602591.json',
         'canonical_json/ehr_status.json',
         'canonical_json/subfolders_in_directory_with_details_items.json'
      ]

      InputStream ins
      List<com.networknt.schema.Error> errors

      def slurper = new JsonSlurper()
      def map

      // https://github.com/networknt/json-schema-validator/blob/master/src/test/java/com/networknt/schema/V7JsonSchemaTest.java
      files.each { testCaseFile ->

         println testCaseFile

         //final URI testCaseFileUri = URI.create("classpath:" + testCaseFile)
         ins = Thread.currentThread().getContextClassLoader().getResourceAsStream(testCaseFile)

         if (!ins) throw new Exception("Test file $testCaseFile not found")


         map = slurper.parseText(ins.text) // json string > map

         switch (map._type)
         {
            case ["ORIGINAL_VERSION", "IMPORTED_VERSION"]:
               println map.data.archetype_details.rm_version
            break
            default: // NOTE: archetype_details should be mandatory in root types: COMPOSITION, EHR_STATUS, FOLDER, PARTY subtypes.
               println map.archetype_details.rm_version
         }


         // https://fasterxml.github.io/jackson-databind/javadoc/2.7/com/fasterxml/jackson/databind/ObjectMapper.html#readTree(java.io.InputStream)
         //json = mapper.readTree(ins)
         errors = jsonValidator.validate(map) // transforms map to json node then validates

         assert !errors

         // TODO: asserts on introduced errors (another test)
         // def out = JsonOutput.toJson(errors)
         // out = JsonOutput.prettyPrint(out)
         // println testCaseFile
         // println out
      }
   }

   // DV_DATE, DV_TIME and DV_DATE_TIME inherit accuracy from DV_ABSOLUTE_QUANTITY as DV_AMOUNT.
   // RM 1.0.3 redefines it as DV_DURATION in DV_TEMPORAL.
   private static final Map TEMPORAL_VALUES = [
      DV_DATE:      '2020-01-15',
      DV_TIME:      '10:30:00',
      DV_DATE_TIME: '2020-01-15T10:30:00Z'
   ]

   private static final List AMOUNTS = [
      [_type: 'DV_QUANTITY', magnitude: 2.0, units: 'd'],
      [_type: 'DV_COUNT', magnitude: 2],
      [_type: 'DV_PROPORTION', numerator: 1.0, denominator: 2.0, type: 0],
      [_type: 'DV_DURATION', value: 'P2D']
   ]

   private List<com.networknt.schema.Error> validateAccuracy(String flavor, String version, String type, Map accuracy)
   {
      def element = [
         _type: 'ELEMENT',
         name: [_type: 'DV_TEXT', value: 'element'],
         archetype_node_id: 'at0001',
         value: [_type: type, value: TEMPORAL_VALUES[type], accuracy: accuracy]
      ]
      def status = [
         _type: 'EHR_STATUS',
         uid: [_type: 'HIER_OBJECT_ID', value: '8c8a1d0e-4f6b-4b52-9a57-0c1e6f3b2a11'],
         name: [_type: 'DV_TEXT', value: 'status'],
         archetype_node_id: 'openEHR-EHR-EHR_STATUS.test.v1',
         archetype_details: [
            archetype_id: [value: 'openEHR-EHR-EHR_STATUS.test.v1'],
            rm_version: version
         ],
         subject: [_type: 'PARTY_SELF'],
         is_queryable: true,
         is_modifiable: true,
         other_details: [
            _type: 'ITEM_TREE',
            name: [_type: 'DV_TEXT', value: 'tree'],
            archetype_node_id: 'at0002',
            items: [element]
         ]
      ]
      return new JsonInstanceValidation(flavor, version).validate(status)
   }

   void testTemporalAccuracyIsDvAmountIn102()
   {
      ['rm', 'api'].each { flavor ->
         TEMPORAL_VALUES.keySet().each { type ->
            AMOUNTS.each { accuracy ->
               def errors = validateAccuracy(flavor, '1.0.2', type, accuracy)
               assert !errors, "$flavor 1.0.2 $type with accuracy ${accuracy._type}: $errors"
            }
         }
      }
   }

   void testTemporalAccuracyRejectsNonDvAmountIn102()
   {
      ['rm', 'api'].each { flavor ->
         TEMPORAL_VALUES.keySet().each { type ->
            assert validateAccuracy(flavor, '1.0.2', type, [_type: 'DV_TEXT', value: 'two days'])
            assert validateAccuracy(flavor, '1.0.2', type, [_type: 'FOO', value: 'P2D'])
            assert validateAccuracy(flavor, '1.0.2', type, [value: 'P2D'])
         }
      }
   }

   void testTemporalAccuracyIsDvDurationSince103()
   {
      ['rm', 'api'].each { flavor ->
         ['1.0.3', '1.0.4', '1.1.0'].each { version ->
            TEMPORAL_VALUES.keySet().each { type ->
               def errors = validateAccuracy(flavor, version, type, AMOUNTS[3])
               assert !errors, "$flavor $version $type with accuracy DV_DURATION: $errors"
               assert validateAccuracy(flavor, version, type, AMOUNTS[0]), "$flavor $version $type accepted DV_QUANTITY"
            }
         }
      }
   }

   // When a required _type is missing, that is the only error: the object must not be
   // validated against every type it could have been.
   void testMissingRequiredTypeReportsOnlyTheMissingType()
   {
      ['rm', 'api'].each { flavor ->
         ['1.0.2', '1.0.3', '1.0.4', '1.1.0'].each { version ->
            def status = [
               _type: 'EHR_STATUS',
               uid: [value: 'zz'],
               name: [_type: 'DV_TEXT', value: 'status'],
               archetype_node_id: 'openEHR-EHR-EHR_STATUS.test.v1',
               archetype_details: [
                  archetype_id: [value: 'openEHR-EHR-EHR_STATUS.test.v1'],
                  rm_version: version
               ],
               subject: [_type: 'PARTY_SELF'],
               is_queryable: true,
               is_modifiable: true
            ]

            def errors = new JsonInstanceValidation(flavor, version).validate(status)
            assert errors.size() == 1 && errors[0].keyword == 'required' && errors[0].arguments == ['_type'] && errors[0].instanceLocation.toString() == '/uid', "$flavor $version: $errors"
         }
      }
   }

   /**
    * The time to validate a valid document must not depend on how deeply it is nested.
    * With json-schema-validator up to 1.0.79 the time doubled with each level of nesting of
    * the polymorphic attributes (CLUSTER in CLUSTER): a document of 2 KB with 20 levels took
    * several seconds to minutes with the rm schemas. With the version used now it takes a few
    * milliseconds, so the limit is generous.
    */
   void testValidationTimeDoesNotGrowWithNestingDepth()
   {
      def name = [_type: 'DV_TEXT', value: 'text']
      def depth = 20
      def inner = [_type: 'ELEMENT', archetype_node_id: 'at0001', name: name]
      depth.times {
         inner = [_type: 'CLUSTER', archetype_node_id: 'at0001', name: name, items: [inner]]
      }
      def tree = [_type: 'ITEM_TREE', archetype_node_id: 'at0001', name: name, items: [inner]]

      ['rm', 'api'].each { flavor ->
         ['1.0.2', '1.0.3', '1.0.4', '1.1.0'].each { version ->
            def validator = new JsonInstanceValidation(flavor, version)
            def start = System.nanoTime()
            def errors = validator.validate(tree)
            def millis = (System.nanoTime() - start) / 1_000_000

            assert errors.size() == 0, "$flavor $version: $errors"
            assert millis < 5000, "$flavor $version: validating $depth nested levels took $millis ms"
         }
      }
   }

   void testMissingTypeAtTheRootReportsOnlyTheMissingType()
   {
      ['rm', 'api'].each { flavor ->
         ['1.0.2', '1.0.3', '1.0.4', '1.1.0'].each { version ->
            def errors = new JsonInstanceValidation(flavor, version).validate([foo: 'bar'])
            assert errors.size() == 1 && errors[0].keyword == 'required' && errors[0].arguments == ['_type'] && errors[0].instanceLocation.toString() == '', "$flavor $version: $errors"
         }
      }
   }

   private static final List FLAVORS = ['rm', 'api']
   private static final List VERSIONS = ['1.0.2', '1.0.3', '1.0.4', '1.1.0']

   private Map ehrStatusWith(String version, Map otherDetails)
   {
      [
         _type: 'EHR_STATUS',
         uid: [_type: 'HIER_OBJECT_ID', value: '8c8a1d0e-4f6b-4b52-9a57-0c1e6f3b2a11'],
         name: [_type: 'DV_TEXT', value: 'status'],
         archetype_node_id: 'openEHR-EHR-EHR_STATUS.test.v1',
         archetype_details: [
            archetype_id: [value: 'openEHR-EHR-EHR_STATUS.test.v1'],
            rm_version: version
         ],
         subject: [_type: 'PARTY_SELF'],
         is_queryable: true,
         is_modifiable: true,
         other_details: otherDetails
      ]
   }

   void testUnknownTypeAtTheRootIsRejected()
   {
      FLAVORS.each { flavor ->
         VERSIONS.each { version ->
            def errors = new JsonInstanceValidation(flavor, version).validate([_type: 'WHATEVER', q: 1])
            assert errors.size() == 1 && errors.first().instanceLocation.toString() == '/_type', "$flavor $version: $errors"
         }
      }
   }

   void testUnknownTypeInElementValueIsRejected()
   {
      FLAVORS.each { flavor ->
         VERSIONS.each { version ->
            def status = ehrStatusWith(version, [
               _type: 'ITEM_TREE',
               name: [_type: 'DV_TEXT', value: 'tree'],
               archetype_node_id: 'at0002',
               items: [[
                  _type: 'ELEMENT',
                  name: [_type: 'DV_TEXT', value: 'element'],
                  archetype_node_id: 'at0001',
                  value: [_type: 'FOO', x: 1]
               ]]
            ])
            def errors = new JsonInstanceValidation(flavor, version).validate(status)
            assert errors.any { it.instanceLocation.toString() == '/other_details/items/0/value/_type' }, "$flavor $version: $errors"
         }
      }
   }

   void testUnknownTypeInHistoryEventsIsRejected()
   {
      FLAVORS.each { flavor ->
         VERSIONS.each { version ->
            def history = [
               _type: 'HISTORY',
               name: [_type: 'DV_TEXT', value: 'history'],
               archetype_node_id: 'at0001',
               origin: [value: '2020-01-15T10:30:00Z'],
               events: [[_type: 'FOO', x: 1]]
            ]
            def errors = new JsonInstanceValidation(flavor, version).validate(history)
            assert errors.any { it.instanceLocation.toString() == '/events/0/_type' }, "$flavor $version: $errors"
         }
      }
   }

   // root types are validated as themselves, not rejected as unknown
   void testRootTypesAreDispatched()
   {
      def types = ['FOLDER', 'COMPOSITION', 'EHR_STATUS', 'PERSON', 'ORGANISATION', 'GROUP', 'AGENT', 'ROLE', 'PARTY_RELATIONSHIP']
      FLAVORS.each { flavor ->
         VERSIONS.each { version ->
            types.each { type ->
               def errors = new JsonInstanceValidation(flavor, version).validate([_type: type, not_an_attribute: 1])
               assert !errors.any { it.instanceLocation.toString() == '/_type' }, "$flavor $version $type: $errors"
               assert errors.any { it.message.contains('not_an_attribute') }, "$flavor $version $type: $errors"
            }
         }
      }
   }

   private List<com.networknt.schema.Error> validateElementValue(String flavor, String version, String type, String value)
   {
      def status = ehrStatusWith(version, [
         _type: 'ITEM_TREE',
         name: [_type: 'DV_TEXT', value: 'tree'],
         archetype_node_id: 'at0002',
         items: [[
            _type: 'ELEMENT',
            name: [_type: 'DV_TEXT', value: 'element'],
            archetype_node_id: 'at0001',
            value: [_type: type, value: value]
         ]]
      ])
      return new JsonInstanceValidation(flavor, version).validate(status)
   }

   // the schemas that constrain the format of DV_TIME.value and DV_DURATION.value
   private static final List SCHEMAS_WITH_TIME_FORMATS = [['rm', '1.0.2'], ['api', '1.0.2'], ['rm', '1.0.3']]

   private void assertValues(String type, List valid, List invalid)
   {
      SCHEMAS_WITH_TIME_FORMATS.each { flavor, version ->
         valid.each { value ->
            def errors = validateElementValue(flavor, version, type, value)
            assert !errors, "$flavor $version $type '$value' should be valid: $errors"
         }
         invalid.each { value ->
            assert validateElementValue(flavor, version, type, value), "$flavor $version $type '$value' should be invalid"
         }
      }
   }

   // RM 1.0.2 Support IM, assumed types: the W designator can be combined with the others
   void testDurationValues()
   {
      assertValues('DV_DURATION',
         ['P1D', 'P2W', 'P1W2D', 'P2W14D', 'P12M51W14D', 'P1Y2W', 'P1WT1H', 'P1Y2M3DT4H5M6S', 'PT36H', 'PT0.5S', 'PT0,5S', '-P1D'],
         ['P', 'PT', 'P1YT', 'P1DT', '1Y', 'P1.5Y2M', 'P1D2W', 'PT1S1H', 'two days'])
   }

   // RM 1.0.2 Iso8601_time.valid_iso8601_time: basic, extended and partial forms, optional timezone
   void testTimeValues()
   {
      assertValues('DV_TIME',
         ['10:30:00', '00:00:00', '23:59:59', '23:59:60', '10:30:00.123', '10:30:00,123',
          '10:30:00Z', '10:30:00+02:00', '10:30:00-0300', '10:30:00+02',
          '103000', '103000Z', '10:30', '1030', '10', '10:30Z'],
         ['24:00:00', '240000', '25:00:00', '10:61:00', '10:30:61', '10:3', '10:30:0', '10:30:00+25:00', '10.5', 'noon'])
   }

   void testValidation102InvalidAdmin()
   {
      //def uri = 'https://gist.githubusercontent.com/pieterbos/81651d2d7a5041a130ecb21b0a852e39/raw/2f31b9c7067bccf192256358da868ee8fbc7239a/OpenEHR%2520RM%2520json%2520schema,%2520with%2520default%2520instances%2520of%2520objects%2520addedcorrectly.json'
      //def jsonValidator = new JsonInstanceValidation(uri)
      def jsonValidator = new JsonInstanceValidation()

      // these files are loaded from the resources included from the JAR in the classpath
      def testCaseFile = 'canonical_json/invalid/admin.json'

      def slurper = new JsonSlurper()
      def map

      //final URI testCaseFileUri = URI.create("classpath:" + testCaseFile)
      InputStream ins = Thread.currentThread().getContextClassLoader().getResourceAsStream(testCaseFile)

      if (!ins) throw new Exception("Test file $testCaseFile not found")

      map = slurper.parseText(ins.text) // json string > map

      def rm_version = map.archetype_details.rm_version

      List<com.networknt.schema.Error> errors = jsonValidator.validate(map) // transforms map to json node then validates

      assert errors

      def err_name = errors.find{ it.keyword == 'required' && it.arguments == ['name'] && it.instanceLocation.toString() == '' }

      assert err_name
      assert err_name.keyword == "required"
   }

   void testValidation102InvalidEhrStatus()
   {
      //def uri = 'https://gist.githubusercontent.com/pieterbos/81651d2d7a5041a130ecb21b0a852e39/raw/2f31b9c7067bccf192256358da868ee8fbc7239a/OpenEHR%2520RM%2520json%2520schema,%2520with%2520default%2520instances%2520of%2520objects%2520addedcorrectly.json'
      //def jsonValidator = new JsonInstanceValidation(uri)
      def jsonValidator = new JsonInstanceValidation()

      // these files are loaded from the resources included from the JAR in the classpath
      def testCaseFile = 'canonical_json/invalid/ehr_status.json'

      def slurper = new JsonSlurper()
      def map

      //final URI testCaseFileUri = URI.create("classpath:" + testCaseFile)
      InputStream ins = Thread.currentThread().getContextClassLoader().getResourceAsStream(testCaseFile)

      if (!ins) throw new Exception("Test file $testCaseFile not found")

      map = slurper.parseText(ins.text) // json string > map

      //def rm_version = map.archetype_details.rm_version

      List<com.networknt.schema.Error> errors = jsonValidator.validate(map) // transforms map to json node then validates

      assert errors

      def err_archetype_details = errors.find{ it.keyword == 'required' && it.arguments == ['archetype_details'] && it.instanceLocation.toString() == '' }

      assert err_archetype_details
      assert err_archetype_details.keyword == "required"
   }

   void testValidation102ContributionForImportWithTwoVersions()
   {
      def jsonValidator = new JsonInstanceValidation('api', '1.0.2')
      def testCaseFile = 'canonical_json/contribution_for_import.json'

      def slurper = new JsonSlurper()
      def map

      InputStream ins = Thread.currentThread().getContextClassLoader().getResourceAsStream(testCaseFile)

      if (!ins) throw new Exception("Test file $testCaseFile not found")

      map = slurper.parseText(ins.text)

      assert map._type == "CONTRIBUTION"
      assert map.versions instanceof List
      assert map.versions.size() == 2

      List<com.networknt.schema.Error> errors = jsonValidator.validate(map)

      assert !errors : errors*.message.join('\n')
   }
}
