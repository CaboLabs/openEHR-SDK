package com.cabolabs.openehr.opt.instance_validation

import com.networknt.schema.Schema
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper

class JsonInstanceValidation {

   def schema
   def flavor // rm | api
   def rm_version

   static def schema_versions = [
      'rm_1.0.2': 'openehr_rm_1.0.2_all.json',
      'rm_1.0.3': 'openehr_rm_1.0.3_all.json',
      'rm_1.0.4': 'openehr_rm_1.0.3_all.json',
      'rm_1.1.0': 'openehr_rm_1.1.0_all.json',
      'api_1.0.2': 'openehr_api_1.0.2_all.json',
      'api_1.0.3': 'openehr_api_1.0.3_all.json',
      'api_1.0.4': 'openehr_api_1.0.4_all.json',
      'api_1.1.0': 'openehr_api_1.1.0_all.json'
   ]

   static Set supportedSchemaVersions()
   {
      schema_versions.keySet()
   }

   private boolean validFlavor(String flavor)
   {
      ['rm', 'api'].contains(flavor)
   }

   private boolean validRmVersion(String rm_version)
   {
      ['1.0.2', '1.0.3', '1.0.4', '1.1.0'].contains(rm_version)
   }

   // constructor using local schema copied from
   // https://gist.githubusercontent.com/pieterbos/81651d2d7a5041a130ecb21b0a852e39/raw/2f31b9c7067bccf192256358da868ee8fbc7239a/OpenEHR%2520RM%2520json%2520schema,%2520with%2520default%2520instances%2520of%2520objects%2520addedcorrectly.json
   JsonInstanceValidation(String flavor = "rm", String rm_version = "1.0.2")
   {
      if (!validFlavor(flavor))
      {
         throw new Exception("Flavor ${flavor} is invalid, it should be 'rm' or 'api'")
      }

      if (!validRmVersion(rm_version))
      {
         throw new Exception("RM version ${rm_version} is invalid, it should be '1.0.2', '1.0.3', '1.0.4', or '1.1.0'")
      }

      this.flavor = flavor
      this.rm_version = rm_version

      // the openEHR JSON schemas are draft-07
      SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_7)
      InputStream ins = Thread.currentThread().getContextClassLoader().getResourceAsStream("json_schema/openehr_${flavor}_${rm_version}_all.json")
      this.schema = registry.getSchema(ins)
   }

   String getSelectedSchema()
   {
      return schema_versions[this.flavor +'_'+ this.rm_version]
   }

   // constructor providing external schema
   /*
   JsonInstanceValidation(String uri)
   {
      SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_7)
      this.schema = registry.getSchema(SchemaLocation.of(uri))
   }
   */

   // validate parsed json
   // https://javadoc.io/doc/com.networknt/json-schema-validator/latest/com.networknt.schema/com/networknt/schema/Error.html
   List<com.networknt.schema.Error> validate(JsonNode json)
   {
      this.schema.validate(json)
   }

   // validate json file contents
   List<com.networknt.schema.Error> validate(String jsonContents)
   {
      ObjectMapper mapper = new ObjectMapper()
      JsonNode json = mapper.readTree(jsonContents)
      this.schema.validate(json)
   }

   List<com.networknt.schema.Error> validate(Map jsonParsed)
   {
      ObjectMapper mapper = new ObjectMapper()
      JsonNode json = mapper.valueToTree(jsonParsed)
      this.schema.validate(json)
   }
}