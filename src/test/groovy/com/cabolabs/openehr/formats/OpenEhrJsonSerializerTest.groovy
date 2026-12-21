package com.cabolabs.openehr.formats

import groovy.util.GroovyTestCase
import com.cabolabs.openehr.dto_1_0_2.ehr.EhrDto
import com.cabolabs.openehr.dto_1_0_2.demographic.*
import com.cabolabs.openehr.dto_1_0_2.common.change_control.ContributionDto

import com.cabolabs.openehr.rm_1_0_2.ehr.EhrStatus
import com.cabolabs.openehr.rm_1_0_2.support.identification.*
import com.cabolabs.openehr.rm_1_0_2.data_types.text.DvText
import com.cabolabs.openehr.rm_1_0_2.data_types.text.DvCodedText
import com.cabolabs.openehr.rm_1_0_2.data_types.text.CodePhrase
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.DvQuantity
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time.DvDateTime
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.representation.Element
import com.cabolabs.openehr.rm_1_0_2.data_structures.item_structure.ItemTree
import com.cabolabs.openehr.rm_1_0_2.common.generic.PartySelf
import com.cabolabs.openehr.rm_1_0_2.common.archetyped.Archetyped
import com.cabolabs.openehr.rm_1_0_2.common.archetyped.Locatable

import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.*
import com.cabolabs.openehr.rm_1_0_2.demographic.*
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time.*
import com.cabolabs.openehr.rm_1_0_2.data_types.basic.*

import com.cabolabs.openehr.rm_1_0_2.common.change_control.Contribution
import com.cabolabs.openehr.rm_1_0_2.common.change_control.OriginalVersion
import com.cabolabs.openehr.rm_1_0_2.common.generic.AuditDetails
import com.cabolabs.openehr.rm_1_0_2.common.generic.PartyIdentified

import com.cabolabs.openehr.validation.*

import com.cabolabs.openehr.opt.manager.*

import groovy.json.JsonSlurper
import com.cabolabs.openehr.opt.instance_validation.JsonInstanceValidation

class OpenEhrJsonSerializerTest extends GroovyTestCase {

   private static String PS = System.getProperty("file.separator")

   private EhrStatus spanishEhrStatus()
   {
      new EhrStatus(
         name: new DvText(
            value: 'Estado de la historia clínica'
         ),
         archetype_node_id: 'openEHR-EHR-EHR_STATUS.generic.v1',
         archetype_details: new Archetyped(
            archetype_id: new ArchetypeId(
               value: 'openEHR-EHR-EHR_STATUS.generic.v1'
            ),
            template_id: new TemplateId(
               value: 'generic.en.v1'
            ),
            rm_version: '1.0.2'
         ),
         is_queryable: true,
         is_modifiable: true,
         subject: new PartySelf(),
         other_details: new ItemTree(
            name: new DvText(
               value: 'árbol'
            ),
            archetype_node_id: 'at0001',
            items: [
               new Element(
                  name: new DvText(
                     value: 'Observación'
                  ),
                  archetype_node_id: 'at0002',
                  value: new DvText(
                     // accents, ñ, ü, ¿, a literal backslash-u sequence and a control char
                     value: 'Presión arterial: ñandú, pingüino, ¿qué? \\u00e1 \u0001'
                  )
               )
            ]
         )
      )
   }

   // compact and pretty serializations of the same instance
   private List serializeBothModes(Locatable o)
   {
      [false, true].collect { pretty -> new OpenEhrJsonSerializer(pretty).serialize(o) }
   }

   void testLocatableSerializeSpanishAccents()
   {
      serializeBothModes(spanishEhrStatus()).each { string ->

         println string

         // accents are written as UTF-8 chars, not as unicode escapes
         assert string.contains('Estado de la historia clínica')
         assert string.contains('árbol')
         assert string.contains('Observación')
         assert string.contains('Presión arterial: ñandú, pingüino, ¿qué?')
         assert !string.contains('\\u00f3')
      }
   }

   void testLocatableSerializeLiteralBackslashU()
   {
      serializeBothModes(spanishEhrStatus()).each { string ->

         // a literal backslash-u in the data keeps its escaped backslash
         assert string.contains('\\\\u00e1')
      }
   }

