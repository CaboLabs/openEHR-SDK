package com.cabolabs.openehr.opt

import com.cabolabs.openehr.formats.OpenEhrJsonParser
import com.cabolabs.openehr.formats.OpenEhrJsonParserQuick
import com.cabolabs.openehr.formats.OpenEhrXmlSerializer
import com.cabolabs.openehr.formats.OpenEhrJsonSerializer

import com.cabolabs.openehr.opt.instance_validation.XmlValidation
import com.cabolabs.openehr.rm_1_0_2.common.archetyped.Archetyped
import com.cabolabs.openehr.rm_1_0_2.composition.Composition
import com.cabolabs.openehr.rm_1_0_2.composition.EventContext
import com.cabolabs.openehr.rm_1_0_2.composition.content.entry.AdminEntry
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.ItemTree
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time.DvDateTime
import com.cabolabs.openehr.rm_1_0_2.data_types.text.CodePhrase
import com.cabolabs.openehr.rm_1_0_2.data_types.text.DvCodedText
import com.cabolabs.openehr.rm_1_0_2.data_types.text.DvText
import com.cabolabs.openehr.rm_1_0_2.ehr.Ehr
import com.cabolabs.openehr.rm_1_0_2.support.identification.ArchetypeId
import com.cabolabs.openehr.rm_1_0_2.support.identification.HierObjectId
import com.cabolabs.openehr.rm_1_0_2.support.identification.TemplateId
import com.cabolabs.openehr.rm_1_0_2.support.identification.TerminologyId
import groovy.util.GroovyTestCase
import groovy.json.JsonOutput
import com.cabolabs.openehr.rm_1_0_2.common.change_control.OriginalVersion
import com.cabolabs.openehr.rm_1_0_2.common.change_control.Contribution
import com.cabolabs.openehr.rm_1_0_2.common.change_control.Version

import com.networknt.schema.*
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.cabolabs.openehr.opt.instance_validation.JsonInstanceValidation
import com.cabolabs.openehr.rm_1_0_2.ehr.EhrStatus
import com.cabolabs.openehr.rm_1_0_2.common.directory.Folder

import com.cabolabs.openehr.dto_1_0_2.common.change_control.ContributionDto

import groovy.json.JsonSlurper
import com.cedarsoftware.util.io.JsonWriter

import groovy.time.TimeCategory
import groovy.time.TimeDuration
import com.cabolabs.openehr.rm_1_0_2.Model

class OpenEhrJsonParserTest extends GroovyTestCase {

   private static String PS = System.getProperty("file.separator")

   void testParseAndValidateRole()
   {
      String path = "${PS}canonical_json${PS}demographic${PS}paciente_cua_instance.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text

      def parser = new OpenEhrJsonParserQuick(true)
      // parser.setSchemaFlavorAPI() // If it's a Role, it should be RM, if it's a RoleDto then it's API flavor
      def role = parser.parseJson(json)
      assert parser.getJsonValidationErrors() == null
   }


   // PARTY.details and PARTY_IDENTITY.details were parsed but not assigned by OpenEhrJsonParser (#225)
   void testParseDetailsOfPartyAndPartyIdentity()
   {
      String path = "${PS}canonical_json${PS}demographic${PS}person_complete_instance.json"
      String json = new File(getClass().getResource(path).toURI()).text

      [new OpenEhrJsonParser(), new OpenEhrJsonParserQuick()].each { parser ->
         def person = parser.parseJson(json)

         assert person.details != null, parser.class.simpleName +": PERSON.details is null"
         assert person.identities.size() == 1
         assert person.identities[0].details != null, parser.class.simpleName +": PARTY_IDENTITY.details is null"
         assert person.identities[0].details.items.size() == 3
      }
   }

   // This test is just to compare execution time for json parser calculating paths
   // vs. que quick one that doesn't calculate the paths.
   void testJsonParserNormalVsQuick()
   {
      String path = PS +"canonical_json"+ PS +"lab_results.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text


      def parser = new OpenEhrJsonParser()
      def parserq = new OpenEhrJsonParserQuick()


      Date start = new Date()
      (1..10).each {

         parser.parseJson(json)
      }
      Date end = new Date()

      TimeDuration td = TimeCategory.minus(end, start)
      println td


      start = new Date()
      (1..10).each {

         parserq.parseJson(json)
      }
      end = new Date()

      td = TimeCategory.minus(end, start)
      println td



      path = PS +"canonical_json"+ PS +"subfolders_in_directory_with_details_items.json"
      file = new File(getClass().getResource(path).toURI())
      json = file.text


      start = new Date()
      (1..10).each {

         parser.parseJson(json)
      }
      end = new Date()

      td = TimeCategory.minus(end, start)
      println td


      start = new Date()
      (1..10).each {

         parserq.parseJson(json)
      }
      end = new Date()

      td = TimeCategory.minus(end, start)
      println td

   }


   void testJsonParserFolder()
   {
      String path = PS +"canonical_json"+ PS +"subfolders_in_directory_with_details_items.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick(true) // true validates against JSON Schema
      Folder f = (Folder)parser.parseJson(json)

      println parser.getJsonValidationErrors()

      assert f

      assert f.items.size() == 1
      assert f.folders.size() == 2

      assert f.name.value == 'root'
      assert f.folders[0].name.value == 'subfolder 1'
      assert f.folders[1].name.value == 'subfolder 2'

      //def out = JsonWriter.objectToJson(f, [(JsonWriter.PRETTY_PRINT): true])
      //println out
   }

