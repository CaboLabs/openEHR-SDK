package com.cabolabs.openehr.temporal

/**
 * The value is not a valid ISO 8601 date, time or date/time.
 */
class InvalidTemporalValueException extends IllegalArgumentException {

   final String value
   final TemporalValue.Kind kind

   InvalidTemporalValueException(String value, TemporalValue.Kind kind)
   {
      super("value '${value}' is not a valid ISO 8601 ${kind == TemporalValue.Kind.DATE_TIME ? 'datetime' : kind.name().toLowerCase()}".toString())
      this.value = value
      this.kind = kind
   }
}
