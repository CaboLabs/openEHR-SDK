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

      assert report.errors.size() == 0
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


   // Issue #239: generate_FOLDER used opt.definition.attributes instead of the attributes of the folder being generated,
   // so each subfolder found the folders of the root again and the generation never ended (StackOverflowError).
   void testRmIngenNestedFolders()
   {
      File file = new File(getClass().getResource(PS + "nested_folder.opt").toURI())
      def opt = new OperationalTemplateParser().parse(file.text)

      def folder = new RmInstanceGenerator().generateFolderFromOPT(opt)

      assert folder.name.value == 'nested folders'

      // root > subfolder > sub-subfolder, and the sub-subfolder has no subfolders: the template doesn't constrain them
      assert folder.folders.size() == 1
      def subfolder = folder.folders[0]
      assert subfolder.name.value == 'subfolder'
      assert subfolder.archetype_node_id == 'at0001'

      assert subfolder.folders.size() == 1
      def subsubfolder = subfolder.folders[0]
      assert subsubfolder.name.value == 'sub-subfolder'
      assert subsubfolder.archetype_node_id == 'at0002'

      assert !subsubfolder.folders
   }

   // Subfolders that are archetype roots keep their own archetype id (equal to the parent's or not) as archetype_node_id
   // and archetype_details, nodes inside an archetype have an at-code and no archetype_details.
   void testRmIngenNestedFoldersArchetypeRoots()
   {
      File file = new File(getClass().getResource(PS + "nested_folder_archetype_roots.opt").toURI())
      def opt = new OperationalTemplateParser().parse(file.text)

      def folder = new RmInstanceGenerator().generateFolderFromOPT(opt)

      assert folder.archetype_node_id == 'openEHR-EHR-FOLDER.generic.v1'
      assert folder.archetype_details.archetype_id.value == 'openEHR-EHR-FOLDER.generic.v1'

      // subfolder is the root of another archetype
      assert folder.folders.size() == 1
      def subfolder = folder.folders[0]
      assert subfolder.name.value == 'subfolder'
      assert subfolder.archetype_node_id == 'openEHR-EHR-FOLDER.sub.v1'
      assert subfolder.archetype_details.archetype_id.value == 'openEHR-EHR-FOLDER.sub.v1'
      assert subfolder.archetype_details.template_id.value == 'nested_folder'

      // sub-subfolder is a node inside the sub archetype: at-code and no archetype_details (not an empty archetype_id)
      assert subfolder.folders.size() == 1
      def subsubfolder = subfolder.folders[0]
      assert subsubfolder.name.value == 'sub-subfolder'
      assert subsubfolder.archetype_node_id == 'at0001'
      assert subsubfolder.archetype_details == null
   }

   // Nodes inside the archetype of the root folder have no archetype_details either
   void testRmIngenNestedFoldersNodesHaveNoArchetypeDetails()
   {
      File file = new File(getClass().getResource(PS + "nested_folder.opt").toURI())
      def opt = new OperationalTemplateParser().parse(file.text)

      def folder = new RmInstanceGenerator().generateFolderFromOPT(opt)

      assert folder.archetype_details.archetype_id.value == 'openEHR-EHR-FOLDER.generic.v1'
      assert folder.folders[0].archetype_details == null
      assert folder.folders[0].folders[0].archetype_details == null
   }
}