   // this test uses parser and serializer
   void testJsonParserFolder2()
   {
       def json = $/
         {
            "_type": "FOLDER",
            "name": {
               "_type": "DV_TEXT",
               "value": "root"
            },
            "archetype_node_id": "openEHR-EHR-FOLDER.generic.v1",
            "archetype_details": {
               "archetype_id": {
                  "value": "openEHR-EHR-FOLDER.generic.v1"
               },
               "template_id": {
                  "value": "generic_folder"
               },
               "rm_version": "1.0.2"
            },
            "folders": [
               {
                  "_type": "FOLDER",
                  "name": {
                     "_type": "DV_TEXT",
                     "value": "subfolder 1"
                  },
                  "archetype_node_id": "openEHR-EHR-FOLDER.generic.v1"
               },
               {
                  "_type": "FOLDER",
                  "name": {
                     "_type": "DV_TEXT",
                     "value": "subfolder 2"
                  },
                  "archetype_node_id": "openEHR-EHR-FOLDER.generic.v1"
               }
            ],
            "items": [
               {
                  "id": {
                     "_type": "HIER_OBJECT_ID",
                     "value": "d936409e-901f-4994-8d33-ed104d46015b"
                  },
                  "namespace": "EHR",
                  "type": "VERSIONED_COMPOSITION"
               }
            ]
         }
      /$

      def parser = new OpenEhrJsonParserQuick()
      Folder folder = parser.parseJson(json)


      // serialize status object
      def serializer = new OpenEhrJsonSerializer()
      String json2 = serializer.serialize(folder)

      println json2

      //def map1 = new JsonSlurper().parseText(json_ehr_status)
      //def map2 = new JsonSlurper().parseText(json2)
      //assert map1 == map2
   }


   void testJsonParserEhr()
   {
      def json_ehr = $/
         {
           "_type": "EHR",
           "system_id": {
             "value": "d60e2348-b083-48ce-93b9-916cef1d3a5a"
           },
           "ehr_id": {
             "value": "7d44b88c-4199-4bad-97dc-d78268e01398"
           },
           "ehr_access": {
             "id": {
               "_type": "OBJECT_VERSION_ID",
               "value": "8849182c-82ad-4088-a07f-48ead4180999::openEHRSys.example.com::1"
             },
             "namespace": "local",
             "type": "EHR_ACCESS"
           },
           "ehr_status": {
             "_type": "LOCATABLE_REF",
             "id": {
               "_type": "OBJECT_VERSION_ID",
               "value": "8849182c-82ad-4088-a07f-48ead4180515::openEHRSys.example.com::1"
             },
             "namespace": "local",
             "type": "EHR_STATUS"
           },
           "time_created": {
             "value": "2015-01-20T19:30:22.765+01:00"
           },
           "contributions": []
         }
      /$

      def parser = new OpenEhrJsonParserQuick(true)
      Ehr ehr = parser.parseEhr(json_ehr)

      assert ehr

      assert ehr.system_id.value == "d60e2348-b083-48ce-93b9-916cef1d3a5a"

      assert ehr.ehr_status.id.value == "8849182c-82ad-4088-a07f-48ead4180515::openEHRSys.example.com::1"
      assert ehr.ehr_status.type == "EHR_STATUS"
   }

   void testJsonParserEhrWithSchemaError()
   {
      def json_ehr = $/
         {
           "_type": "EHR",
           "system_id": {
             "value": "d60e2348-b083-48ce-93b9-916cef1d3a5a"
           },
           "ehr_id": {
             "value": "7d44b88c-4199-4bad-97dc-d78268e01398"
           },
           "time_created": {
             "value": "2015-01-20T19:30:22.765+01:00"
           }
         }
      /$

      def parser = new OpenEhrJsonParserQuick(true)

      Ehr ehr = parser.parseEhr(json_ehr)

      assert !ehr

      // Set<ValitaionMessage>
      // https://javadoc.io/doc/com.networknt/json-schema-validator/1.0.51/com/networknt/schema/ValidationMessage.html
      def errors = parser.getJsonValidationErrors()

      def err_ehr_access = errors.find{ it.message == "\$.ehr_access: is missing but it is required" }

      assert err_ehr_access
      assert err_ehr_access.type == "required"


      def err_ehr_status = errors.find{ it.message == "\$.ehr_status: is missing but it is required" }

      assert err_ehr_status
      assert err_ehr_status.type == "required"
   }


   void testJsonParserEhrStatus()
   {
       def json_ehr_status = $/
         {
            "_type": "EHR_STATUS",
            "name": {
               "_type": "DV_TEXT",
               "value": "EHR Status"
            },
            "archetype_details": {
               "archetype_id": {
                  "value": "openEHR-EHR-EHR_STATUS.generic.v1"
               },
               "template_id": {
                  "value": "generic.en.v1"
               },
               "rm_version": "1.0.2"
            },
            "archetype_node_id": "openEHR-EHR-EHR_STATUS.generic.v1",
            "subject": {
               "external_ref": {
                  "id": {
                     "_type": "GENERIC_ID",
                     "value": "ins01",
                     "scheme": "id_scheme"
                  },
                  "namespace": "DEMOGRAPHIC",
                  "type": "PERSON"
               }
            },
            "is_modifiable": true,
            "is_queryable": true
         }
      /$

      def parser = new OpenEhrJsonParserQuick(true)
      EhrStatus status = parser.parseJson(json_ehr_status)

      assert status.archetype_node_id == "openEHR-EHR-EHR_STATUS.generic.v1"
      assert status.name.value == "EHR Status"
      assert status.subject != null
      assert status.subject.external_ref.id.value == "ins01"
      assert status.subject.external_ref.namespace == "DEMOGRAPHIC"
      assert status.other_details == null
      assert status.is_modifiable == true
      assert status.is_queryable == true

      // serialize status object
      def serializer = new OpenEhrJsonSerializer()
      String json2 = serializer.serialize(status)


      def map1 = new JsonSlurper().parseText(json_ehr_status)
      def map2 = new JsonSlurper().parseText(json2)

      assert map1 == map2
   }