   void testLocatableSerializeControlChars()
   {
      serializeBothModes(spanishEhrStatus()).each { string ->

         // control chars stay escaped
         assert string.contains('\\u0001')
      }
   }

   void testLocatableSerializeRoundtrip()
   {
      def status = spanishEhrStatus()
      def slurper = new JsonSlurper()

      serializeBothModes(status).each { string ->

         // output is valid JSON and the values roundtrip
         def json_map = slurper.parseText(string)
         assert json_map.name.value == 'Estado de la historia clínica'
         assert json_map.other_details.items[0].value.value == status.other_details.items[0].value.value
      }
   }

   void testLocatableSerializeExcludesNulls()
   {
      def status = spanishEhrStatus()

      // units is written without a null check, so it reaches the encoder as null
      status.other_details.items << new Element(
         name: new DvText(
            value: 'Presión sistólica'
         ),
         archetype_node_id: 'at0003',
         value: new DvQuantity(
            magnitude: 120
         )
      )

      serializeBothModes(status).each { string ->

         assert string.contains('"magnitude"')
         assert !string.contains('"units"')
         assert !string.contains('null')
      }
   }

   void testLocatableSerializePrettyMatchesCompact()
   {
      def slurper = new JsonSlurper()
      def (compact, pretty) = serializeBothModes(spanishEhrStatus())

      assert pretty != compact
      assert slurper.parseText(pretty) == slurper.parseText(compact)
   }

   // AUDIT_DETAILS has a subtype, ATTESTATION, so the actual type must be stated where it is the declared type
   private Map auditAttributes()
   {
      [
         system_id: 'test',
         time_committed: new DvDateTime(value: '2015-01-20T19:30:22Z'),
         change_type: new DvCodedText(
            value: 'creation',
            defining_code: new CodePhrase(
               codeString: '249',
               terminologyId: new TerminologyId(value: 'openehr')
            )
         ),
         committer: new PartyIdentified(name: 'Dr. House')
      ]
   }

   private AuditDetails auditDetails()
   {
      new AuditDetails(auditAttributes())
   }

   private com.cabolabs.openehr.rm_1_0_2.common.generic.Attestation attestation()
   {
      new com.cabolabs.openehr.rm_1_0_2.common.generic.Attestation(auditAttributes() + [
         proof: 'abc123',
         items: [new com.cabolabs.openehr.rm_1_0_2.data_types.uri.DvEhrUri(value: 'ehr://123/456')] as Set,
         reason: new DvText(value: 'signed'),
         is_pending: false
      ])
   }

   private void assertAttestation(Map json)
   {
      assert json._type == 'ATTESTATION'
      assert json.system_id == 'test'
      assert json.proof == 'abc123'
      assert json.items*.value == ['ehr://123/456']
      assert json.reason == [_type: 'DV_TEXT', value: 'signed']
      assert json.is_pending == false
   }

   private Map serializedVersion(AuditDetails audit)
   {
      def version = new OriginalVersion(
         uid: new ObjectVersionId(value: '9624982a-9f42-41a5-9318-ae13d5f5031f::5530f100-71c2-43f4-a5f8-34735f94581c::1'),
         contribution: new ObjectRef(
            namespace: 'ehr',
            type: 'CONTRIBUTION',
            id: new HierObjectId(value: '7d44b88c-4199-4bad-97dc-d78268e01398')
         ),
         commit_audit: audit,
         lifecycle_state: auditAttributes().change_type,
         data: spanishEhrStatus()
      )
      new JsonSlurper().parseText(new OpenEhrJsonSerializer().serialize(version))
   }

   private Map serializedContribution(AuditDetails audit)
   {
      def c = new Contribution(
         uid: new HierObjectId(value: '7d44b88c-4199-4bad-97dc-d78268e01398'),
         versions: [
            new ObjectRef(
               namespace: 'ehr',
               type: 'ORIGINAL_VERSION',
               id: new HierObjectId(value: '9624982a-9f42-41a5-9318-ae13d5f5031f')
            )
         ],
         audit: audit
      )
      new JsonSlurper().parseText(new OpenEhrJsonSerializer().serialize(c))
   }

