package com.cabolabs.openehr.temporal

import com.cabolabs.openehr.temporal.TemporalValue.Kind
import com.cabolabs.openehr.temporal.TemporalValue.Precision

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Converts the String values of DV_DATE, DV_TIME and DV_DATE_TIME to the java types.
 *
 * Each conversion has a method to check if it is possible, that returns the exception that the
 * conversion would throw (or null if it can be done), so it can be called before the conversion:
 *
 *    if (TemporalConverter.problem(value, Kind.DATE, LocalDate) == null) ...
 *
 * and the conversion itself, that throws that exception. The exceptions are TemporalConversionException
 * subclasses:
 *  - InvalidTemporalValueException: the value is not a valid ISO 8601 value of the kind
 *  - PartialTemporalValueException: the value is valid but has less components than the java type needs
 *
 * What each java type needs from the value (a value with less components is partial and can't be converted,
 * the missing components are not guessed):
 *
 *    java type            kind of value   needs                          components that are not in the value
 *    -------------------  --------------  -----------------------------  ------------------------------------
 *    java.time.LocalDate  DV_DATE         year, month and day            -
 *    java.time.LocalTime  DV_TIME         hour                           minutes and seconds are 0
 *    java.util.Date       DV_DATE_TIME    year, month, day and hour      minutes and seconds are 0
 *
 * So 2024 and 2024-10 can't be converted to a LocalDate, and 2024-10-17 (a date without time) can't be converted
 * to a Date. 10 and 10:30 are converted to a LocalTime, and 2024-10-17T10 and 2024-10-17T10:30 to a Date.
 * A value that is not a valid ISO 8601 value of the kind (e.g. a date/time in a DV_DATE) can't be converted either.
 *
 * The fraction of the second is a decimal fraction: .5 is 500 milliseconds, .05 is 50 milliseconds.
 * The java types hold less digits than the value can have: java.util.Date has milliseconds, LocalTime
 * has nanoseconds, the digits that don't fit are truncated.
 *
 * Time zones: a value with Z or an offset is converted keeping it, a java.util.Date is the instant.
 * A value without time zone has no instant: for java.util.Date it is interpreted in the time zone given
 * or in the default time zone of the JVM. LocalTime has no time zone, the time of the day of the value
 * is converted and the zone of the value, if there is one, is not used.
 */
class TemporalConverter {

   // The lowest precision that the value needs to be converted to each java type, see the table in the documentation of the class.
   // To support other java type, add the precision it needs here and the conversion method.
   private static final Map<Class, Precision> REQUIRED = [
      (LocalDate):     Precision.DAY,
      (LocalTime):     Precision.HOUR,
      (Date):          Precision.HOUR
   ]

   // The reason why the value can't be converted to the type, null if it can
   static TemporalConversionException problem(String value, Kind kind, Class target)
   {
      Precision required = REQUIRED[target]
      if (required == null) throw new IllegalArgumentException("Conversion to ${target?.name} is not supported")

      TemporalValue tv
      try
      {
         tv = Iso8601Parser.parse(value, kind)
      }
      catch (InvalidTemporalValueException e)
      {
         return e
      }

      return problem(tv, value, target)
   }

   // value: as it was written, to report it
   static TemporalConversionException problem(TemporalValue tv, String value, Class target)
   {
      Precision required = REQUIRED[target]
      if (required == null) throw new IllegalArgumentException("Conversion to ${target?.name} is not supported")

      if (tv.precision < required)
      {
         return new PartialTemporalValueException(value, tv.kind, tv.precision, required, target)
      }
      return null
   }

   static boolean canConvert(String value, Kind kind, Class target)
   {
      problem(value, kind, target) == null
   }

   static LocalDate toLocalDate(String value)
   {
      TemporalValue tv = parseFor(value, Kind.DATE, LocalDate)
      return LocalDate.of(tv.year, tv.month, tv.day)
   }

   static LocalTime toLocalTime(String value)
   {
      TemporalValue tv = parseFor(value, Kind.TIME, LocalTime)
      return localTime(tv)
   }

   // zone: used if the value doesn't have time zone, if it is null the default time zone of the JVM is used
   static Date toDate(String value, ZoneId zone = null)
   {
      TemporalValue tv = parseFor(value, Kind.DATE_TIME, Date)

      LocalDateTime local = LocalDateTime.of(LocalDate.of(tv.year, tv.month, tv.day), localTime(tv))

      ZoneId used = tv.hasTimeZone() ? offset(tv.zone) : (zone ?: ZoneId.systemDefault())

      return Date.from(local.atZone(used).toInstant())
   }

   // the number of nanoseconds of the digits of the fraction of the second, '5' is 500000000, '05' is 50000000
   static int nanos(String fraction)
   {
      if (!fraction) return 0
      String digits = (fraction + '000000000').substring(0, 9)
      return Integer.parseInt(digits)
   }

   // Offsets as Z, +02, +0200, +02:00, -03:00
   static ZoneOffset offset(String zone)
   {
      return ZoneOffset.of(zone)
   }

   private static LocalTime localTime(TemporalValue tv)
   {
      LocalTime.of(tv.hour, tv.minute ?: 0, tv.second ?: 0, nanos(tv.fraction))
   }

   // parses the value and throws the problem if it can't be converted to the type
   private static TemporalValue parseFor(String value, Kind kind, Class target)
   {
      TemporalValue tv = Iso8601Parser.parse(value, kind)
      TemporalConversionException problem = problem(tv, value, target)
      if (problem) throw problem
      return tv
   }
}
