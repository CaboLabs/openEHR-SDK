package com.cabolabs.openehr.formats

import com.cabolabs.openehr.dto_1_0_2.demographic.PartyRelationshipDto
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

   // -- DTO flavor ------------------------------------------------------------------

   void testDtoParsesActorsAtSourceAndTarget()
   {
      def rel = api().parseJson(relationship(source: person(), target: person()))
      assert rel instanceof PartyRelationshipDto
      assert rel.source
      assert rel.target
   }

   void testDtoMissingSource()
   {
      assert reason { api().parseJson(relationship(target: person())) } == 'PARTY_RELATIONSHIP.source is required and must be an object'
   }

   void testDtoMissingTarget()
   {
      assert reason { api().parseJson(relationship(source: person())) } == 'PARTY_RELATIONSHIP.target is required and must be an object'
   }

   void testDtoSourceIsNotAnObject()
   {
      assert reason { api().parseJson(relationship(source: 'x', target: person())) } == 'PARTY_RELATIONSHIP.source is required and must be an object'
   }

   void testDtoSourceWithoutType()
   {
      assert reason { api().parseJson(relationship(source: [name: NAME], target: person())) } == '_type required for PARTY_RELATIONSHIP.source'
   }

   void testDtoTargetWithoutType()
   {
      assert reason { api().parseJson(relationship(source: person(), target: [name: NAME])) } == '_type required for PARTY_RELATIONSHIP.target'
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
}