   void testCommitAuditSerializesAuditDetailsType()
   {
      assert serializedVersion(auditDetails()).commit_audit._type == 'AUDIT_DETAILS'
   }

   void testCommitAuditSerializesAttestation()
   {
      assertAttestation(serializedVersion(attestation()).commit_audit)
   }

   void testContributionAuditSerializesAuditDetailsType()
   {
      assert serializedContribution(auditDetails()).audit._type == 'AUDIT_DETAILS'
   }

   void testContributionAuditSerializesAttestation()
   {
      assertAttestation(serializedContribution(attestation()).audit)
   }

   void testContributionDtoAuditSerializesType()
   {
      [(auditDetails()): 'AUDIT_DETAILS', (attestation()): 'ATTESTATION'].each { audit, type ->
         def dto = new ContributionDto(
            uid: new HierObjectId(value: '7d44b88c-4199-4bad-97dc-d78268e01398'),
            versions: [],
            audit: audit
         )
         def json = new JsonSlurper().parseText(new OpenEhrJsonSerializer().serialize(dto))
         assert json.audit._type == type
      }
   }

   void testContributionSerialize()
   {
      def c = new Contribution(
         uid: new HierObjectId(value: '7d44b88c-4199-4bad-97dc-d78268e01398'),
         versions: [
            new ObjectRef(
               type: 'ORIGINAL_VERSION',
               namespace: 'local',
               id: new ObjectVersionId(value: '9624982a-9f42-41a5-9318-ae13d5f5031f::5530f100-71c2-43f4-a5f8-34735f94581c::1')
            )
         ] as HashSet,
         audit: new AuditDetails(
            system_id: 'test',
            time_committed: new DvDateTime(value: '2015-01-20T19:30:22.765+01:00'),
            committer: new PartyIdentified(
               external_ref: new PartyRef(
                  type: 'PERSON',
                  namespace: 'com.cabolabs.ehr',
                  id: new HierObjectId(value: 'f27e75f0-39cf-4101-a430-936c293d73f5')
               ),
               name: 'Charles Atlas'
            ),
            change_type: new DvCodedText(
               value: 'creation',
               defining_code: new CodePhrase(
                  terminologyId: new TerminologyId(value: 'openehr'),
                  codeString: '249'
               )
            )
         )
      )

      def serializer = new OpenEhrJsonSerializer()
      def string = serializer.serialize(c)
      println string

      def slurper = new JsonSlurper()
      def json_map = slurper.parseText(string)

      // Contribution validates against rm schema
      // ContributionDto validates against api schema
      def validator = new JsonInstanceValidation('rm', '1.0.2')
      def errors = validator.validate(json_map)

      assert !errors
   }

