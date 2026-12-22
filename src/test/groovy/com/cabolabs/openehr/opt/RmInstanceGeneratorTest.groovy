package com.cabolabs.openehr.opt

import com.cabolabs.openehr.formats.OpenEhrJsonSerializer
import com.cabolabs.openehr.formats.OpenEhrXmlParser
import com.cabolabs.openehr.formats.OpenEhrXmlSerializer
import com.cabolabs.openehr.opt.instance_generator.RmInstanceGenerator
import com.cabolabs.openehr.opt.manager.OptManager
import com.cabolabs.openehr.opt.manager.OptRepository
import com.cabolabs.openehr.opt.manager.OptRepositoryFSImpl
import com.cabolabs.openehr.opt.parser.OperationalTemplateParser
import com.cabolabs.openehr.rm_1_0_2.common.change_control.Contribution
import com.cabolabs.openehr.rm_1_0_2.common.change_control.Version
import com.cabolabs.openehr.rm_1_0_2.composition.Composition
import com.cabolabs.openehr.validation.RmValidationReport
import com.cabolabs.openehr.validation.RmValidator2
import groovy.util.GroovyTestCase

import com.cabolabs.openehr.rm_1_0_2.common.archetyped.Locatable

class RmInstanceGeneratorTest extends GroovyTestCase {

   private static String PS = System.getProperty("file.separator")

   void testRmIngenVersionEval()
   {
      String path = PS +"opts"+ PS +"com.cabolabs.openehr_opt.namespaces.default"+ PS +"minimal_evaluation_en_v1.opt"
      File file = new File(getClass().getResource(path).toURI())
      String xml = file.text
      def parser = new OperationalTemplateParser()
      def opt = parser.parse(xml)

      def ingen = new RmInstanceGenerator()
      def version = ingen.generateVersionFromOPT(opt, true)

      assert version != null

      // TODO: check data at paths

      // Serializing to check the contents, this could be removed from the test
      def serial = new OpenEhrJsonSerializer()
      println serial.serialize(version)

      // Validation of the composition against the OPT
      String opt_repo_path = PS + "opts"
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource(opt_repo_path).toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)
      //opt_manager.loadAll()

      RmValidator2 validator = new RmValidator2(opt_manager)
      RmValidationReport report = validator.dovalidate(version.data, OptManager.DEFAULT_NAMESPACE)