   void testJsonParserEhrStatusWithSchemaError()
   {
       def json_ehr_status = $/
         {
            "_type": "EHR_STATUS",
            "archetype_node_id": "openEHR-EHR-EHR_STATUS.generic.v1",
            "archetype_details": {
               "archetype_id": {
                  "value": "openEHR-EHR-EHR_STATUS.generic.v1"
               },
               "template_id": {
                  "value": "ehr_status.en.v1"
               },
               "rm_version": "1.0.2"
            },
            "subject": {
               "external_ref": {
                  "id": {
                     "_type": "GENERIC_ID",
                     "value": "ins01",
                     "scheme": "id_scheme"
                  },
                  "namespace": "DEMOGRAPHIC",
                  "type": "PERSON"
               }
            }
         }
      /$

      def parser = new OpenEhrJsonParserQuick(true)
      EhrStatus status = parser.parseJson(json_ehr_status)

      assert !status

      // Set<ValitaionMessage>
      // https://javadoc.io/doc/com.networknt/json-schema-validator/1.0.51/com/networknt/schema/ValidationMessage.html
      def errors = parser.getJsonValidationErrors()

      def err_name = errors.find{ it.message == "\$.name: is missing but it is required" }

      assert err_name
      assert err_name.type == "required"

      // TODO
      //[$.name: is missing but it is required, $.is_queryable: is missing but it is required, $.is_modifiable: is missing but it is required]
   }

   void testJsonParserInstruction()
   {
      String path = PS +"canonical_json"+ PS +"lab_order.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      Composition c = (Composition)parser.parseJson(json)


      // TODO assert paths

      def out = JsonWriter.objectToJson(c.content, [(JsonWriter.PRETTY_PRINT): true])
      println out
   }

   void testJsonParserObservation()
   {
      String path = PS +"canonical_json"+ PS +"lab_results.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      Composition c = (Composition)parser.parseJson(json)

      // TODO assert paths

      def out = JsonWriter.objectToJson(c.content, [(JsonWriter.PRETTY_PRINT): true])
      println out
   }

   void testJsonParserNoNameType()
   {
      println "== testJsonParserNoNameType =="
      String path = PS +"canonical_json"+ PS +"composition_missing_name_type.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      Composition c = (Composition)parser.parseJson(json)

      assert c != null
      // TODO assert paths

      def out = JsonWriter.objectToJson(c.content, [(JsonWriter.PRETTY_PRINT): true])
      println out
   }

   void testJsonParserReferralWithParticipations()
   {
      String path = PS +"canonical_json"+ PS +"referral.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      Composition c = (Composition)parser.parseJson(json)

      assert c != null

      /* NOTE: the new parser doesn't calculate the paths
      assert c.path     == '/'
      assert c.dataPath == '/'

      assert c.context.path     == '/context'
      assert c.context.dataPath == '/context'

      assert c.content[0].path     == '/content[archetype_id=openEHR-EHR-INSTRUCTION.request-referral.v1]'
      assert c.content[0].dataPath == '/content(0)'

      assert c.content[0].protocol.path     == '/content[archetype_id=openEHR-EHR-INSTRUCTION.request-referral.v1]/protocol[at0008]'
      assert c.content[0].protocol.dataPath == '/content(0)/protocol'

      assert c.content[0].protocol.items[0].path     == '/content[archetype_id=openEHR-EHR-INSTRUCTION.request-referral.v1]/protocol[at0008]/items[at0010]'
      assert c.content[0].protocol.items[0].dataPath == '/content(0)/protocol/items(0)'

      // there are more items in the protocol

      assert c.content[0].activities[0].path     == '/content[archetype_id=openEHR-EHR-INSTRUCTION.request-referral.v1]/activities[at0001]'
      assert c.content[0].activities[0].dataPath == '/content(0)/activities(0)'

      assert c.content[0].activities[0].description.path     == '/content[archetype_id=openEHR-EHR-INSTRUCTION.request-referral.v1]/activities[at0001]/description[at0009]'
      assert c.content[0].activities[0].description.dataPath == '/content(0)/activities(0)/description'

      assert c.content[0].activities[0].description.items[0].path     == '/content[archetype_id=openEHR-EHR-INSTRUCTION.request-referral.v1]/activities[at0001]/description[at0009]/items[at0121]'
      assert c.content[0].activities[0].description.items[0].dataPath == '/content(0)/activities(0)/description/items(0)'
      */

      // there are more items in the description

      //def out = JsonWriter.objectToJson(c.content, [(JsonWriter.PRETTY_PRINT): true])
      //println out
   }

   void testJsonParserAdminEntry()
   {
      String path = PS +"canonical_json"+ PS +"admin.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      Composition c = (Composition)parser.parseJson(json)

      assert c != null

      // This doesn't handle loops created by the parent references of PATHABLE
      //def out = JsonOutput.toJson(c)
      //out = JsonOutput.prettyPrint(out)
      //println out

      /* NOTE: the new parser doesn't calculate the paths
      assert c.path     == '/'
      assert c.dataPath == '/'

      assert c.context.path     == '/context'
      assert c.context.dataPath == '/context'

      assert c.content[0].path     == '/content[archetype_id=openEHR-EHR-ADMIN_ENTRY.minimal.v1]'
      assert c.content[0].dataPath == '/content(0)'

      assert c.content[0].data.path     == '/content[archetype_id=openEHR-EHR-ADMIN_ENTRY.minimal.v1]/data[at0001]'
      assert c.content[0].data.dataPath == '/content(0)/data'

      assert c.content[0].data.items[0].path     == '/content[archetype_id=openEHR-EHR-ADMIN_ENTRY.minimal.v1]/data[at0001]/items[at0002]'
      assert c.content[0].data.items[0].dataPath == '/content(0)/data/items(0)'
      */

      //def out = JsonWriter.objectToJson(c, [(JsonWriter.PRETTY_PRINT): true])
      //println out
   }