   void testOriginalVersionSerializeOtherInputVersionUids()
   {
      def serializer = new OpenEhrJsonSerializer()
      def slurper = new JsonSlurper()

      def baseVersion = [
         uid: new ObjectVersionId(value: '9624982a-9f42-41a5-9318-ae13d5f5031f::5530f100-71c2-43f4-a5f8-34735f94581c::1'),
         contribution: new ObjectRef(
            type: 'CONTRIBUTION',
            namespace: 'local',
            id: new HierObjectId(value: '7d44b88c-4199-4bad-97dc-d78268e01398')
         ),
         commit_audit: new AuditDetails(
            system_id: 'test',
            time_committed: new DvDateTime(value: '2015-01-20T19:30:22.765+01:00'),
            committer: new PartyIdentified(
               external_ref: new PartyRef(
                  type: 'PERSON',
                  namespace: 'com.cabolabs.ehr',
                  id: new HierObjectId(value: 'f27e75f0-39cf-4101-a430-936c293d73f5')
               ),
               name: 'Charles Atlas'
            ),
            change_type: new DvCodedText(
               value: 'creation',
               defining_code: new CodePhrase(
                  terminologyId: new TerminologyId(value: 'openehr'),
                  codeString: '249'
               )
            )
         ),
         lifecycle_state: new DvCodedText(
            value: 'complete',
            defining_code: new CodePhrase(
               terminologyId: new TerminologyId(value: 'openehr'),
               codeString: '532'
            )
         )
      ]

      def originalVersionWithNull = new OriginalVersion(baseVersion + [
         other_input_version_uids: null
      ])
      def serializedWithNull = serializer.serialize(originalVersionWithNull)
      println "OriginalVersion serialized (other_input_version_uids=null): ${serializedWithNull}"
      def jsonWithNull = slurper.parseText(serializedWithNull)
      assert !jsonWithNull.containsKey('other_input_version_uids')

      def originalVersionWithEmpty = new OriginalVersion(baseVersion + [
         other_input_version_uids: [] as Set
      ])
      def serializedWithEmpty = serializer.serialize(originalVersionWithEmpty)
      println "OriginalVersion serialized (other_input_version_uids=[]): ${serializedWithEmpty}"
      def jsonWithEmpty = slurper.parseText(serializedWithEmpty)
      assert !jsonWithEmpty.containsKey('other_input_version_uids')

      def expectedOtherInputVersionUids = [
         '11111111-2222-3333-4444-555555555555::local-system::2',
         'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee::local-system::7'
      ] as Set
      def originalVersionWithValues = new OriginalVersion(baseVersion + [
         other_input_version_uids: expectedOtherInputVersionUids.collect {
            new ObjectVersionId(value: it)
         } as Set
      ])
      def serializedWithValues = serializer.serialize(originalVersionWithValues)
      println "OriginalVersion serialized (other_input_version_uids with values): ${serializedWithValues}"
      def jsonWithValues = slurper.parseText(serializedWithValues)

      assert jsonWithValues.other_input_version_uids
      assert jsonWithValues.other_input_version_uids.size() == 2
      assert jsonWithValues.other_input_version_uids.collect { it.value } as Set == expectedOtherInputVersionUids
   }

   void testContributionDtoSerialize()
   {
      String path = PS +"canonical_json"+ PS +"contribution_dto_test_all_datatypes_en.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text

      def parser = new OpenEhrJsonParserQuick()
      ContributionDto c = parser.parseContributionDto(json)

      def serializer = new OpenEhrJsonSerializer()
      def string = serializer.serialize(c)

      def slurper = new JsonSlurper()
      def json_map = slurper.parseText(string)

      def validator = new JsonInstanceValidation('api', '1.0.2')
      def errors = validator.validate(json_map)

      assert !errors
   }

   void testEhrDtoSerialize()
   {
      def dto_ehr = new EhrDto(
         ehr_id: new HierObjectId(value: '7d44b88c-4199-4bad-97dc-d78268e01398'),
         system_id: new HierObjectId(value: '9624982A-9F42-41A5-9318-AE13D5F5031F'),
         time_created: new DvDateTime(value: '2015-01-20T19:30:22.765+01:00'),
         ehr_status: new EhrStatus(
            name: new DvText(
               value: 'status'
            ),
            archetype_node_id: 'openEHR-EHR-EHR_STATUS.generic.v1',
            archetype_details: new Archetyped(
               archetype_id: new ArchetypeId(
                  value: 'openEHR-EHR-EHR_STATUS.generic.v1'
               ),
               template_id: new TemplateId(
                  value: 'generic.en.v1'
               ),
               rm_version: '1.0.2'
            ),
            is_queryable: true,
            is_modifiable: true,
            subject: new PartySelf(
               external_ref: new PartyRef(
                  type: 'PERSON',
                  namespace: 'com.cabolabs.ehr',
                  id: new HierObjectId(
                     value: 'f27e75f0-39cf-4101-a430-936c293d73f5'
                  )
               )
            ),
            other_details: new ItemTree(
               name: new DvText(
                  value: 'tree'
               ),
               archetype_node_id: 'at0001',
               items: [
                  new Element(
                     name: new DvText(
                        value: 'element'
                     ),
                     archetype_node_id: 'at0002',
                     value: new DvQuantity(
                        magnitude: 123,
                        units: 'cm'
                     )
                  )
               ]
            )
         )
      )

      def serializer = new OpenEhrJsonSerializer()
      def ehr_string = serializer.serialize(dto_ehr)

      def slurper = new JsonSlurper()
      def json_map = slurper.parseText(ehr_string)

      def validator = new JsonInstanceValidation('api', '1.0.2')
      def errors = validator.validate(json_map)

      assert !errors
   }