      assert report.errors.size() == 0
   }

   void testRmIngenVersionPatDetail()
   {
      String path = PS +"opts"+ PS +"com.cabolabs.openehr_opt.namespaces.default"+ PS +"patient_detail.opt"
      File file = new File(getClass().getResource(path).toURI())
      String xml = file.text
      def parser = new OperationalTemplateParser()
      def opt = parser.parse(xml)

      def ingen = new RmInstanceGenerator()
      def version = ingen.generateVersionFromOPT(opt, true)

      assert version != null

      // TODO: check data at paths

      // Serializing to check the contents, this could be removed from the test
      def serial = new OpenEhrJsonSerializer()
      println serial.serialize(version)

      // Validation of the composition against the OPT
      String opt_repo_path = PS + "opts"
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource(opt_repo_path).toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)
      //opt_manager.loadAll()

      RmValidator2 validator = new RmValidator2(opt_manager)
      RmValidationReport report = validator.dovalidate(version.data, OptManager.DEFAULT_NAMESPACE)

      assert report.errors.size() == 0
   }

   void testRmIngenVersionAboriginal()
   {
      String path = PS +"opts"+ PS +"com.cabolabs.openehr_opt.namespaces.default"+ PS +"aboriginal_and_torres_strait_islander_health_check_master.opt"
      File file = new File(getClass().getResource(path).toURI())
      String xml = file.text
      def parser = new OperationalTemplateParser()
      def opt = parser.parse(xml)

      def ingen = new RmInstanceGenerator()
      def version = ingen.generateVersionFromOPT(opt, true)

      assert version != null

      // TODO: check data at paths

      // Serializing to check the contents, this could be removed from the test
      def serial = new OpenEhrJsonSerializer()
      println serial.serialize(version)

      // Validation of the composition against the OPT
      String opt_repo_path = PS + "opts"
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource(opt_repo_path).toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)
      //opt_manager.loadAll()

      RmValidator2 validator = new RmValidator2(opt_manager)
      RmValidationReport report = validator.dovalidate(version.data, OptManager.DEFAULT_NAMESPACE)

      report.errors.each {
         println it
      }

      // This OPT is not semantically valid: some container attributes require at least one object (e.g. 1..*) but
      // all their possible children are ARCHETYPE_SLOTs, which the OPT doesn't resolve. No instance created from the OPT
      // can fill a slot, so the instance violates the cardinality of those containers, whatever the generator does.
      // The OPT designer should lower the cardinality or resolve some of the slots.
      // Those containers are the only ones that should have errors.
      def invalid_containers = opt.nodes.values().flatten().collectMany { obj ->
         obj.attributes.findAll { attr ->
            attr.cardinality && attr.children &&
            attr.children.every { it.type == 'ARCHETYPE_SLOT' } &&
            !attr.cardinality.interval.lowerUnbounded && attr.cardinality.interval.lower > 0
         }
      }*.templatePath as Set

      assert invalid_containers.size() == 4 // the OPT has 4 of these containers

      assert report.errors.every { it.error.startsWith('Number of objects in container (0) violates the cardinality constraint') }
      assert report.errors*.optPath as Set == invalid_containers
   }

   void testRmIngenVersionRipple()
   {
      String path = PS +"opts"+ PS +"com.cabolabs.openehr_opt.namespaces.default"+ PS +"ripple_conformance_test_template.opt"
      File file = new File(getClass().getResource(path).toURI())
      String xml = file.text
      def parser = new OperationalTemplateParser()
      def opt = parser.parse(xml)

      def ingen = new RmInstanceGenerator()
      def version = ingen.generateVersionFromOPT(opt, true)

      assert version != null

      // TODO: check data at paths

      // Serializing to check the contents, this could be removed from the test
      def serial = new OpenEhrJsonSerializer()
      println serial.serialize(version)

      // Validation of the composition against the OPT
      String opt_repo_path = PS + "opts"
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource(opt_repo_path).toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)
      //opt_manager.loadAll()

      RmValidator2 validator = new RmValidator2(opt_manager)
      RmValidationReport report = validator.dovalidate(version.data, OptManager.DEFAULT_NAMESPACE)

      assert report.errors.size() == 0
   }

   void testRmIngenVersionAddiction()
   {
      String path = PS +"opts"+ PS +"com.cabolabs.openehr_opt.namespaces.default"+ PS +"addiction_alcohol_template.opt"
      File file = new File(getClass().getResource(path).toURI())
      String xml = file.text
      def parser = new OperationalTemplateParser()
      def opt = parser.parse(xml)

      def ingen = new RmInstanceGenerator()
      def version = ingen.generateVersionFromOPT(opt, true)

      assert version != null

      // TODO: check data at paths

      // Serializing to check the contents, this could be removed from the test
      def serial = new OpenEhrJsonSerializer()
      println serial.serialize(version)

      // Validation of the composition against the OPT
      String opt_repo_path = PS + "opts"
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource(opt_repo_path).toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)
      //opt_manager.loadAll()

      RmValidator2 validator = new RmValidator2(opt_manager)
      RmValidationReport report = validator.dovalidate(version.data, OptManager.DEFAULT_NAMESPACE)

      assert report.errors.size() == 0
   }


   void testDataValidationAdmin()
   {
      String opt_path = PS +"opts"+ PS +"com.cabolabs.openehr_opt.namespaces.default"+ PS +"data_validation_admin.opt"

      def version = generateVersionFromOPT(opt_path)

      assert version != null

      // Serializing to check the contents, this could be removed from the test
      // def serial = new OpenEhrJsonSerializer()
      // println serial.serialize(version)

      RmValidationReport report = validateLocatable(version.data)

      assert report.errors.size() == 0
   }

   void testDataValidationEvaluation()
   {
      String opt_path = PS +"opts"+ PS +"com.cabolabs.openehr_opt.namespaces.default"+ PS +"data_validation_evaluation.opt"

      def version = generateVersionFromOPT(opt_path)

      assert version != null

      // Serializing to check the contents, this could be removed from the test
      // def serial = new OpenEhrJsonSerializer()
      // println serial.serialize(version)

      RmValidationReport report = validateLocatable(version.data)

      assert report.errors.size() == 0
   }

   private Version generateVersionFromOPT(String opt_path)
   {
      File file = new File(getClass().getResource(opt_path).toURI())
      String xml = file.text
      def parser = new OperationalTemplateParser()
      def opt = parser.parse(xml)

      def ingen = new RmInstanceGenerator()
      def version = ingen.generateVersionFromOPT(opt, true)

      return version
   }

   private RmValidationReport validateLocatable(Locatable locatable)
   {
      String opt_repo_path = PS + "opts"
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource(opt_repo_path).toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)

      RmValidator2 validator = new RmValidator2(opt_manager)
      RmValidationReport report = validator.dovalidate(locatable, OptManager.DEFAULT_NAMESPACE)

      return report
   }

}