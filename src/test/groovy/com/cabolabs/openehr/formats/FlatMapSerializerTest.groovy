package com.cabolabs.openehr.formats

import groovy.util.GroovyTestCase
import com.cabolabs.openehr.formats.OpenEhrJsonSerializer

import com.cabolabs.openehr.rm_1_0_2.composition.Composition

import groovy.json.*

import com.cedarsoftware.util.io.JsonWriter

import com.cabolabs.openehr.comms.protobuf.OpenEhrProtobufMessage
import java.io.FileOutputStream

import com.google.protobuf.Value

class FlatMapSerializerTest extends GroovyTestCase {

   private static String PS = System.getProperty("file.separator")

   void testFlatMap()
   {
      String path = PS +"canonical_json"+ PS +"lab_results_simplified.json"
      File file = new File(getClass().getResource(path).toURI())
      String json = file.text
      def parser = new OpenEhrJsonParser()
      Composition c = (Composition)parser.parseJson(json)

      // 0. transform openehr_rm_object to openehr_flat_map

      def flat = new FlatMapSerializer()
      flat.serialize(c)

      // 1. transform openehr_flat_map to openehr_protobuf_message

      //println flat.getSerializedString('json', true)

      def msg_map = [:]
      flat.getSerializedMap().each { k, v ->
         //println k
         switch (v)
         {
            case {it instanceof Number}:
               msg_map[k] = Value.newBuilder().setNumberValue(v).build()
            break
            case {it instanceof String}:
               msg_map[k] = Value.newBuilder().setStringValue(v).build()
            break
            case {it instanceof Boolean}:
               msg_map[k] = Value.newBuilder().setBoolValue(v).build()
            break
            default:
               println "can't map ${v} ${v.getClass()}"
         }
      }

      OpenEhrProtobufMessage msg = OpenEhrProtobufMessage.newBuilder()
         .putAllFields(msg_map)
         .build()

      try
      {
         //FileOutputStream output = new FileOutputStream('proto.out')
         //msg.writeTo(output)
         //output.close()

         // 2. transform openehr_protobuf_message to byte[]

         // encoded message in stream
         java.io.ByteArrayOutputStream out = new ByteArrayOutputStream()
         msg.writeTo(out)

         // 3. transform byte[] to openehr_protobuf_message

         // decode
         java.io.ByteArrayInputStream instrm = new ByteArrayInputStream(out.toByteArray())
         byte[] encoded = instrm.getBytes()

         OpenEhrProtobufMessage inmsg = OpenEhrProtobufMessage.parseFrom(encoded)

         assert inmsg.getFieldsCount() == flat.getSerializedMap().size()

         inmsg.getFieldsMap().each { decoded_path, pf_value ->

            //println decoded_path
            // switch (pf_value.getKindCase())
            // {
            //    case com.google.protobuf.Value.KindCase.NUMBER_VALUE:
            //       println pf_value.getNumberValue()
            //    break
            //    case com.google.protobuf.Value.KindCase.STRING_VALUE:
            //       println pf_value.getStringValue()
            //    break
            //    case com.google.protobuf.Value.KindCase.BOOL_VALUE:
            //       println pf_value.getBoolValue()
            //    break
            //    default:
            //       println "Value kind not supported ${it}"
            // }
         }

         // 4. TODO: transform openehr_protobuf_message to openehr_flat_map

         // 5. TODO: transform openehr_flat_map to openehr_rm_object

         println ""
      }
      catch (Exception e)
      {
         e.printStackTrace()
         println e.message
      }



      def tmp_flat_map = flat.getSerializedMap()

      def flat_parser = new FlatMapParser()

      def rm_compo = (Composition)flat_parser.parse(tmp_flat_map)

      //def json_serializer = new OpenEhrJsonSerializer()

      //println json_serializer.serialize(rm_compo, true)

      println JsonOutput.prettyPrint(JsonOutput.toJson(rm_compo))
   }

   // DV_DURATION.magnitude is computed from the value, it's not an attribute, so it's not in the flat map
   void testFlatMapDurationHasNoMagnitude()
   {
      String path = PS +"canonical_json"+ PS +"amd_assessment.en.v1.json"
      String json = new File(getClass().getResource(path).toURI()).text
      Composition c = (Composition)new OpenEhrJsonParser().parseJson(json)

      def flat = new FlatMapSerializer()
      flat.serialize(c)
      def map = flat.getSerializedMap()

      def durationValuePaths = map.findAll{ k, v -> v == 'PT12H40M28S' }*.key
      assert durationValuePaths

      durationValuePaths.each { valuePath ->
         assert valuePath.endsWith('/value')
         assert !map.containsKey(valuePath[0..-('value'.size() + 1)] + 'magnitude')
      }
   }

   // finds the DV_DURATION objects in an RM object tree, without going up through parent
   private List findDvDurations(Object o, Set seen = Collections.newSetFromMap(new IdentityHashMap()))
   {
      if (o == null || o instanceof String || o instanceof Number || o instanceof Boolean || !seen.add(o)) return []
      if (o instanceof com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time.DvDuration) return [o]
      if (o instanceof Collection) return o.collectMany{ findDvDurations(it, seen) }
      if (!o.getClass().name.startsWith('com.cabolabs.openehr.rm_1_0_2')) return []

      return o.properties.findAll{ k, v -> !(k in ['parent', 'class']) }.values().collectMany{ findDvDurations(it, seen) }
   }

   private Map flatMapWithDuration(String duration)
   {
      String path = PS +"canonical_json"+ PS +"amd_assessment.en.v1.json"
      String json = new File(getClass().getResource(path).toURI()).text
      Composition c = (Composition)new OpenEhrJsonParser().parseJson(json)

      def durations = findDvDurations(c)
      assert durations.size() == 1
      durations[0].value = duration // set after parsing, the parser would reject an invalid value

      def flat = new FlatMapSerializer()
      flat.serialize(c)
      return flat.getSerializedMap()
   }

   private void assertDurationWithoutMagnitude(Map map, String duration)
   {
      def valuePaths = map.findAll{ k, v -> k.endsWith('/value/value') && v == duration }*.key
      assert valuePaths.size() == 1, "${duration}: ${valuePaths}"
      assert valuePaths[0].endsWith('/value')
      assert !map.containsKey(valuePaths[0][0..-('value'.size() + 1)] + 'magnitude')
   }

   void testFlatMapNegativeDuration()
   {
      assertDurationWithoutMagnitude(flatMapWithDuration('-P2W3D'), '-P2W3D')
   }

   // an invalid value built in code doesn't break the serializer, the value is written as it is
   void testFlatMapInvalidDuration()
   {
      ['P', 'P1.5Y', 'PT0,5S'].each { duration ->
         assertDurationWithoutMagnitude(flatMapWithDuration(duration), duration)
      }
   }
}