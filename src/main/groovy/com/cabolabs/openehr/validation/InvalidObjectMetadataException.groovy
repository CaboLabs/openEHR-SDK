package com.cabolabs.openehr.validation

/**
 * Thrown when a top-level LOCATABLE (COMPOSITION, FOLDER, EHR_STATUS, PERSON, ORGANISATION, GROUP, AGENT,
 * ROLE, PARTY_RELATIONSHIP) can't be validated because its metadata is missing: archetype_details,
 * archetype_details.template_id or template_id.value. Without the template id the OPT to validate
 * against can't be located, so this is a precondition failure, not a data validation result.
 */
class InvalidObjectMetadataException extends RuntimeException {

   InvalidObjectMetadataException(String message)
   {
      super(message)
   }
}
