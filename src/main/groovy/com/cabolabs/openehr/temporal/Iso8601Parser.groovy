package com.cabolabs.openehr.temporal

import java.time.YearMonth
import java.util.regex.Matcher
import java.util.regex.Pattern

import com.cabolabs.openehr.temporal.TemporalValue.Kind

/**
 * Parses ISO 8601 dates, times and date/times, including the partial (reduced precision) values
 * that openEHR allows, e.g. 2024, 2024-10, 2024-10-17T10, 10:30.
 *
 * Supported:
 *  - extended (2024-10-17T10:30:45) and basic (20241017T103045) formats, not mixed
 *  - reduced precision: a date or date/time can stop at the year, month, day, hour, minute or second,
 *    a time can stop at the hour, minute or second (in the basic format the year can't be followed
 *    by the month alone, YYYYMM is not ISO 8601)
 *  - the decimals of the second, with any number of digits and a dot (as the values come in JSON) or
 *    a comma (the preferred separator of ISO 8601, used in the openEHR XML, e.g. 20210718T193321,704-0300)
 *    as the decimal separator, the separator is not kept in the TemporalValue
 *  - a time zone after the time: Z, +hh, +hhmm, +hh:mm (and the - versions)
 *  - range checks: month 1-12, day in the month of that year, hour 0-23, minute 0-59, second 0-59,
 *    time zone offset hours 0-23 and minutes 0-59
 *
 * Not supported: decimals on the hour or minute, 24:00 and leap
 * seconds (second 60), weeks and ordinal dates, a space instead of the T, and surrounding spaces.
 * The whole value must match, nothing can follow it.
 */
class Iso8601Parser {

   private static final String TZ = /(Z|[+-]\d{2}(?::?\d{2})?)?/

   private static final Pattern DATE_EXTENDED = ~/^(\d{4})(?:-(\d{2})(?:-(\d{2}))?)?$/
   private static final Pattern DATE_BASIC    = ~/^(\d{4})(?:(\d{2})(\d{2}))?$/

   private static final Pattern TIME_EXTENDED = ~("^(\\d{2})(?::(\\d{2})(?::(\\d{2})(?:[.,](\\d+))?)?)?"+ TZ +'$')
   private static final Pattern TIME_BASIC    = ~("^(\\d{2})(?:(\\d{2})(?:(\\d{2})(?:[.,](\\d+))?)?)?"+ TZ +'$')

   private static final Pattern DATE_TIME_EXTENDED = ~("^(\\d{4})(?:-(\\d{2})(?:-(\\d{2})(?:T(\\d{2})(?::(\\d{2})(?::(\\d{2})(?:[.,](\\d+))?)?)?"+ TZ +")?)?)?\$")
   private static final Pattern DATE_TIME_BASIC    = ~("^(\\d{4})(?:(\\d{2})(\\d{2})(?:T(\\d{2})(?:(\\d{2})(?:(\\d{2})(?:[.,](\\d+))?)?)?"+ TZ +")?)?\$")


   static TemporalValue parseDate(String value)
   {
      parse(value, Kind.DATE)
   }

   static TemporalValue parseTime(String value)
   {
      parse(value, Kind.TIME)
   }

   static TemporalValue parseDateTime(String value)
   {
      parse(value, Kind.DATE_TIME)
   }

   /**
    * @throws InvalidTemporalValueException if the value is not a valid ISO 8601 value of that kind
    */
   static TemporalValue parse(String value, Kind kind)
   {
      if (value == null) throw new InvalidTemporalValueException(value, kind)

      List<Pattern> formats = [
         (Kind.DATE):      [DATE_EXTENDED, DATE_BASIC],
         (Kind.TIME):      [TIME_EXTENDED, TIME_BASIC],
         (Kind.DATE_TIME): [DATE_TIME_EXTENDED, DATE_TIME_BASIC]
      ][kind]

      // the extended format is tried first, so a value that is the same in both formats (e.g. 2024) is reported as extended
      for (int i = 0; i < formats.size(); i++)
      {
         Matcher m = formats[i].matcher(value)
         if (m.matches())
         {
            TemporalValue tv = build(m, kind, i == 1)
            if (tv == null) break // matched the format but the values are not in range
            return tv
         }
      }

      throw new InvalidTemporalValueException(value, kind)
   }

   // groups are: [year, month, day] for DATE, [hour, minute, second, fraction, zone] for TIME and
   // [year, month, day, hour, minute, second, fraction, zone] for DATE_TIME. Returns null if a value is out of range.
   private static TemporalValue build(Matcher m, Kind kind, boolean basic)
   {
      List groups = (1..m.groupCount()).collect { m.group(it) }

      Integer year, month, day, hour, minute, second
      String fraction, zone

      switch (kind)
      {
         case Kind.DATE:
            (year, month, day) = groups.collect { it == null ? null : Integer.parseInt(it) }
         break
         case Kind.TIME:
            (hour, minute, second) = groups.take(3).collect { it == null ? null : Integer.parseInt(it) }
            fraction = groups[3]
            zone = groups[4]
         break
         case Kind.DATE_TIME:
            (year, month, day, hour, minute, second) = groups.take(6).collect { it == null ? null : Integer.parseInt(it) }
            fraction = groups[6]
            zone = groups[7]
         break
      }

      if (month != null && (month < 1 || month > 12)) return null
      if (day != null && (day < 1 || day > YearMonth.of(year, month).lengthOfMonth())) return null
      if (hour != null && hour > 23) return null
      if (minute != null && minute > 59) return null
      if (second != null && second > 59) return null
      if (zone && zone != 'Z' && !validZone(zone)) return null

      return new TemporalValue(kind: kind, year: year, month: month, day: day, hour: hour, minute: minute, second: second,
                               fraction: fraction, zone: zone, basic: basic)
   }

   private static boolean validZone(String zone)
   {
      String digits = zone.substring(1).replace(':', '')
      int hours = Integer.parseInt(digits.substring(0, 2))
      int minutes = digits.length() > 2 ? Integer.parseInt(digits.substring(2)) : 0
      return hours <= 23 && minutes <= 59
   }
}
