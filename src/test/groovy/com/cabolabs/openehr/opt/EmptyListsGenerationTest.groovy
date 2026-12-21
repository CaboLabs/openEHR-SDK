package com.cabolabs.openehr.opt

import groovy.json.JsonSlurper
import groovy.util.GroovyTestCase
import com.cabolabs.openehr.formats.OpenEhrJsonSerializer
import com.cabolabs.openehr.opt.instance_generator.JsonInstanceCanonicalGenerator2
import com.cabolabs.openehr.opt.instance_generator.RmInstanceGenerator
import com.cabolabs.openehr.opt.instance_validation.JsonInstanceValidation
import com.cabolabs.openehr.opt.manager.OptManager
import com.cabolabs.openehr.opt.manager.OptRepository
import com.cabolabs.openehr.opt.manager.OptRepositoryFSImpl
import com.cabolabs.openehr.opt.parser.OperationalTemplateParser
import com.cabolabs.openehr.validation.RmValidator2

/**
 * #238: instances generated from these templates had empty arrays that the RM JSON Schema rejects (minItems 1):
 * COMPOSITION.content (adverse.opt), ROLE.capabilities (generic_role.opt), SECTION.items and CLUSTER.items
 * (GECCO_core.opt, clusters whose items are only constrained by slots).
 */
class EmptyListsGenerationTest extends GroovyTestCase {

   private static String PS = System.getProperty("file.separator")

   // the generators pick random values and alternatives, each case is generated a few times
   private static final int RUNS = 3

   private opt(String name)
   {
      String path = PS +"opts"+ PS +"com.cabolabs.openehr_opt.namespaces.default"+ PS + name
      return new OperationalTemplateParser().parse(new File(getClass().getResource(path).toURI()).text)
   }

   private List schemaErrors(String json)
   {
      return new JsonInstanceValidation('rm', '1.0.2').validate(json)*.message
   }

   // paths of empty arrays and of CLUSTERs without items in a parsed JSON instance
   private List emptyLists(Object o, String path = '$')
   {
      def found = []
      if (o instanceof Map)
      {
         if (o._type == 'CLUSTER' && !o.items) found << path +' CLUSTER without items'
         o.each { k, v -> found.addAll(emptyLists(v, path +'.'+ k)) }
      }
      else if (o instanceof List)
      {
         if (o.isEmpty()) found << path
         o.eachWithIndex { v, i -> found.addAll(emptyLists(v, path +'['+ i +']')) }
      }
      return found
   }

   private String rmComposition(String template)
   {
      def c = new RmInstanceGenerator().generateCompositionFromOPT(opt(template), false)
      return new OpenEhrJsonSerializer().serialize(c)
   }

   private String jsonComposition(String template)
   {
      return new JsonInstanceCanonicalGenerator2().generateJSONCompositionStringFromOPT(opt(template), false)
   }

   private void assertCompositions(String template)
   {
      RUNS.times {
         [rm: rmComposition(template), json: jsonComposition(template)].each { generator, json ->

            assert schemaErrors(json) == [], "${generator} ${template}"
            assert emptyLists(new JsonSlurper().parseText(json)) == [], "${generator} ${template}"
         }
      }
   }

   void testCompositionWithoutContent()
   {
      assertCompositions('adverse.opt')
   }

   void testSectionsAndClustersWithSlots()
   {
      assertCompositions('GECCO_core.opt')
   }

   // positive case: templates with content, sections and clusters keep them
   void testCompositionWithContent()
   {
      RUNS.times {
         [rm: rmComposition('GECCO_core.opt'), json: jsonComposition('GECCO_core.opt')].each { generator, json ->

            def c = new JsonSlurper().parseText(json)
            assert c.content, generator
            assert c.content.any{ it._type == 'SECTION' && it.items }, generator
         }
      }
   }

   void testVersion()
   {
      RUNS.times {
         def v = new RmInstanceGenerator().generateVersionFromOPT(opt('GECCO_core.opt'), true)
         String json = new OpenEhrJsonSerializer().serialize(v)
         assert emptyLists(new JsonSlurper().parseText(json)) == []

         json = new JsonInstanceCanonicalGenerator2().generateJSONVersionStringFromOPT(opt('GECCO_core.opt'), true)
         assert emptyLists(new JsonSlurper().parseText(json)) == []
      }
   }

   // leaving clusters out doesn't break the validation against the template
   void testTemplateValidation()
   {
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource(PS +'opts').toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)

      ['adverse.opt', 'GECCO_core.opt'].each { template ->

         // the file names don't match the template ids, so they are loaded by location
         String location = new File(getClass().getResource(PS +"opts"+ PS +"com.cabolabs.openehr_opt.namespaces.default"+ PS + template).toURI()).path
         opt_manager.loadFromLocation(location, OptManager.DEFAULT_NAMESPACE, true)

         RUNS.times {
            def c = new RmInstanceGenerator().generateCompositionFromOPT(opt(template), false)
            def report = new RmValidator2(opt_manager).dovalidate(c, OptManager.DEFAULT_NAMESPACE)
            assert report.errors.size() == 0, "${template}: ${report.errors.collect{ it.dataPath +' '+ it.message }}"
         }
      }
   }

   void testRoleWithoutCapabilities()
   {
      RUNS.times {
         def r = new RmInstanceGenerator().generateRoleFromOPT(opt('generic_role.opt'))
         String json = new OpenEhrJsonSerializer().serialize(r)

         assert !new JsonSlurper().parseText(json).containsKey('capabilities')
         assert emptyLists(new JsonSlurper().parseText(json)) == []
         assert !schemaErrors(json).any{ it.contains('minimum of 1 items') }

         def g = new JsonInstanceCanonicalGenerator2()
         g.opt = opt('generic_role.opt')
         def m = g.generateRole()
         assert !m.containsKey('capabilities')
         assert emptyLists(m) == []
      }
   }

   void testRoleWithCapabilities()
   {
      def r = new RmInstanceGenerator().generateRoleFromOPT(opt('generic_role_complete.opt'))
      def json = new JsonSlurper().parseText(new OpenEhrJsonSerializer().serialize(r))
      assert json.capabilities

      def g = new JsonInstanceCanonicalGenerator2()
      g.opt = opt('generic_role_complete.opt')
      assert g.generateRole().capabilities
   }
}
