package com.cabolabs.openehr.formats

import groovy.util.GroovyTestCase
import com.cabolabs.openehr.dto_1_0_2.common.change_control.ContributionDto
import com.cabolabs.openehr.dto_1_0_2.demographic.RoleDto
import com.cabolabs.openehr.rm_1_0_2.common.change_control.Contribution
import com.cabolabs.openehr.rm_1_0_2.composition.Composition
import com.cabolabs.openehr.rm_1_0_2.composition.content.navigation.Section
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.ItemList
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.ItemTable
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.ItemTree
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.representation.Cluster
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.representation.Element
import com.cabolabs.openehr.rm_1_0_2.data_types.text.DvText
import com.cabolabs.openehr.rm_1_0_2.demographic.Contact
import com.cabolabs.openehr.rm_1_0_2.demographic.Role

/**
 * Optional list attributes are not written when they are empty or null, the RM JSON Schema has minItems 1 for most of
 * them (#238). Mandatory lists (CLUSTER.items, CONTRIBUTION.versions) are always written, even if empty, so schema
 * validation reports the invalid data.
 */
class OpenEhrJsonSerializerEmptyListsTest extends GroovyTestCase {

   private static String PS = System.getProperty("file.separator")

   private String resource(String path)
   {
      return new File(getClass().getResource(PS +"canonical_json"+ PS + path).toURI()).text
   }

   private Map toMap(Object o)
   {
      return new OpenEhrJsonSerializer().toMap(o)
   }

   private DvText text(String value)
   {
      return new DvText(value: value)
   }

   private Element element()
   {
      return new Element(name: text('element'), archetype_node_id: 'at0002', value: text('value'))
   }

   // ---- COMPOSITION.content ----

   void testCompositionContent()
   {
      Composition c = (Composition)new OpenEhrJsonParser().parseJson(resource('referral.json'))
      assert c.content

      assert toMap(c).content.size() == c.content.size() // positive

      c.content = []
      assert !toMap(c).containsKey('content')

      c.content = null
      assert !toMap(c).containsKey('content')
   }

   // ---- SECTION.items ----

   void testSectionItems()
   {
      def s = new Section(name: text('section'), archetype_node_id: 'openEHR-EHR-SECTION.adhoc.v1')

      assert !toMap(s).containsKey('items') // null

      s.items = []
      assert !toMap(s).containsKey('items')

      s.items = [new Section(name: text('inner'), archetype_node_id: 'openEHR-EHR-SECTION.adhoc.v1')]
      def out = toMap(s)
      assert out.items.size() == 1
      assert out.items[0]._type == 'SECTION'
      assert !out.items[0].containsKey('items') // the empty inner section has no items either
   }

   // ---- ITEM_TREE.items, ITEM_LIST.items, ITEM_TABLE.rows ----

   void testItemTreeItems()
   {
      def t = new ItemTree(name: text('tree'), archetype_node_id: 'at0001')
      assert !toMap(t).containsKey('items')

      t.items = []
      assert !toMap(t).containsKey('items')

      t.items = [element()]
      assert toMap(t).items.size() == 1
   }

   void testItemListItems()
   {
      def l = new ItemList(name: text('list'), archetype_node_id: 'at0001')
      assert !toMap(l).containsKey('items')

      l.items = []
      assert !toMap(l).containsKey('items')

      l.items = [element(), element()]
      assert toMap(l).items.size() == 2
   }

   void testItemTableRows()
   {
      def t = new ItemTable(name: text('table'), archetype_node_id: 'at0001')
      assert !toMap(t).containsKey('rows')

      t.rows = []
      assert !toMap(t).containsKey('rows')

      t.rows = [new Cluster(name: text('row'), archetype_node_id: 'at0003', items: [element()])]
      assert toMap(t).rows.size() == 1
   }

   // ---- HISTORY.events ----

   void testHistoryEvents()
   {
      Composition c = (Composition)new OpenEhrJsonParser().parseJson(resource('minimal_observation.en.v1_instance_7696347.json'))
      def history = c.content[0].data
      assert history.events

      assert toMap(c).content[0].data.events.size() == history.events.size()

      history.events = []
      assert !toMap(c).content[0].data.containsKey('events')

      history.events = null
      assert !toMap(c).content[0].data.containsKey('events')
   }

   // ---- ROLE.capabilities, RM and API (DTO) ----

   void testRoleCapabilities()
   {
      Role r = (Role)new OpenEhrJsonParser().parseJson(resource('demographic'+ PS +'generic_role_complete.json'))
      assert r.capabilities

      // NOTE: the parser doesn't read CAPABILITY.credentials, which the serializer needs
      r.capabilities.each { it.credentials = new ItemTree(name: text('tree'), archetype_node_id: 'at0009', items: [element()]) }

      assert toMap(r).capabilities.size() == r.capabilities.size()

      r.capabilities = []
      assert !toMap(r).containsKey('capabilities')

      r.capabilities = null
      assert !toMap(r).containsKey('capabilities')
   }

   void testRoleDtoCapabilities()
   {
      def r = new RoleDto(name: text('role'), archetype_node_id: 'openEHR-DEMOGRAPHIC-ROLE.generic_role.v1')
      assert !toMap(r).containsKey('capabilities')

      r.capabilities = []
      assert !toMap(r).containsKey('capabilities')
   }

   // ---- CONTACT.addresses ----

   void testContactAddresses()
   {
      def c = new Contact(name: text('contact'), archetype_node_id: 'at0001')
      assert !toMap(c).containsKey('addresses')

      c.addresses = []
      assert !toMap(c).containsKey('addresses')
   }

   // ---- mandatory lists are always written ----

   void testClusterItemsAlwaysWritten()
   {
      def c = new Cluster(name: text('cluster'), archetype_node_id: 'at0001', items: [])
      assert toMap(c).items == []

      c.items = [element()]
      assert toMap(c).items.size() == 1
   }

   void testContributionVersionsAlwaysWritten()
   {
      // API contribution, with the versions inside
      ContributionDto dto = new OpenEhrJsonParser().parseContributionDto(resource('contribution_lab_results_w_attestation.json'))
      assert dto.versions

      assert new OpenEhrJsonSerializer().toMap(dto).versions.size() == dto.versions.size()

      dto.versions = []
      assert new OpenEhrJsonSerializer().toMap(dto).versions == []

      // RM contribution, with references to the versions
      def c = new Contribution(uid: dto.uid, audit: dto.audit, versions: [])
      assert new OpenEhrJsonSerializer().toMap(c).versions == []
   }

   // ---- the JSON string has no empty arrays for optional lists ----

   void testSerializedString()
   {
      Composition c = (Composition)new OpenEhrJsonParser().parseJson(resource('referral.json'))
      c.content = []

      String json = new OpenEhrJsonSerializer().serialize(c)
      assert !json.contains('"content"')
   }
}
