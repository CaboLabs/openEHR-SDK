package com.cabolabs.openehr.formats

import com.cabolabs.openehr.dto_1_0_2.demographic.PartyRelationshipDto
import com.cabolabs.openehr.dto_1_0_2.demographic.PersonDto
import com.cabolabs.openehr.rm_1_0_2.demographic.PartyRelationship
import groovy.json.JsonOutput
import groovy.util.GroovyTestCase

/**
 * PARTY_RELATIONSHIP.source and .target are mandatory. The quick parser reports a missing source or target, a
 * missing _type or a missing id with a clear JsonParseException instead of a NullPointerException (issue #210).
 */
class PartyRelationshipParserTest extends GroovyTestCase
{
   private static final Map NAME = [_type: 'DV_TEXT', value: 'x']

   private static Map person()
   {
      [_type: 'PERSON', name: NAME, archetype_node_id: 'at0001']
   }

   private static Map ref(Map id = [_type: 'HIER_OBJECT_ID', value: 'cf9c8328-8e43-407a-bcb1-90bd88fd52f3'])
   {
      [_type: 'PARTY_REF', namespace: 'demographic', type: 'PERSON', id: id]
   }

   private static String relationship(Map ends)
   {
      JsonOutput.toJson([_type: 'PARTY_RELATIONSHIP', name: NAME, archetype_node_id: 'at0001'] + ends)
   }

   // The parser wraps the failure of a parse method in a generic message; the cause says what is wrong.
   private static String reason(Closure c)
   {
      try
      {
         c()
      }
      catch (Throwable e)
      {
         Throwable cause = e
         while (cause.cause) cause = cause.cause
         assert cause instanceof JsonParseException : "expected a JsonParseException, got ${cause.class.simpleName}: ${cause.message}"
         return cause.message
      }
      fail('expected an exception')
   }

   private static OpenEhrJsonParserQuick api()
   {
      def parser = new OpenEhrJsonParserQuick()
      parser.setSchemaFlavorAPI()
      parser
   }

   // -- API flavor -------------------------------------------------------------------
   // The API receives PARTY_REF at source and target, so PARTY_RELATIONSHIP is parsed as the RM class, not as a DTO,
   // in both flavors. Only the actors and the roles are DTOs in the API flavor.

   void testApiFlavorParsesRefsAtSourceAndTarget()
   {
      def rel = api().parseJson(relationship(source: ref(), target: ref()))
      assert rel instanceof PartyRelationship
      assert rel.source.id.value == 'cf9c8328-8e43-407a-bcb1-90bd88fd52f3'
      assert rel.target.id.value == 'cf9c8328-8e43-407a-bcb1-90bd88fd52f3'
   }

   void testApiFlavorStillParsesActorsAsDtos()
   {
      assert api().parseJson(JsonOutput.toJson(person())) instanceof PersonDto
   }

   void testApiFlavorMissingSource()
   {
      assert reason { api().parseJson(relationship(target: ref())) } == 'PARTY_RELATIONSHIP.source is required and must be an object'
   }

   void testApiFlavorMissingTarget()
   {
      assert reason { api().parseJson(relationship(source: ref())) } == 'PARTY_RELATIONSHIP.target is required and must be an object'
   }

   void testApiFlavorSourceIsNotAnObject()
   {
      assert reason { api().parseJson(relationship(source: 'x', target: ref())) } == 'PARTY_RELATIONSHIP.source is required and must be an object'
   }

   void testApiFlavorDoesNotAcceptAnActorAtSource()
   {
      assert reason { api().parseJson(relationship(source: person(), target: ref())) } == 'PARTY_REF.id is required and must be an object'
   }

