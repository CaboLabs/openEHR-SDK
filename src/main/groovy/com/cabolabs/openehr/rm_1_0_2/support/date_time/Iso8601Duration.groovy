package com.cabolabs.openehr.rm_1_0_2.support.date_time

import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Parsed ISO 8601 duration, following the openEHR rules (Iso8601_duration in the BASE foundation types,
 * ISO8601_DURATION in the RM 1.0.2 support IM): <code>[-]P[nY][nM][nW][nD][T[nH][nM][nS]]</code>.
 *
 * <ul>
 *   <li>A leading '-' makes the duration negative (openEHR deviation from ISO 8601).</li>
 *   <li>W can be combined with the other designators, for example P2W3D (openEHR deviation from ISO 8601).</li>
 *   <li>Only the seconds can have a decimal fraction, and only with '.' as the decimal sign, for example PT0.5S.</li>
 *   <li>At least one component is required, and T must be followed by at least one time component, so P, PT,
 *       -P and P1YT are not valid.</li>
 *   <li>Components are not limited by their carry-over points, for example PT36H is valid.</li>
 * </ul>
 *
 * The components are kept as they are written, PT36H is not normalized to P1DT12H.
 */
class Iso8601Duration implements Comparable<Iso8601Duration> {

   static final Pattern PATTERN = ~/^(-)?P(?!T?$)(?:([0-9]+)Y)?(?:([0-9]+)M)?(?:([0-9]+)W)?(?:([0-9]+)D)?(?:T(?=[0-9])(?:([0-9]+)H)?(?:([0-9]+)M)?(?:([0-9]+(?:\.[0-9]+)?)S)?)?$/

   static final int daysInWeek = 7

   final String value
   final boolean negative
   final long years
   final long months
   final long weeks
   final long days
   final long hours
   final long minutes
   final BigDecimal seconds // includes the decimal fraction

   private Iso8601Duration(String value, boolean negative, long years, long months, long weeks, long days,
                           long hours, long minutes, BigDecimal seconds)
   {
      this.value    = value
      this.negative = negative
      this.years    = years
      this.months   = months
      this.weeks    = weeks
      this.days     = days
      this.hours    = hours
      this.minutes  = minutes
      this.seconds  = seconds
   }

   /**
    * Parses an ISO 8601 duration expression.
    * @throws IllegalArgumentException if the value is null or is not a valid duration expression.
    */
   static Iso8601Duration parse(String value)
   {
      if (value == null)
      {
         throw new IllegalArgumentException("Duration value is null")
      }

      Matcher m = PATTERN.matcher(value)
      if (!m.matches())
      {
         throw new IllegalArgumentException("'${value}' is not a valid ISO 8601 duration")
      }

      try
      {
         return new Iso8601Duration(
            value,
            m.group(1) != null,
            component(m.group(2)),
            component(m.group(3)),
            component(m.group(4)),
            component(m.group(5)),
            component(m.group(6)),
            component(m.group(7)),
            m.group(8) != null ? new BigDecimal(m.group(8)) : BigDecimal.ZERO
         )
      }
      catch (NumberFormatException e)
      {
         throw new IllegalArgumentException("'${value}' is not a valid ISO 8601 duration, a component is too large", e)
      }
   }

   /**
    * True if the value is a valid ISO 8601 duration expression, see the class documentation for the rules.
    */
   static boolean isValid(String value)
   {
      try
      {
         parse(value)
         return true
      }
      catch (IllegalArgumentException e)
      {
         return false
      }
   }

   private static long component(String digits)
   {
      return digits != null ? Long.parseLong(digits) : 0L
   }

   /**
    * Total number of seconds of the duration, including the fraction, negative if the duration is negative.
    *
    * Years and months have no fixed length, so the average values from TimeDefinitions are used, as
    * Iso8601_duration.to_seconds() in the BASE foundation types does: a year is TimeDefinitions.averageDaysInYear
    * (365.2425) days, a month is TimeDefinitions.nominalDaysInMonth (30.436875) days, a week is 7 days and a day
    * is 24 hours. Durations with years or months are then approximate.
    */
   BigDecimal toSeconds()
   {
      // BigDecimal from the start, multiplying the long components first could overflow
      BigDecimal secondsInMinute = TimeDefinitions.secondsInMinute
      BigDecimal secondsInHour   = secondsInMinute * TimeDefinitions.minutesInHour
      BigDecimal secondsInDay    = secondsInHour * TimeDefinitions.hoursInDay

      BigDecimal total = BigDecimal.valueOf(years)   * TimeDefinitions.averageDaysInYear  * secondsInDay +
                         BigDecimal.valueOf(months)  * TimeDefinitions.nominalDaysInMonth * secondsInDay +
                         BigDecimal.valueOf(weeks)   * daysInWeek * secondsInDay +
                         BigDecimal.valueOf(days)    * secondsInDay +
                         BigDecimal.valueOf(hours)   * secondsInHour +
                         BigDecimal.valueOf(minutes) * secondsInMinute +
                         seconds

      return negative ? total.negate() : total
   }

   /**
    * Compares by toSeconds(), so durations with years or months are compared with the average lengths.
    */
   @Override
   int compareTo(Iso8601Duration other)
   {
      return this.toSeconds() <=> other.toSeconds()
   }

   String toString()
   {
      return this.value
   }
}
