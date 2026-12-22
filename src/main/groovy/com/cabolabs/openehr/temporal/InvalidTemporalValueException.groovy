package com.cabolabs.openehr.temporal

/**
 * The value is not a valid ISO 8601 date, time or date/time (it is thrown by the parser and by the conversions).
 */
class InvalidTemporalValueException extends TemporalConversionException {

   InvalidTemporalValueException(String value, TemporalValue.Kind kind)
   {
      super("value '${value}' is not a valid ISO 8601 ${kind == TemporalValue.Kind.DATE_TIME ? 'datetime' : kind.name().toLowerCase()}".toString(), value, kind)
   }
}