   void testApiFlavorVersionWithARelationshipParsesTheRmClass()
   {
      def version = [
         _type: 'ORIGINAL_VERSION',
         uid: [_type: 'OBJECT_VERSION_ID', value: '9624982a-9f42-41a5-9318-ae13d5f5031f::5530f100-71c2-43f4-a5f8-34735f94581c::1'],
         commit_audit: [
            system_id: 'test',
            committer: [_type: 'PARTY_IDENTIFIED', name: 'Charles Atlas'],
            time_committed: [value: '2015-01-20T19:30:22.765+01:00'],
            change_type: [value: 'creation', defining_code: [terminology_id: [value: 'openehr'], code_string: '249']]
         ],
         lifecycle_state: [value: 'complete', defining_code: [terminology_id: [value: 'openehr'], code_string: '532']],
         data: [_type: 'PARTY_RELATIONSHIP', name: NAME, archetype_node_id: 'at0001', source: ref(), target: ref()]
      ]
      def v = api().parseVersionJson(JsonOutput.toJson(version))
      assert v.data instanceof PartyRelationship
   }

   // -- Resolved references -----------------------------------------------------------
   // What a client gets from the server with resolveRefs=true: the referenced parties at source and target.

   void testParseResolvedRelationship()
   {
      def rel = new OpenEhrJsonParserQuick().parsePartyRelationshipDto(relationship(source: person(), target: person()))
      assert rel instanceof PartyRelationshipDto
      assert rel.source instanceof PersonDto
      assert rel.target instanceof PersonDto
   }

   void testParseResolvedRelationshipDoesNotNeedTheApiFlavor()
   {
      assert api().parsePartyRelationshipDto(relationship(source: person(), target: person())) instanceof PartyRelationshipDto
   }

   void testParseResolvedRelationshipIsNotValidatedAgainstTheSchema()
   {
      // the schemas have PARTY_REF at source and target: validating would reject the resolved form
      def rel = new OpenEhrJsonParserQuick(true).parsePartyRelationshipDto(relationship(source: person(), target: person()))
      assert rel instanceof PartyRelationshipDto
   }

   void testParseResolvedRelationshipRequiresTheType()
   {
      assert reason { new OpenEhrJsonParserQuick().parsePartyRelationshipDto(JsonOutput.toJson([name: NAME])) } ==
         '_type PARTY_RELATIONSHIP required to parse a PARTY_RELATIONSHIP with resolved refs'
   }

   void testParseResolvedRelationshipMissingSource()
   {
      assert reason { new OpenEhrJsonParserQuick().parsePartyRelationshipDto(relationship(target: person())) } == 'PARTY_RELATIONSHIP.source is required and must be an object'
   }

   void testParseResolvedRelationshipMissingTarget()
   {
      assert reason { new OpenEhrJsonParserQuick().parsePartyRelationshipDto(relationship(source: person())) } == 'PARTY_RELATIONSHIP.target is required and must be an object'
   }

   void testParseResolvedRelationshipSourceWithoutType()
   {
      assert reason { new OpenEhrJsonParserQuick().parsePartyRelationshipDto(relationship(source: [name: NAME], target: person())) } == '_type required for PARTY_RELATIONSHIP.source'
   }

   void testParseResolvedRelationshipTargetWithoutType()
   {
      assert reason { new OpenEhrJsonParserQuick().parsePartyRelationshipDto(relationship(source: person(), target: [name: NAME])) } == '_type required for PARTY_RELATIONSHIP.target'
   }

   void testSerializedResolvedRelationshipCanBeParsedByTheClient()
   {
      // server: serialize with the resolved parties; client: parse the response
      def dto = new OpenEhrJsonParserQuick().parsePartyRelationshipDto(relationship(source: person(), target: person()))
      def json = new OpenEhrJsonSerializer().serialize(dto)
      def parsed = new OpenEhrJsonParserQuick().parsePartyRelationshipDto(json)
      assert parsed.source instanceof PersonDto
      assert parsed.target instanceof PersonDto
   }

   // -- RM flavor -------------------------------------------------------------------

   void testRmParsesRefsAtSourceAndTarget()
   {
      def rel = new OpenEhrJsonParserQuick().parseJson(relationship(source: ref(), target: ref()))
      assert rel instanceof PartyRelationship
      assert rel.source.id.value == 'cf9c8328-8e43-407a-bcb1-90bd88fd52f3'
      assert rel.target.id.value == 'cf9c8328-8e43-407a-bcb1-90bd88fd52f3'
   }