   void testJsonParserVersion()
   {
      String path = PS +"canonical_json"+ PS +"version_test_all_datatypes_en.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      Version v = parser.parseVersionJson(json)
      // TODO: check internals

      assert v != null
   }

   void testJsonParserVersionOtherInputVersionUids()
   {
      def parser = new OpenEhrJsonParserQuick()

      def baseVersion = [
         _type: 'ORIGINAL_VERSION',
         uid: [
            _type: 'OBJECT_VERSION_ID',
            value: '9624982a-9f42-41a5-9318-ae13d5f5031f::5530f100-71c2-43f4-a5f8-34735f94581c::1'
         ],
         contribution: [
            id: [
               _type: 'HIER_OBJECT_ID',
               value: '7d44b88c-4199-4bad-97dc-d78268e01398'
            ],
            namespace: 'local',
            type: 'CONTRIBUTION'
         ],
         commit_audit: [
            system_id: 'test',
            committer: [
               _type: 'PARTY_IDENTIFIED',
               name: 'Charles Atlas'
            ],
            time_committed: [
               value: '2015-01-20T19:30:22.765+01:00'
            ],
            change_type: [
               value: 'creation',
               defining_code: [
                  terminology_id: [
                     value: 'openehr'
                  ],
                  code_string: '249'
               ]
            ]
         ],
         lifecycle_state: [
            value: 'complete',
            defining_code: [
               terminology_id: [
                  value: 'openehr'
               ],
               code_string: '532'
            ]
         ]
      ]

      Version nullFieldVersion = parser.parseVersionJson(JsonOutput.toJson(baseVersion + [
         other_input_version_uids: null
      ]))
      assert nullFieldVersion instanceof OriginalVersion
      assert ((OriginalVersion)nullFieldVersion).other_input_version_uids == null

      Version emptyFieldVersion = parser.parseVersionJson(JsonOutput.toJson(baseVersion + [
         other_input_version_uids: []
      ]))
      assert emptyFieldVersion instanceof OriginalVersion
      assert ((OriginalVersion)emptyFieldVersion).other_input_version_uids != null
      assert ((OriginalVersion)emptyFieldVersion).other_input_version_uids.isEmpty()

      Version valuesFieldVersion = parser.parseVersionJson(JsonOutput.toJson(baseVersion + [
         other_input_version_uids: [
            [_type: 'OBJECT_VERSION_ID', value: '11111111-2222-3333-4444-555555555555::local-system::2'],
            [_type: 'OBJECT_VERSION_ID', value: 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee::local-system::7']
         ]
      ]))
      assert valuesFieldVersion instanceof OriginalVersion
      assert ((OriginalVersion)valuesFieldVersion).other_input_version_uids != null
      assert ((OriginalVersion)valuesFieldVersion).other_input_version_uids.collect { it.value } as Set == [
         '11111111-2222-3333-4444-555555555555::local-system::2',
         'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee::local-system::7'
      ] as Set
   }

   void testJsonParserVersionInsteadOfComposition()
   {
      String path = PS +"canonical_json"+ PS +"version_test_all_datatypes_en.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()

      String message = shouldFail {
         parser.parseJson(json) // this tries to parse a pathable cant parse the provided version
      }

      assert message == "Can't parse JSON, check ORIGINAL_VERSION is a LOCATABLE type. If you tried to parse a VERSION, use the parseVersionJson method"
   }

   void testJsonParserCompositionInsteadOfVersion()
   {
      String path = PS +"canonical_json"+ PS +"admin.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()

      String message = shouldFail {
         parser.parseVersionJson(json) // this tries to parse a version cant parse the provided composition
      }

      assert message == "Can't parse JSON: type COMPOSITION should be either ORIGINAL_VERSION or IMPORTED_VERSION"
   }

   void testJsonParserVersionList()
   {
      println "--- testJsonParserVersionList ---"
      String path = PS +"canonical_json"+ PS +"version_list_test_all_datatypes_en.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      List<Version> vl = parser.parseVersionList(json)

      // TODO: check internals

      assert vl.size() == 1
      assert vl[0].uid.value == '93bbff8b-cdd5-43a3-8d71-194a735cc704::CABOLABS::1'

      println vl[0].data.context.start_time

      //def out = JsonWriter.objectToJson(vl, [(JsonWriter.PRETTY_PRINT): true])
      //println out
   }

   // this is the contribution from the RM
   void testJsonParserContribution()
   {
      String path = PS +"canonical_json"+ PS +"contribution_test_all_datatypes_en.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick(true)
      Contribution contribution = parser.parseContribution(json)

      // TODO: check internals

      assert contribution.versions.size() == 1
      assert contribution.versions[0].id.value == 'fb458d9c-1323-42bc-b7f8-787f3660a0b5::CABOLABS::1'
   }

   // this is the contribution used in the API
   void testJsonParserContributionDto()
   {
      String path = PS +"canonical_json"+ PS +"contribution_dto_test_all_datatypes_en.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick(true)
      ContributionDto contribution = parser.parseContributionDto(json)

      if (!contribution)
      {
         println parser.getJsonValidationErrors()
      }

      // TODO: check internals

      assert contribution.versions.size() == 1
      assert contribution.versions[0].uid.value == '93bbff8b-cdd5-43a3-8d71-194a735cc704::CABOLABS::1'
   }

   // TODO: move to the XML test suite
   /*
   void testXmlSerializerCompo()
   {
      Composition c = new Composition()

      c.name = new DvText(value: 'clinical document')
      c.archetype_node_id = 'openEHR-EHR-COMPOSITION.doc.v1'
      c.uid = new HierObjectId(value: UUID.randomUUID())

      c.language = new CodePhrase()
      c.language.code_string = '1234'
      c.language.terminology_id = new TerminologyId(value:'LOCAL')

      c.territory = new CodePhrase()
      c.territory.code_string = 'UY'
      c.territory.terminology_id = new TerminologyId(value:'LOCAL')

      c.category = new DvCodedText()
      c.category.value = 'event'
      c.category.defining_code = new CodePhrase()
      c.category.defining_code.code_string = '531'
      c.category.defining_code.terminology_id = new TerminologyId(value:'openehr')

      c.archetype_details = new Archetyped()
      c.archetype_details.archetype_id = new ArchetypeId(value: c.archetype_node_id)
      c.archetype_details.template_id = new TemplateId()
      c.archetype_details.template_id.value = 'doc.en.v1'

      c.context = new EventContext()
      c.context.start_time = new DvDateTime(value: '2021-01-14T10:10:00Z')
      c.context.location = 'location'

      c.context.setting = new DvCodedText()
      c.context.setting.value = 'setting'
      c.context.setting.defining_code = new CodePhrase()
      c.context.setting.defining_code.code_string = '12345'
      c.context.setting.defining_code.terminology_id = new TerminologyId(value:'LOCAL')

      AdminEntry a = new AdminEntry()

      a.language = new CodePhrase()
      a.language.code_string = 'ES'
      a.language.terminology_id = new TerminologyId(value:'ISO_639-1')

      a.encoding = new CodePhrase()
      a.encoding.code_string = 'UTF-8'
      a.encoding.terminology_id = new TerminologyId(value:'IANA_character-sets')

      a.archetype_node_id = 'openEHR-EHR-ADMIN_ENTRY.test.v1'
      a.name = new DvText(value:'admin')
      a.data = new ItemTree(name: new DvText(value:'tree'))

      c.content.add(a)

      OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
      String out = serial.serialize(c)

      //println out
   }
   */


   void testJsonParserAdminEntryToXml()
   {
      // parse JSON
      String path = PS +"canonical_json"+ PS +"admin.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      Composition c = (Composition)parser.parseJson(json)

      // serialize to XML
      OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
      String xml = serial.serialize(c)
      //println xml

      // validate xml
      def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
      def validator = new XmlValidation(inputStream)
      assert validateXMLInstance(validator, xml)
   }


   void testJsonParserInstructionToXml()
   {
      // parse JSON
      String path = PS +"canonical_json"+ PS +"lab_order.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      Composition c = (Composition)parser.parseJson(json)

      // serialize to XML
      OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
      String xml = serial.serialize(c)
      //println xml

      // validate xml
      def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
      def validator = new XmlValidation(inputStream)
      assert validateXMLInstance(validator, xml)
   }


   void testJsonParserObservationToXml()
   {
      // parse JSON
      String path = PS +"canonical_json"+ PS +"lab_results.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParserQuick()
      Composition c = (Composition)parser.parseJson(json)

      // serialize to XML
      OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
      String xml = serial.serialize(c)
      //println xml

      // validate xml
      def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
      def validator = new XmlValidation(inputStream)
      assert validateXMLInstance(validator, xml)
   }

   void testJsonParserReferralWithParticipationsToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"referral.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   void testJsonParserMinimalActionToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"minimal_action.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }


   void testJsonParserMinimalEvaluationToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"minimal_evaluation.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   void testJsonParserNestedToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"nested.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   void testJsonParserOximetriaToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"oximetria_obs.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   void testJsonParserPhysicalActivityToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"physical_activity.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   void testJsonParserProzedurToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"prozedur.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   void testJsonParserAmdAssessmentToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"amd_assessment.en.v1.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   void testJsonParserDiagnoseToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"diagnose.de.v1.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   void testJsonParserExperimentalRespToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"experimental_respiratory_parameters_document.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     OriginalVersion v = (OriginalVersion)parser.parseVersionJson(json)


     //def out = JsonOutput.toJson(v)
     //out = JsonOutput.prettyPrint(out)
     //println out


     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(v)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   void testJsonParserKorptempToXml()
   {
     // parse JSON
     String path = PS +"canonical_json"+ PS +"intensivmedizinisches_monitoring_korpertemperatur.json"
     File file = new File(getClass().getResource(path).toURI())
     String json = file.text
     def parser = new OpenEhrJsonParserQuick()
     Composition c = (Composition)parser.parseJson(json)

     // serialize to XML
     OpenEhrXmlSerializer serial = new OpenEhrXmlSerializer()
     String xml = serial.serialize(c)
     //println xml

     // validate xml
     def inputStream = this.getClass().getResourceAsStream('/xsd/Version.xsd')
     def validator = new XmlValidation(inputStream)
     assert validateXMLInstance(validator, xml)
   }

   static boolean validateXMLInstance(validator, xml)
   {
      if (!validator.validate(xml))
      {
         println 'NOT VALID'
         println '====================================='
         validator.errors.each {
            println it
         }
         println '====================================='

         return false
      }

      return true
   }



   void testCompositionJsonParseValidationSerializationValidation()
   {
      String path = PS +"canonical_json"+ PS +"admin.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text

      // JSON VALIDATION
      def jsonValidator = new JsonInstanceValidation()
      //ObjectMapper mapper = new ObjectMapper()
      //InputStream ins = Thread.currentThread().getContextClassLoader().getResourceAsStream(path)
      //JsonNode json = mapper.readTree(ins)
      Set<ValidationMessage> errors = jsonValidator.validate(json)

      assert errors.size() == 0

      // JSON PARSE
      def parser = new OpenEhrJsonParserQuick()
      Composition compo = (Composition)parser.parseJson(json)

      // TODO: COMPOSITION VALIDATION AGAINST OPT

      // JSON SERIALIZATION
      def serializer = new OpenEhrJsonSerializer()
      String json2 = serializer.serialize(compo)
      errors = jsonValidator.validate(json2)


      // TODO: use asserts
      // JSON VALIDATION
      def out = JsonOutput.toJson(errors)
      out = JsonOutput.prettyPrint(out)
      //println out

      println json2

      assert errors.size() == 0
   }