   void testPartyRelationshipDto()
   {
      def rel = new PartyRelationshipDto(
         name: new DvText(
            value: 'relationship'
         ),
         archetype_node_id: 'openEHR-DEMOGRAPHIC-PARTY_RELATIONSHIP.test.v1',
         archetype_details: new Archetyped(
            archetype_id: new ArchetypeId(
               value: 'openEHR-DEMOGRAPHIC-PARTY_RELATIONSHIP.test.v1'
            ),
            template_id: new TemplateId(
               value: 'test_rel'
            ),
            rm_version: '1.0.2'
         ),
         details: new ItemTree(
            name: new DvText(
               value: 'tree'
            ),
            archetype_node_id: 'at0001', // << FIXME: change structure to comply with archetype
            items: [
               new Element(
                  name: new DvText(
                     value: 'identifier'
                  ),
                  archetype_node_id: 'at0002',
                  value: new DvIdentifier(
                     id: 'A123',
                     issuer: 'Hospital X',
                     type: 'test1',
                     assigner: 'Hospital X'
                  )
               )
            ]
         ),
         time_validity: new DvInterval(
            lower: new DvDate(
               value: '2020-01-01'
            ),
            lower_included: true,
            lower_unbounded: false,
            upper_included: false,
            upper_unbounded: true
         ),
         source: new PersonDto( // The RoleDto has the ActorDto directly, not a REF
            name: new DvText(
               value: 'generic person'
            ),
            uid: new HierObjectId(
               value: '40329c20-39a8-4c10-8282-6d9b66c37999' // this should be a version object id
            ),
            archetype_node_id: 'openEHR-DEMOGRAPHIC-PERSON.generic_person.v1',
            archetype_details: new Archetyped(
               archetype_id: new ArchetypeId(
                  value: 'openEHR-DEMOGRAPHIC-PERSON.generic_person.v1'
               ),
               template_id: new TemplateId(
                  value: 'generic_person'
               ),
               rm_version: '1.0.2'
            ),
            //
            // Won't have roles because it's contained in the role, though we could add some to check how the serialization behaves
            //
            languages: [
               new DvText("es")
            ],
            details: new ItemTree(
               name: new DvText(
                  value: 'tree'
               ),
               archetype_node_id: 'at0001', // << FIXME: change structure to comply with archetype
               items: [
                  new Element(
                     name: new DvText(
                        value: 'identifier'
                     ),
                     archetype_node_id: 'at0002',
                     value: new DvIdentifier(
                        id: 'PERSON1234',
                        issuer: 'Hospital X',
                        type: 'PERSON_ID'
                     )
                  )
               ]
            ),
            identities: [
               new PartyIdentity(
                  archetype_node_id: 'at0003',
                  name: new DvText(
                     value: 'Name'
                  ),
                  details: new ItemTree(
                     name: new DvText(
                        value: 'tree'
                     ),
                     archetype_node_id: 'at0004', // << FIXME: change structure to comply with archetype
                     items: [
                        new Element(
                           name: new DvText(
                              value: 'Full name'
                           ),
                           archetype_node_id: 'at0005',
                           value: new DvText("Pablo Pazos")
                        )
                     ]
                  )
               )
            ]
         ),
         target: new PersonDto( // The RoleDto has the ActorDto directly, not a REF
            name: new DvText(
               value: 'generic person'
            ),
            uid: new HierObjectId(
               value: '40329c20-39a8-4c10-8282-6d9b66c37444' // this should be a version object id
            ),
            archetype_node_id: 'openEHR-DEMOGRAPHIC-PERSON.generic_person.v1',
            archetype_details: new Archetyped(
               archetype_id: new ArchetypeId(
                  value: 'openEHR-DEMOGRAPHIC-PERSON.generic_person.v1'
               ),
               template_id: new TemplateId(
                  value: 'generic_person'
               ),
               rm_version: '1.0.2'
            ),
            //
            // Won't have roles because it's contained in the role, though we could add some to check how the serialization behaves
            //
            languages: [
               new DvText("es")
            ],
            details: new ItemTree(
               name: new DvText(
                  value: 'tree'
               ),
               archetype_node_id: 'at0001', // << FIXME: change structure to comply with archetype
               items: [
                  new Element(
                     name: new DvText(
                        value: 'identifier'
                     ),
                     archetype_node_id: 'at0002',
                     value: new DvIdentifier(
                        id: 'PERSON1234',
                        issuer: 'Hospital X',
                        type: 'PERSON_ID'
                     )
                  )
               ]
            ),
            identities: [
               new PartyIdentity(
                  archetype_node_id: 'at0003',
                  name: new DvText(
                     value: 'Name'
                  ),
                  details: new ItemTree(
                     name: new DvText(
                        value: 'tree'
                     ),
                     archetype_node_id: 'at0004', // << FIXME: change structure to comply with archetype
                     items: [
                        new Element(
                           name: new DvText(
                              value: 'Full name'
                           ),
                           archetype_node_id: 'at0005',
                           value: new DvText("Esther Kuriaky")
                        )
                     ]
                  )
               )
            ]
         )
      )

      // The DTO is used to serialize a relationship with the referenced parties resolved (resolveRefs=true),
      // it is not received by the API: source and target are PARTY_REF there, so the DTO is not parsed back.
      def serializer = new OpenEhrJsonSerializer()
      def string = serializer.serialize(rel)

      def json = new groovy.json.JsonSlurper().parseText(string)

      assert json._type == 'PARTY_RELATIONSHIP'
      assert json.source._type == 'PERSON'
      assert json.source.uid.value == rel.source.uid.value
      assert json.target._type == 'PERSON'
      assert json.target.uid.value == rel.target.uid.value

      // the DTO can be converted to the RM class, which has the refs
      def rmRel = rel.toPartyRelationship()
      assert rmRel.source instanceof PartyRef
      assert rmRel.target instanceof PartyRef

      // uid in the DTO is equals to the id in the REF
      assert rel.source.uid.value == rmRel.source.id.value
      assert rel.target.uid.value == rmRel.target.id.value

      // and the RM class is what the API receives and parses: refs at source and target
      def parsed = new OpenEhrJsonParserQuick(false).parseJson(serializer.serialize(rmRel))
      assert parsed instanceof PartyRelationship
      assert parsed.source.id.value == rmRel.source.id.value
      assert parsed.target.id.value == rmRel.target.id.value
   }

