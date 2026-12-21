package com.cabolabs.openehr.temporal

/**
 * An ISO 8601 date, time or date/time value parsed into its components, keeping what the
 * string says: which components are present (precision), the fraction of the second as
 * written, the time zone and if the basic or the extended format was used.
 *
 * It is immutable. The value is not converted to a Java date/time type, so partial values
 * (e.g. 2024 or 2024-10 or 10:30) are represented as they are.
 */
@groovy.transform.Immutable
class TemporalValue {

   enum Kind { DATE, TIME, DATE_TIME }

   /**
    * The last component that is present, a value has all the components up to its precision.
    * FRACTION means there are decimals of the second.
    */
   enum Precision { YEAR, MONTH, DAY, HOUR, MINUTE, SECOND, FRACTION }

   Kind kind

   // null when not present, year, month and day are always null for a TIME
   Integer year
   Integer month
   Integer day
   Integer hour
   Integer minute
   Integer second

   // the digits after the decimal separator (a dot or a comma) as written (leading and trailing zeros are kept, e.g. '50'), null if there is no fraction
   String fraction

   // null if the value has no time zone, 'Z' for UTC or the offset as written, e.g. '+02:00', '-0300', '+02'
   String zone

   // true if the value is in the basic format (20241017T103045), false for the extended format (2024-10-17T10:30:45).
   // A value that is the same in both formats (e.g. 2024) is reported as extended.
   boolean basic

   // year, month, day, hour, minute, second, null for the components that are not present
   List<Integer> getComponents()
   {
      [year, month, day, hour, minute, second]
   }

   Precision getPrecision()
   {
      if (fraction != null) return Precision.FRACTION
      if (second != null)   return Precision.SECOND
      if (minute != null)   return Precision.MINUTE
      if (hour != null)     return Precision.HOUR
      if (day != null)      return Precision.DAY
      if (month != null)    return Precision.MONTH
      return Precision.YEAR
   }

   boolean hasTimeZone()
   {
      zone != null
   }
}