   void testJsonParsePerson()
   {
       def json = $/
         {
            "_type": "ORIGINAL_VERSION",
            "uid": {
               "_type": "OBJECT_VERSION_ID",
               "value": "e50e7e48-fb93-45eb-ac7d-892ba4154c5c::ATOMIK::1"
            },
            "contribution": {
               "id": {
                  "_type": "HIER_OBJECT_ID",
                  "value": "683cd722-a886-44eb-ae3e-55eb18a2ed06"
               },
               "namespace": "EHR::COMMON",
               "type": "CONTRIBUTION"
            },
            "commit_audit": {
               "system_id": "ATOMIK",
               "committer": {
                  "_type": "PARTY_IDENTIFIED",
                  "name": "John Doe",
                  "external_ref": {
                     "id": {
                        "_type": "HIER_OBJECT_ID",
                        "value": "BC8132EA-8F4A-11E7-BB31-BE2E44B06B34"
                     },
                     "namespace": "demographic",
                     "type": "PERSON"
                  }
               },
               "time_committed": {
                  "value": "2023-03-27T00:03:30Z"
               },
               "change_type": {
                  "value": "creation",
                  "defining_code": {
                     "terminology_id": {
                        "value": "openehr"
                     },
                     "code_string": "249"
                  }
               }
            },
            "data": {
               "_type": "PERSON",
               "name": {
                  "_type": "DV_TEXT",
                  "value": "generic person"
               },
               "uid": {
                  "_type": "OBJECT_VERSION_ID",
                  "value": "e50e7e48-fb93-45eb-ac7d-892ba4154c5c::ATOMIK::1"
               },
               "archetype_details": {
                  "archetype_id": {
                     "_type": "ARCHETYPE_ID",
                     "value": "openEHR-DEMOGRAPHIC-PERSON.generic_person.v1"
                  },
                  "template_id": {
                     "_type": "TEMPLATE_ID",
                     "value": "generic_person"
                  },
                  "rm_version": "1.0.2"
               },
               "archetype_node_id": "openEHR-DEMOGRAPHIC-PERSON.generic.v1",
               "identities": [{
                  "_type": "PARTY_IDENTITY",
                  "name": {
                     "_type": "DV_TEXT",
                     "value": "identity"
                  },
                  "archetype_node_id": "at0004",
                  "details": {
                     "_type": "ITEM_TREE",
                     "name": {
                        "_type": "DV_TEXT",
                        "value": "tree"
                     },
                     "archetype_node_id": "at0005",
                     "items": [{
                        "_type": "ELEMENT",
                        "name": {
                           "_type": "DV_TEXT",
                           "value": "name"
                        },
                        "archetype_node_id": "at0006",
                        "value": {
                           "_type": "DV_TEXT",
                           "value": "Pablo Pazos"
                        }
                     }]
                  }
               }],
               "roles": [{
                  "_type": "ROLE",
                  "name": {
                     "_type": "DV_TEXT",
                     "value": "Patient"
                  },
                  "archetype_details": {
                     "archetype_id": {
                        "_type": "ARCHETYPE_ID",
                        "value": "openEHR-DEMOGRAPHIC-ROLE.generic_role.v1"
                     },
                     "template_id": {
                        "_type": "TEMPLATE_ID",
                        "value": "generic_role"
                     },
                     "rm_version": "1.0.2"
                  },
                  "archetype_node_id": "openEHR-DEMOGRAPHIC-ROLE.generic.v1",
                  "identities": [{
                     "_type": "PARTY_IDENTITY",
                     "name": {
                        "_type": "DV_TEXT",
                        "value": "identity"
                     },
                     "archetype_node_id": "at0004",
                     "details": {
                        "_type": "ITEM_TREE",
                        "name": {
                           "_type": "DV_TEXT",
                           "value": "tree"
                        },
                        "archetype_node_id": "at0005",
                        "items": [{
                           "_type": "ELEMENT",
                           "name": {
                              "_type": "DV_TEXT",
                              "value": "name"
                           },
                           "archetype_node_id": "at0006",
                           "value": {
                              "_type": "DV_TEXT",
                              "value": "patient"
                           }
                        }]
                     }
                  }]
               }]
            },
            "lifecycle_state": {
               "value": "complete",
               "defining_code": {
                  "terminology_id": {
                     "value": "openehr"
                  },
                  "code_string": "532"
               }
            }
         }
      /$

      def parser = new OpenEhrJsonParserQuick(true)
      parser.setSchemaFlavorAPI()
      Version version = parser.parseVersionJson(json)

      println parser.getJsonValidationErrors()

      assert version

      // // Set<ValitaionMessage>
      // // https://javadoc.io/doc/com.networknt/json-schema-validator/1.0.51/com/networknt/schema/ValidationMessage.html
      // def errors = parser.getJsonValidationErrors()

      // def err_name = errors.find{ it.message == "\$.name: is missing but it is required" }

      // assert err_name
      // assert err_name.type == "required"

      // TODO
      //[$.name: is missing but it is required, $.is_queryable: is missing but it is required, $.is_modifiable: is missing but it is required]
   }

   void testQuickParserNsIndexes()
   {
      String path = PS +"canonical_json"+ PS +"admin.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text

      def parser = new OpenEhrJsonParserQuick()
      def compo = parser.parseJson(json)

      assert compo != null

      // Walk the tree recursively and print ns* values for each node.
      // Locatables have nsLeft + nsRight; DataValues have nsPos.
      // Quick parser skips path calculation, so identify nodes by rmType + archetype_node_id.
      printNsIndexes(compo, 0)
   }