   void testRoleSerialization()
   {
      def role = new Role(
         name: new DvText(
            value: 'generic role'
         ),
         uid: new HierObjectId(
            value: '40329c20-39a8-4c10-8282-6d9b66c372fd'
         ),
         archetype_node_id: 'openEHR-DEMOGRAPHIC-ROLE.generic_role_with_capabilities.v1',
         archetype_details: new Archetyped(
            archetype_id: new ArchetypeId(
               value: 'openEHR-DEMOGRAPHIC-ROLE.generic_role_with_capabilities.v1'
            ),
            template_id: new TemplateId(
               value: 'generic_role_complete'
            ),
            rm_version: '1.0.2'
         ),
         time_validity: new DvInterval(
            lower: new DvDate(
               value: '2020-01-01'
            ),
            lower_included: true,
            lower_unbounded: false,
            upper_included: false,
            upper_unbounded: true
         ),
         performer: new PartyRef(
            namespace: 'demographic',
            type: 'PERSON',
            id: new HierObjectId(
               value: '0884624d-a748-4510-a342-c93f98afd853'
            )
         ),
         details: new ItemTree(
            name: new DvText(
               value: 'tree'
            ),
            archetype_node_id: 'at0001', // << FIXME: change structure to comply with archetype
            items: [
               new Element(
                  name: new DvText(
                     value: 'identifier'
                  ),
                  archetype_node_id: 'at0002',
                  value: new DvIdentifier(
                     id: 'A123',
                     issuer: 'Hospital X',
                     type: 'test1',
                     assigner: 'Hospital X'
                  )
               )
            ]
         ),
         identities: [
            new PartyIdentity(
               name: new DvText(
                  value: 'identity'
               ),
               archetype_node_id: 'at0004',
               details: new ItemTree(
                  name: new DvText(
                     value: 'tree'
                  ),
                  archetype_node_id: 'at0005', // << change structure to comply with archetype
                  items: [
                     new Element(
                        name: new DvText(
                           value: 'name'
                        ),
                        archetype_node_id: 'at0006',
                        value: new DvText(
                           value: 'patient'
                        )
                     )
                  ]
               )
            )
         ],
         capabilities: [
            new Capability(
               name: new DvText(
                  value: 'capability'
               ),
               archetype_node_id: 'at0008',
               time_validity: new DvInterval(
                  lower: new DvDate(
                     value: '2020-01-01'
                  ),
                  lower_included: true,
                  lower_unbounded: false,
                  upper_included: false,
                  upper_unbounded: true
               ),
               credentials: new ItemTree(
                  name: new DvText(
                     value: 'tree'
                  ),
                  archetype_node_id: 'at0009',
                  items: [
                     new Element(
                        name: new DvText(
                           value: 'capability name'
                        ),
                        archetype_node_id: 'at0010',
                        value: new DvText(
                           value: "doctor"
                        )
                     )
                  ]
               )
            )
         ]
      )

      def serializer = new OpenEhrJsonSerializer()
      def string = serializer.serialize(role)
      println string

      def slurper = new JsonSlurper()
      def json_map = slurper.parseText(string)

      def validator = new JsonInstanceValidation('rm', '1.0.2')
      def errors = validator.validate(json_map)

      println errors

      assert !errors

      def parser = new OpenEhrJsonParserQuick(true) // true validates against JSON Schema
      // parser.setSchemaFlavorAPI()
      def role_out = parser.parseJson(string)


      // SETUP OPT REPO
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource("/opts").toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)