   void testRmMissingSource()
   {
      assert reason { new OpenEhrJsonParserQuick().parseJson(relationship(target: ref())) } == 'PARTY_RELATIONSHIP.source is required and must be an object'
   }

   void testRmMissingTarget()
   {
      assert reason { new OpenEhrJsonParserQuick().parseJson(relationship(source: ref())) } == 'PARTY_RELATIONSHIP.target is required and must be an object'
   }

   void testRmSourceWithoutId()
   {
      def source = ref()
      source.remove('id')
      assert reason { new OpenEhrJsonParserQuick().parseJson(relationship(source: source, target: ref())) } == 'PARTY_REF.id is required and must be an object'
   }

   void testRmSourceIdWithoutType()
   {
      assert reason { new OpenEhrJsonParserQuick().parseJson(relationship(source: ref([value: 'x']), target: ref())) } == '_type required for PARTY_REF.id'
   }

   // -- With schema validation ------------------------------------------------------
   // The JSON Schemas (flavors rm and api) type source and target as PARTY_REF, so a wrong _type is a schema error
   // and the parser returns null with the errors, before any parse method is looked up: no MissingMethodException.

   private static String validatedRelationship(Map ends)
   {
      def details = [
         archetype_id: [_type: 'ARCHETYPE_ID', value: 'openEHR-DEMOGRAPHIC-PARTY_RELATIONSHIP.generic_relationship.v1'],
         template_id:  [_type: 'TEMPLATE_ID', value: 'generic_relationship'],
         rm_version:   '1.0.2'
      ]
      JsonOutput.toJson([
         _type: 'PARTY_RELATIONSHIP', name: NAME, archetype_node_id: 'at0001', archetype_details: details,
         uid: [_type: 'HIER_OBJECT_ID', value: '11111111-8e43-407a-bcb1-90bd88fd52f3']
      ] + ends)
   }

   private static void assertSchemaErrorForWrongType(OpenEhrJsonParserQuick parser, String json, String path)
   {
      def relationship = parser.parseJson(json) // must not throw
      assert relationship == null
      def errors = parser.jsonValidationErrors
      assert errors.size() == 1
      assert errors[0].message.startsWith("${path}._type")
      assert errors[0].message.contains('PARTY_REF')
   }

   void testRmFlavorWrongSourceTypeIsASchemaError()
   {
      assertSchemaErrorForWrongType(new OpenEhrJsonParserQuick(true), validatedRelationship(source: ref().plus(_type: 'FOO'), target: ref()), '$.source')
   }

   void testRmFlavorWrongTargetTypeIsASchemaError()
   {
      assertSchemaErrorForWrongType(new OpenEhrJsonParserQuick(true), validatedRelationship(source: ref(), target: ref().plus(_type: 'FOO')), '$.target')
   }

   void testApiFlavorWithValidationParsesRefsAtSourceAndTarget()
   {
      // before, this was accepted by the schema and failed with a MissingMethodException for parsePARTY_REFDto
      def parser = new OpenEhrJsonParserQuick(true)
      parser.setSchemaFlavorAPI()
      def rel = parser.parseJson(validatedRelationship(source: ref(), target: ref()))
      assert rel instanceof PartyRelationship
      assert !parser.jsonValidationErrors
   }

   void testApiFlavorWrongSourceTypeIsASchemaError()
   {
      def parser = new OpenEhrJsonParserQuick(true)
      parser.setSchemaFlavorAPI()
      assertSchemaErrorForWrongType(parser, validatedRelationship(source: ref().plus(_type: 'FOO'), target: ref()), '$.source')
   }

   void testApiFlavorWrongTargetTypeIsASchemaError()
   {
      def parser = new OpenEhrJsonParserQuick(true)
      parser.setSchemaFlavorAPI()
      assertSchemaErrorForWrongType(parser, validatedRelationship(source: ref(), target: ref().plus(_type: 'FOO')), '$.target')
   }
}