   private void printNsIndexes(Object node, int depth)
   {
      String indent = "  " * depth

      if (node instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Locatable) {
         def loc = (com.cabolabs.openehr.rm_1_0_2.common.archetyped.Locatable) node
         println "${indent}[LOCATABLE] ${loc.getRmType()} [${loc.archetype_node_id}]  nsLeft=${loc.nsLeft}  nsRight=${loc.nsRight}"
      } else if (node instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Pathable) {
         println "${indent}[PATHABLE] ${node.class.simpleName}  nsLeft=${node.nsLeft}  nsRight=${node.nsRight}"
      } else if (node instanceof com.cabolabs.openehr.rm_1_0_2.data_types.basic.DataValue) {
         println "${indent}[DATAVALUE] ${node.class.simpleName}  nsPos=${node.nsPos}"
      } else {
         return
      }

      def attrs = Model.get_attribute_map(rmTypeName(node))
      if (!attrs) return
      attrs.each { attrName, attrType ->
         def mp = node.metaClass.hasProperty(node, attrName)
         if (!mp) return
         def val = mp.getProperty(node)
         if (val == null) return
         if (val instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Pathable ||
             val instanceof com.cabolabs.openehr.rm_1_0_2.data_types.basic.DataValue) {
            printNsIndexes(val, depth + 1)
         } else if (val instanceof List) {
            val.each { item ->
               if (item instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Pathable ||
                   item instanceof com.cabolabs.openehr.rm_1_0_2.data_types.basic.DataValue)
                  printNsIndexes(item, depth + 1)
            }
         }
      }
   }

   void testNsContainmentMatchesPath()
   {
      String path = PS +"canonical_json"+ PS +"admin.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text

      // Main parser sets dataPath on Locatables — use it to verify ancestry
      def parser = new OpenEhrJsonParser()
      def compo = parser.parseJson(json)

      // Collect all Pathables (Locatable + non-Locatable like EventContext) with dataPath and ns bounds
      List<Map> pathables = []
      collectPathables(compo, pathables)

      println "Collected ${pathables.size()} pathables:"
      pathables.each { println "  ${it.type}  ${it.dataPath}  nsLeft=${it.nsLeft}  nsRight=${it.nsRight}" }

      // For every pair (A, B) where A.dataPath is a strict path-prefix of B.dataPath,
      // A is an ancestor of B => A.nsLeft < B.nsLeft && B.nsRight < A.nsRight
      int pairsChecked = 0
      pathables.eachWithIndex { a, i ->
         pathables.eachWithIndex { b, j ->
            if (i == j) return
            if (isPathAncestor(a.dataPath, b.dataPath)) {
               assert a.nsLeft < b.nsLeft : "ancestor nsLeft(${a.nsLeft}) should be < descendant nsLeft(${b.nsLeft}): ${a.dataPath} -> ${b.dataPath}"
               assert b.nsRight < a.nsRight : "descendant nsRight(${b.nsRight}) should be < ancestor nsRight(${a.nsRight}): ${a.dataPath} -> ${b.dataPath}"
               println "  OK: ${a.type} ${a.dataPath} [${a.nsLeft},${a.nsRight}] contains ${b.type} ${b.dataPath} [${b.nsLeft},${b.nsRight}]"
               pairsChecked++
            }
         }
      }
      assert pairsChecked > 0 : "No ancestor/descendant pairs found — test is vacuous"

      // For Elements with a DV value, verify nsLeft < dv.nsPos < nsRight
      collectElementDvPairs(compo).each { pair ->
         def elem = pair.element
         def dv = pair.dv
         assert elem.nsLeft < dv.nsPos : "element nsLeft(${elem.nsLeft}) should be < dv nsPos(${dv.nsPos})"
         assert dv.nsPos < elem.nsRight : "dv nsPos(${dv.nsPos}) should be < element nsRight(${elem.nsRight})"
         println "  OK: element [${elem.nsLeft},${elem.nsRight}] contains dv ${dv.class.simpleName} nsPos=${dv.nsPos}"
      }
   }

   private boolean isPathAncestor(String ancestorPath, String descendantPath)
   {
      if (!ancestorPath || !descendantPath) return false
      if (ancestorPath == descendantPath) return false
      // root '/' is ancestor of every other path
      if (ancestorPath == '/') return descendantPath.startsWith('/')
      return descendantPath.startsWith(ancestorPath + '/')
   }

   private String rmTypeName(Object node) {
      (node.class.simpleName - 'Dto').replaceAll(/([A-Z])/, /_$1/).toUpperCase().replaceAll(/^_/, '')
   }

   private void collectPathables(Object node, List<Map> result)
   {
      if (!(node instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Pathable)) return
      result << [dataPath: node.dataPath, nsLeft: node.nsLeft, nsRight: node.nsRight, type: node.class.simpleName]
      def attrs = Model.get_attribute_map(rmTypeName(node))
      if (!attrs) return
      attrs.each { attrName, attrType ->
         def mp = node.metaClass.hasProperty(node, attrName)
         if (!mp) return
         def val = mp.getProperty(node)
         if (val == null) return
         if (val instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Pathable) {
            collectPathables(val, result)
         } else if (val instanceof List) {
            val.each { item ->
               if (item instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Pathable)
                  collectPathables(item, result)
            }
         }
      }
   }

   private List<Map> collectElementDvPairs(Object node)
   {
      List<Map> pairs = []
      if (node instanceof com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.representation.Element) {
         def elem = (com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.representation.Element) node
         if (elem.value instanceof com.cabolabs.openehr.rm_1_0_2.data_types.basic.DataValue) {
            pairs << [element: elem, dv: elem.value]
         }
      }
      if (node instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Pathable) {
         def attrs = Model.get_attribute_map(rmTypeName(node))
         if (attrs) {
            attrs.each { attrName, attrType ->
               def mp = node.metaClass.hasProperty(node, attrName)
               if (!mp) return
               def val = mp.getProperty(node)
               if (val == null) return
               if (val instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Pathable) {
                  pairs.addAll(collectElementDvPairs(val))
               } else if (val instanceof List) {
                  val.each { item ->
                     if (item instanceof com.cabolabs.openehr.rm_1_0_2.common.archetyped.Pathable)
                        pairs.addAll(collectElementDvPairs(item))
                  }
               }
            }
         }
      }
      return pairs
   }

