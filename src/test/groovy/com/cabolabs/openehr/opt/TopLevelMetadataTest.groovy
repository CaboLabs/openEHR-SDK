package com.cabolabs.openehr.opt

import com.cabolabs.openehr.opt.manager.OptManager
import com.cabolabs.openehr.opt.manager.OptRepository
import com.cabolabs.openehr.opt.manager.OptRepositoryFSImpl
import com.cabolabs.openehr.validation.InvalidObjectMetadataException
import com.cabolabs.openehr.validation.RmValidator2
import com.cabolabs.openehr.rm_1_0_2.common.archetyped.Archetyped
import com.cabolabs.openehr.rm_1_0_2.common.directory.Folder
import com.cabolabs.openehr.rm_1_0_2.composition.Composition
import com.cabolabs.openehr.rm_1_0_2.demographic.*
import com.cabolabs.openehr.rm_1_0_2.ehr.EhrStatus
import com.cabolabs.openehr.rm_1_0_2.support.identification.TemplateId

/**
 * The top-level LOCATABLE types must have archetype_details.template_id.value to find the OPT.
 * RmValidator2 must throw InvalidObjectMetadataException, never a NPE, when it is missing.
 */
class TopLevelMetadataTest extends GroovyTestCase {

   private static final String NS = 'com.cabolabs.openehr_opt.namespaces.default'

   private RmValidator2 validator

   void setUp()
   {
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource("/opts").toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)
      validator = new RmValidator2(opt_manager)
   }

   private List<Closure> factories = [
      { -> new Composition() },
      { -> new Folder() },
      { -> new EhrStatus() },
      { -> new Person() },
      { -> new Organization() },
      { -> new Group() },
      { -> new Agent() },
      { -> new Role() },
      { -> new PartyRelationship() }
   ]

   private Map<String, Closure> metadata_cases = [
      'no archetype_details'        : { -> null },
      'no template_id'              : { -> new Archetyped() },
      'template_id without value'   : { -> new Archetyped(template_id: new TemplateId()) },
      'template_id with null value' : { -> new Archetyped(template_id: new TemplateId(value: null)) },
      'template_id with empty value': { -> new Archetyped(template_id: new TemplateId(value: '')) }
   ]

   void testAllTopLevelTypesAndMetadataCases()
   {
      int checked = 0

      factories.each { factory ->
         metadata_cases.each { name, metadata ->
            def rm_object = factory()
            rm_object.archetype_details = metadata()
            String type = rm_object.getClass().getSimpleName()

            def e = shouldFail(InvalidObjectMetadataException) {
               validator.dovalidate(rm_object, NS)
            }

            assert e.contains(type), "${type} / ${name}: message should name the type: ${e}"
            assert e.contains('archetype_details'), "${type} / ${name}: ${e}"
            checked++
         }
      }

      assert checked == 9 * 5
   }

   void testMessageNamesTheMissingPart()
   {
      def compo = new Composition()
      assert shouldFail(InvalidObjectMetadataException) { validator.dovalidate(compo, NS) }.contains("'archetype_details'")

      compo.archetype_details = new Archetyped()
      assert shouldFail(InvalidObjectMetadataException) { validator.dovalidate(compo, NS) }.contains("'archetype_details.template_id'")

      compo.archetype_details.template_id = new TemplateId()
      assert shouldFail(InvalidObjectMetadataException) { validator.dovalidate(compo, NS) }.contains("'archetype_details.template_id.value'")
   }
}
