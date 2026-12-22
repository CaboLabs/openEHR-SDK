package com.cabolabs.openehr.temporal

/**
 * The openEHR date, time or date/time value can't be converted to the Java type.
 * The subclasses say why: the value is not valid (InvalidTemporalValueException) or it is valid
 * but it is partial and the Java type needs more components (PartialTemporalValueException).
 *
 * TemporalConverter.problem() returns the exception without throwing it, so the conversion can
 * be checked before it is called (canConvertTo...() in the data value classes).
 */
class TemporalConversionException extends IllegalArgumentException {

   final String value
   final TemporalValue.Kind kind

   TemporalConversionException(String message, String value, TemporalValue.Kind kind)
   {
      super(message)
      this.value = value
      this.kind = kind
   }
}
