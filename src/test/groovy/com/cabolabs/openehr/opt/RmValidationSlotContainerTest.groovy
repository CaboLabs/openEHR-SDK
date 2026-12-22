package com.cabolabs.openehr.opt

import com.cabolabs.openehr.opt.instance_generator.RmInstanceGenerator
import com.cabolabs.openehr.opt.manager.*
import com.cabolabs.openehr.rm_1_0_2.composition.Composition
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.representation.Cluster
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.representation.Element
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time.*
import com.cabolabs.openehr.rm_1_0_2.data_types.text.DvText
import com.cabolabs.openehr.validation.*
import groovy.util.GroovyTestCase

/**
 * A container attribute can have an ARCHETYPE_SLOT among its children. The slot is an unresolved
 * reference, so the items that fill it can't be validated, but the other children of the same
 * attribute are resolved constraints and the items that match them must be validated.
 *
 * The fixture OPT 'opts_date_time_slot' is the one of RmValidationDateTimeFlowTest with a slot of
 * CLUSTER added to the items of the EVALUATION, together with the 40 ELEMENTs (a pattern each).
 */
class RmValidationSlotContainerTest extends GroovyTestCase
{
   static final String TEMPLATE_ID = 'date_time_constraints_slot.en.v1'

   private OptManager manager

   protected void setUp()
   {
      manager = OptManager.getInstance()
      manager.init(new OptRepositoryFSImpl(getClass().getResource('/opts_date_time_slot').toURI()))
   }

   // the composition with all the ELEMENTs of the template with a valid value
   private Composition composition()
   {
      def opt = manager.getOpt(TEMPLATE_ID)
      def compo = new RmInstanceGenerator().generateVersionFromOPT(opt, true).data
      compo.content[0].data.items.each { e ->
         def n = e.name.value
         // the full value is valid for the patterns that allow it, and for the rest the partial value
         e.value = n.startsWith('time') ? new DvTime(value: '10:30:00') : n.startsWith('date time') ? new DvDateTime(value: '2024-10-17T10:30:00') : new DvDate(value: '2024-10-17')
      }
      return compo
   }

   private List items(Composition compo)
   {
      compo.content[0].data.items
   }

   private RmValidationReport validate(Composition compo)
   {
      new RmValidator2(manager).dovalidate(compo, OptManager.DEFAULT_NAMESPACE)
   }

   private Element element(Composition compo, String name)
   {
      items(compo).find { it.name.value == name }
   }

   private String path(def error)
   {
      (error.dataPath != null ? error.dataPath : error.path) ?: ''
   }

   // the template of the fixture has the slot
   void testTheTemplateHasASlotAmongTheChildrenOfItems()
   {
      def opt = manager.getOpt(TEMPLATE_ID)
      def evaluation = opt.definition.getAttr('content').children[0]
      def items = evaluation.getAttr('data').children[0].getAttr('items')
      assert items.children.count { it.type == 'ARCHETYPE_SLOT' } == 1
      assert items.children.count { it.type != 'ARCHETYPE_SLOT' } >= 40
   }

   // a resolved child next to the slot is validated: a partial date where the pattern requires the full date
   void testResolvedSiblingsOfASlotAreValidated()
   {
      def compo = composition()

      // the baseline: the values we set are not valid for all the patterns, so the patterns they violate are the baseline
      def baseline = validate(compo).errors.collect { path(it) }.sort()

      def target = element(compo, 'date yyyy-mm-dd')
      int index = items(compo).indexOf(target)
      target.value.value = '2024-10'

      def errors = validate(compo).errors.findAll { path(it).startsWith("/content(0)/data/items(${index})") }
      assert errors.size() == 1, "${errors}"
      assert errors[0].error.contains("missing components required by the date pattern 'yyyy-mm-dd'")
      assert path(errors[0]) == "/content(0)/data/items(${index})/value/value"

      // and the rest of the composition has the same errors than before
      def after = validate(compo).errors.collect { path(it) }.sort()
      assert after.size() == baseline.size() + 1
   }

   // all the resolved children are checked, the dataPath of each item is set by the validation
   void testItemsNextToASlotAreVisitedByTheValidation()
   {
      def compo = composition()
      validate(compo)
      items(compo).eachWithIndex { e, i ->
         assert e.dataPath == "/content(0)/data/items(${i})", "${e.name.value}: ${e.dataPath}"
      }
   }

   // a valid value next to a slot has no error
   void testValidValueNextToASlotHasNoError()
   {
      def compo = composition()
      def target = element(compo, 'date yyyy-mm-dd')
      int index = items(compo).indexOf(target)
      def errors = validate(compo).errors.findAll { path(it).startsWith("/content(0)/data/items(${index})") }
      assert !errors, "${errors}"
   }

   // an item that fills the slot (a CLUSTER of any archetype) is not reported as an item not defined in the template
   void testItemFillingTheSlotIsAccepted()
   {
      def compo = composition()
      def before = validate(compo).errors.size()

      items(compo) << new Cluster(
         archetype_node_id: 'openEHR-EHR-CLUSTER.any_archetype.v1',
         name: new DvText(value: 'Any archetype'),
         items: []
      )

      def report = validate(compo)
      assert report.errors.size() == before, "${report.errors.findAll { path(it).contains('items(' + (items(compo).size() - 1) + ')') }}"
   }

   // an item that doesn't match a resolved child nor the slot is still reported
   void testItemNotDefinedInTheTemplateIsStillReported()
   {
      def compo = composition()

      // the type of the slot is CLUSTER, so an ELEMENT with an unknown node id doesn't fit in the slot
      items(compo) << new Element(
         archetype_node_id: 'at9998',
         name: new DvText(value: 'Not in the template'),
         value: new DvText(value: 'x')
      )

      int index = items(compo).size() - 1
      def errors = validate(compo).errors.findAll { path(it).startsWith("/content(0)/data/items(${index})") }
      assert errors.size() == 1, "${errors}"
      assert errors[0].error.contains('the RM object contains an item that is not defined in the template')
   }
}
