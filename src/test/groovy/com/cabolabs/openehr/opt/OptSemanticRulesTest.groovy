package com.cabolabs.openehr.opt

import com.cabolabs.openehr.opt.parser.OperationalTemplateParser
import groovy.util.GroovyTestCase

/**
 * Semantic rules of the OPTs: an OPT that parses can still be invalid because its constraints contradict
 * each other (see FUTURE_WORK.md). The rules are not checked yet when the OPT is loaded, so this test has the
 * detection of the rule over the parsed OPT, that the load time check should use, and the OPTs it is tested on:
 * an OPT that breaks the rule and OPTs that don't.
 */
class OptSemanticRulesTest extends GroovyTestCase
{
   private static final String PS = File.separator

   private def parse(String resource)
   {
      def file = new File(getClass().getResource(resource).toURI())
      return new OperationalTemplateParser().parse(file.text)
   }

   /**
    * Rule: a container attribute with a lower cardinality bound above 0 (e.g. 1..*) needs at least one child that
    * is not an ARCHETYPE_SLOT. A slot is not resolved by the OPT, so no instance created from the OPT can fill it.
    * Returns the container attributes that break the rule.
    */
   private List containersWithOnlySlotsAndRequiredObjects(def opt)
   {
      opt.nodes.values().flatten().collectMany { obj ->
         obj.attributes.findAll { attr ->
            attr.cardinality && attr.children &&
            attr.children.every { it.type == 'ARCHETYPE_SLOT' } &&
            !attr.cardinality.interval.lowerUnbounded && attr.cardinality.interval.lower > 0
         }
      }
   }

   // items has cardinality 1..* and its only child is a slot: the OPT should fail the strict validation when it is loaded
   void testContainerWithRequiredObjectsAndOnlyASlotBreaksTheRule()
   {
      def opt = parse('/opts_invalid/com.cabolabs.openehr_opt.namespaces.default/invalid_slot_only_cardinality_en_v1.opt')

      def invalid = containersWithOnlySlotsAndRequiredObjects(opt)
      assert invalid.size() == 1
      assert invalid[0].rmAttributeName == 'items'
      assert invalid[0].cardinality.interval.lower == 1
      assert invalid[0].cardinality.interval.upperUnbounded
      assert invalid[0].children.size() == 1
      assert invalid[0].children[0].type == 'ARCHETYPE_SLOT'
   }

   // the same container with cardinality 0..* is valid
   void testContainerWithOnlyASlotAndNoRequiredObjectsIsValid()
   {
      def opt = parse('/opts_invalid/com.cabolabs.openehr_opt.namespaces.default/invalid_slot_only_cardinality_en_v1.opt')
      def attr = containersWithOnlySlotsAndRequiredObjects(opt)[0]

      attr.cardinality.interval.lower = 0
      assert containersWithOnlySlotsAndRequiredObjects(opt).isEmpty()
   }

   // OPTs with slots that follow the rule
   void testOptsWithSlotsThatFollowTheRule()
   {
      ['aboriginal_and_torres_strait_islander_health_check_master.opt', 'Stationärer_Versorgungsfall.opt'].each { name ->
         def opt = parse(PS +'opts'+ PS +'com.cabolabs.openehr_opt.namespaces.default'+ PS + name)
         assert opt.nodes.values().flatten().any { obj -> obj.attributes.any { attr -> attr.children.any { it.type == 'ARCHETYPE_SLOT' } } }, "${name} should have slots"
         assert containersWithOnlySlotsAndRequiredObjects(opt).isEmpty(), "${name}: ${containersWithOnlySlotsAndRequiredObjects(opt)*.templatePath}"
      }
   }
}
