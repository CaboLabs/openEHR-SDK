package com.cabolabs.openehr.temporal

/**
 * The value is a valid ISO 8601 date, time or date/time but it has fewer components than the Java type
 * needs (e.g. 2024-10 as a java.time.LocalDate). The missing components are not guessed.
 */
class PartialTemporalValueException extends TemporalConversionException {

   final TemporalValue.Precision precision          // of the value
   final TemporalValue.Precision requiredPrecision  // needed by the Java type
   final Class target

   PartialTemporalValueException(String value, TemporalValue.Kind kind, TemporalValue.Precision precision, TemporalValue.Precision requiredPrecision, Class target)
   {
      super("value '${value}' has ${precision} precision, converting it to ${target.name} needs at least ${requiredPrecision} precision".toString(), value, kind)
      this.precision = precision
      this.requiredPrecision = requiredPrecision
      this.target = target
   }
}