      // SETUP RM VALIDATOR (EHR_STATUS only)
      RmValidator2 rm_validator = new RmValidator2(opt_manager)
      RmValidationReport report = rm_validator.dovalidate(role_out, 'com.cabolabs.openehr_opt.namespaces.default')

      assert !report.errors
   }

   void testRoleDtoSerialization()
   {
      def role = new RoleDto(
         name: new DvText(
            value: 'generic role'
         ),
         uid: new ObjectVersionId(
            value: '40329c20-39a8-4c10-8282-6d9b66c372fd::ATOMIK::1'
         ),
         archetype_node_id: 'openEHR-DEMOGRAPHIC-ROLE.generic_role_with_capabilities.v1',
         archetype_details: new Archetyped(
            archetype_id: new ArchetypeId(
               value: 'openEHR-DEMOGRAPHIC-ROLE.generic_role_with_capabilities.v1'
            ),
            template_id: new TemplateId(
               value: 'generic_role_complete'
            ),
            rm_version: '1.0.2'
         ),
         time_validity: new DvInterval(
            lower: new DvDate(
               value: '2020-01-01'
            ),
            lower_included: true,
            lower_unbounded: false,
            upper_included: false,
            upper_unbounded: true
         ),
         performer: new PartyRef(
            namespace: 'DEMOGRAPHIC',
            type: 'PERSON',
            id: new ObjectVersionId(
               value: '40329c20-39a8-4c10-8282-6d9b66c37999::ATOMIK::1'
            )
         ),
         details: new ItemTree(
            name: new DvText(
               value: 'tree'
            ),
            archetype_node_id: 'at0001', // << FIXME: change structure to comply with archetype
            items: [
               new Element(
                  name: new DvText(
                     value: 'identifier'
                  ),
                  archetype_node_id: 'at0002',
                  value: new DvIdentifier(
                     id: 'ROLE123',
                     issuer: 'Hospital X',
                     type: 'test1',
                     assigner: 'Hospital X'
                  )
               )
            ]
         ),
         identities: [
            new PartyIdentity(
               name: new DvText(
                  value: 'identity'
               ),
               archetype_node_id: 'at0004',
               details: new ItemTree(
                  name: new DvText(
                     value: 'tree'
                  ),
                  archetype_node_id: 'at0005', // << change structure to comply with archetype
                  items: [
                     new Element(
                        name: new DvText(
                           value: 'name'
                        ),
                        archetype_node_id: 'at0006',
                        value: new DvText(
                           value: 'patient'
                        )
                     )
                  ]
               )
            )
         ],
         capabilities: [
            new Capability(
               name: new DvText(
                  value: 'capability'
               ),
               archetype_node_id: 'at0008',
               time_validity: new DvInterval(
                  lower: new DvDate(
                     value: '2020-01-01'
                  ),
                  lower_included: true,
                  lower_unbounded: false,
                  upper_included: false,
                  upper_unbounded: true
               ),
               credentials: new ItemTree(
                  name: new DvText(
                     value: 'tree'
                  ),
                  archetype_node_id: 'at0009',
                  items: [
                     new Element(
                        name: new DvText(
                           value: 'capability name'
                        ),
                        archetype_node_id: 'at0010',
                        value: new DvText(
                           value: "doctor"
                        )
                     )
                  ]
               )
            )
         ]
      )

      def serializer = new OpenEhrJsonSerializer()
      def string = serializer.serialize(role)
      println string

      def slurper = new JsonSlurper()
      def json_map = slurper.parseText(string)

      def validator = new JsonInstanceValidation('api', '1.0.2')
      def errors = validator.validate(json_map)

      println errors

      assert !errors

      def parser = new OpenEhrJsonParserQuick(true) // true validates against JSON Schema
      parser.setSchemaFlavorAPI()
      def role_out = parser.parseJson(string)


      // SETUP OPT REPO
      OptRepository repo = new OptRepositoryFSImpl(getClass().getResource("/opts").toURI())
      OptManager opt_manager = OptManager.getInstance()
      opt_manager.init(repo)


      // SETUP RM VALIDATOR (EHR_STATUS only)
      RmValidator2 rm_validator = new RmValidator2(opt_manager)
      RmValidationReport report = rm_validator.dovalidate(role_out, 'com.cabolabs.openehr_opt.namespaces.default')

      assert !report.errors
   }

   /*
   new PersonDto( // The RoleDto has the ActorDto directly, not a REF
      name: new DvText(
         value: 'generic person'
      ),
      uid: new HierObjectId(
         value: '40329c20-39a8-4c10-8282-6d9b66c37999' // this should be a version object id
      ),
      archetype_node_id: 'openEHR-DEMOGRAPHIC-PERSON.generic_person.v1',
      archetype_details: new Archetyped(
         archetype_id: new ArchetypeId(
            value: 'openEHR-DEMOGRAPHIC-PERSON.generic_person.v1'
         ),
         template_id: new TemplateId(
            value: 'generic_person'
         ),
         rm_version: '1.0.2'
      ),
      //
      // Won't have roles because it's contained in the role, though we could add some to check how the serialization behaves
      //
      languages: [
         new DvText("es")
      ],
      details: new ItemTree(
         name: new DvText(
            value: 'tree'
         ),
         archetype_node_id: 'at0001', // << FIXME: change structure to comply with archetype
         items: [
            new Element(
               name: new DvText(
                  value: 'identifier'
               ),
               archetype_node_id: 'at0002',
               value: new DvIdentifier(
                  id: 'PERSON1234',
                  issuer: 'Hospital X',
                  type: 'PERSON_ID'
               )
            )
         ]
      ),
      identities: [
         new PartyIdentity(
            archetype_node_id: 'at0003',
            name: new DvText(
               value: 'Name'
            ),
            details: new ItemTree(
               name: new DvText(
                  value: 'tree'
               ),
               archetype_node_id: 'at0004', // << FIXME: change structure to comply with archetype
               items: [
                  new Element(
                     name: new DvText(
                        value: 'Full name'
                     ),
                     archetype_node_id: 'at0005',
                     value: new DvText("Pablo Pazos")
                  )
               ]
            )
         )
      ]
   )
   */
}