   private String referralWithDuration(String duration)
   {
      String path = PS +"canonical_json"+ PS +"referral.json"
      String json = new File(getClass().getResource(path).toURI()).text
      assert json.contains('"value": "PT30M"')
      return json.replace('"value": "PT30M"', '"value": '+ JsonOutput.toJson(duration))
   }

   // DV_DURATION.Value_valid, see Iso8601Duration for the accepted syntax
   void testJsonParserValidDuration()
   {
      ['PT30M', 'P2W3D', '-P3M', 'PT0.5S'].each { duration ->

         [new OpenEhrJsonParser(), new OpenEhrJsonParserQuick()].each { parser ->

            def c = parser.parseJson(referralWithDuration(duration))
            assert c
         }
      }
   }

   void testJsonParserInvalidDuration()
   {
      ['P', 'PT', 'P1YT', '1Y', 'P1.5Y2M', 'PT0,5S', ''].each { duration ->

         [new OpenEhrJsonParser(), new OpenEhrJsonParserQuick()].each { parser ->

            Throwable e = null
            try
            {
               parser.parseJson(referralWithDuration(duration))
            }
            catch (com.cabolabs.openehr.formats.JsonParseException ex)
            {
               e = ex
            }
            assert e, "${duration} ${parser.getClass().simpleName} should fail"

            // the root parse method wraps the exception, the cause has the duration error
            def messages = []
            for (Throwable t = e; t != null; t = t.cause) messages << t.message
            assert messages.any{ it?.contains("DV_DURATION.value '${duration}' is not a valid ISO 8601 duration") }, "${duration} ${parser.getClass().simpleName}: ${messages}"
         }
      }
   }

   private Map jsonMap(String file)
   {
      String path = PS +"canonical_json"+ PS + file
      return (Map)new JsonSlurper().parseText(new File(getClass().getResource(path).toURI()).text)
   }

   private void eachDvDuration(Object o, Closure c)
   {
      if (o instanceof Map)
      {
         if (o._type == 'DV_DURATION') c(o)
         o.values().each { eachDvDuration(it, c) }
      }
      else if (o instanceof List)
      {
         o.each { eachDvDuration(it, c) }
      }
   }

   private List<String> causeMessages(Throwable e)
   {
      def messages = []
      for (Throwable t = e; t != null; t = t.cause) messages << t.message
      return messages
   }

   private void assertDurationRejected(String json, String shownValue)
   {
      [new OpenEhrJsonParser(), new OpenEhrJsonParserQuick()].each { parser ->

         Throwable e = null
         try
         {
            parser.parseJson(json)
         }
         catch (com.cabolabs.openehr.formats.JsonParseException ex)
         {
            e = ex
         }

         String name = parser.getClass().simpleName
         assert e, "${name} should fail for ${shownValue}"
         assert causeMessages(e).any{ it?.contains("DV_DURATION.value '${shownValue}' is not a valid ISO 8601 duration") }, "${name}: ${causeMessages(e)}"
      }
   }

   // the value must be a JSON string, a number, boolean, object or array is rejected
   void testJsonParserDurationValueNotString()
   {
      [5, 1.5, true, [:], ['P1D']].each { value ->

         def map = jsonMap('referral.json')
         eachDvDuration(map) { it.value = value }

         assertDurationRejected(JsonOutput.toJson(map), "${value}") // as the parser message shows it
      }
   }

   // DV_DURATION.value is mandatory
   void testJsonParserDurationValueMissingOrNull()
   {
      def map = jsonMap('referral.json')
      eachDvDuration(map) { it.value = null }
      assertDurationRejected(JsonOutput.toJson(map), 'null')

      map = jsonMap('referral.json')
      eachDvDuration(map) { it.remove('value') }
      assertDurationRejected(JsonOutput.toJson(map), 'null')
   }

   // observation with HISTORY.period, HISTORY.duration and an INTERVAL_EVENT with width
   private Map observationWithDurations(String period, String duration, String width)
   {
      def map = jsonMap('minimal_observation.en.v1_instance_7696347.json')
      def history = map.content[0].data

      history.period   = [_type: 'DV_DURATION', value: period]
      history.duration = [_type: 'DV_DURATION', value: duration]

      def event = history.events[0]
      event._type = 'INTERVAL_EVENT'
      event.width = [_type: 'DV_DURATION', value: width]
      event.math_function = [
         _type: 'DV_CODED_TEXT',
         value: 'mean',
         defining_code: [terminology_id: [value: 'openehr'], code_string: '146']
      ]

      return map
   }

   void testJsonParserHistoryAndIntervalEventDurations()
   {
      String json = JsonOutput.toJson(observationWithDurations('PT1H', '-P2W3D', 'PT0.5S'))

      [new OpenEhrJsonParser(), new OpenEhrJsonParserQuick()].each { parser ->

         def c = parser.parseJson(json)
         def history = c.content[0].data

         assert history.period.value == 'PT1H'
         assert history.period.magnitude == 3600
         assert history.duration.value == '-P2W3D'
         assert history.duration.magnitude == -17 * 86400
         assert history.events[0].width.value == 'PT0.5S'
         assert history.events[0].width.magnitude == 0.5
      }
   }

   void testJsonParserInvalidHistoryAndIntervalEventDurations()
   {
      assertDurationRejected(JsonOutput.toJson(observationWithDurations('P', 'PT1H', 'PT1H')), 'P')
      assertDurationRejected(JsonOutput.toJson(observationWithDurations('PT1H', 'P1YT', 'PT1H')), 'P1YT')
      assertDurationRejected(JsonOutput.toJson(observationWithDurations('PT1H', 'PT1H', 'PT0,5S')), 'PT0,5S')
   }
}
