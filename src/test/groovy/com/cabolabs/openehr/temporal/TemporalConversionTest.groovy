package com.cabolabs.openehr.temporal

import com.cabolabs.openehr.opt.DateTimePatternMatrixTest as Corpus
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time.DvDate
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time.DvDateTime
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time.DvTime
import com.cabolabs.openehr.temporal.TemporalValue.Kind
import com.cabolabs.openehr.temporal.TemporalValue.Precision
import groovy.util.GroovyTestCase

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The conversion of DV_DATE, DV_TIME and DV_DATE_TIME to the java types: DvDate.toLocalDate(),
 * DvTime.toLocalTime() and DvDateTime.toDate().
 *
 * - the fraction of the second is a decimal fraction, .5 is 500 milliseconds
 * - canConvertTo...() tells if the conversion can be done, and the conversion throws the exception
 *   that explains why not (invalid value | partial value) if it is called anyway.
 */
class TemporalConversionTest extends GroovyTestCase {

   private static long epoch(int y, int mo, int d, int h, int mi, int s, int nano, ZoneOffset zone)
   {
      OffsetDateTime.of(y, mo, d, h, mi, s, nano, zone).toInstant().toEpochMilli()
   }

   private static long ms(String value)
   {
      new DvDateTime(value: value).toDate().time
   }

   // ---- fraction of the second ----

   void testFractionIsADecimalFractionInDate()
   {
      long base = epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.UTC)

      assert ms('2024-10-17T10:30:45Z')       == base
      assert ms('2024-10-17T10:30:45.5Z')     == base + 500   // not 5 ms
      assert ms('2024-10-17T10:30:45.50Z')    == base + 500
      assert ms('2024-10-17T10:30:45.500Z')   == base + 500
      assert ms('2024-10-17T10:30:45.05Z')    == base + 50
      assert ms('2024-10-17T10:30:45.005Z')   == base + 5
      assert ms('2024-10-17T10:30:45.123Z')   == base + 123
      assert ms('2024-10-17T10:30:45.9Z')     == base + 900
      assert ms('2024-10-17T10:30:45.0Z')     == base
   }

   void testFractionWithMoreDigitsThanMillisecondsIsTruncated()
   {
      long base = epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.UTC)

      assert ms('2024-10-17T10:30:45.1239Z')         == base + 123 // truncated, not rounded
      assert ms('2024-10-17T10:30:45.9999999Z')      == base + 999
      assert ms('2024-10-17T10:30:45.123456789Z')    == base + 123
      assert ms('2024-10-17T10:30:45.1234567891234Z') == base + 123 // more than the nanoseconds
      assert ms('2024-10-17T10:30:45.0001Z')         == base
   }

   void testFractionWithCommaAndInBasicFormat()
   {
      long base = epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.UTC)

      assert ms('2024-10-17T10:30:45,5Z')    == base + 500
      assert ms('20241017T103045.5Z')        == base + 500
      assert ms('20241017T103045,05Z')       == base + 50
      assert ms('20210718T193321,704-0300')  == epoch(2021, 7, 18, 19, 33, 21, 704_000_000, ZoneOffset.ofHours(-3))
   }

   void testFractionInLocalTime()
   {
      assert new DvTime(value: '10:30:45').toLocalTime().nano       == 0
      assert new DvTime(value: '10:30:45.5').toLocalTime().nano     == 500_000_000
      assert new DvTime(value: '10:30:45.05').toLocalTime().nano    == 50_000_000
      assert new DvTime(value: '10:30:45.123').toLocalTime().nano   == 123_000_000
      assert new DvTime(value: '10:30:45.000000001').toLocalTime().nano == 1
      assert new DvTime(value: '10:30:45.123456789').toLocalTime().nano == 123_456_789
      assert new DvTime(value: '10:30:45.1234567891234').toLocalTime().nano == 123_456_789 // truncated
      assert new DvTime(value: '103045,5').toLocalTime() == LocalTime.of(10, 30, 45, 500_000_000)
   }

   // ---- time zones ----

   void testTimeZones()
   {
      assert ms('2024-10-17T10:30:45Z')      == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.UTC)
      assert ms('2024-10-17T10:30:45+02:00') == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.ofHours(2))
      assert ms('2024-10-17T10:30:45+0200')  == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.ofHours(2))
      assert ms('2024-10-17T10:30:45+02')    == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.ofHours(2))
      assert ms('2024-10-17T10:30:45-03:00') == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.ofHours(-3))
      assert ms('2024-10-17T10:30:45-0300')  == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.ofHours(-3))
      assert ms('2024-10-17T10:30:45+05:30') == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.ofHoursMinutes(5, 30))
      assert ms('20241017T103045-0300')      == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.ofHours(-3))

      // the same instant written in different zones
      assert ms('2024-10-17T10:30:45Z') == ms('2024-10-17T12:30:45+02:00')
   }

   void testValueWithoutTimeZoneUsesTheGivenOrTheDefaultTimeZone()
   {
      def local = LocalDateTime.of(2024, 10, 17, 10, 30, 45)

      assert ms('2024-10-17T10:30:45') == local.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

      def dv = new DvDateTime(value: '2024-10-17T10:30:45')
      assert dv.toDate(ZoneOffset.UTC).time == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.UTC)
      assert dv.toDate(ZoneId.of('America/Montevideo')).time == local.atZone(ZoneId.of('America/Montevideo')).toInstant().toEpochMilli()

      // the zone of the value wins
      assert new DvDateTime(value: '2024-10-17T10:30:45+02:00').toDate(ZoneOffset.UTC).time == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.ofHours(2))
   }

   void testLocalTimeDoesNotUseTheTimeZoneOfTheValue()
   {
      assert new DvTime(value: '10:30:45Z').toLocalTime()      == LocalTime.of(10, 30, 45)
      assert new DvTime(value: '10:30:45+02:00').toLocalTime() == LocalTime.of(10, 30, 45)
      assert new DvTime(value: '103045-0300').toLocalTime()    == LocalTime.of(10, 30, 45)
   }

   // ---- partial values that can be converted ----

   void testReducedTimeComponentsAreZero()
   {
      assert new DvDateTime(value: '2024-10-17T10:30Z').toDate().time == epoch(2024, 10, 17, 10, 30, 0, 0, ZoneOffset.UTC)
      assert new DvDateTime(value: '2024-10-17T10Z').toDate().time    == epoch(2024, 10, 17, 10, 0, 0, 0, ZoneOffset.UTC)
      assert new DvDateTime(value: '20241017T10Z').toDate().time      == epoch(2024, 10, 17, 10, 0, 0, 0, ZoneOffset.UTC)

      assert new DvTime(value: '10').toLocalTime()       == LocalTime.of(10, 0)
      assert new DvTime(value: '10:30').toLocalTime()    == LocalTime.of(10, 30)
      assert new DvTime(value: '1030').toLocalTime()     == LocalTime.of(10, 30)
   }

   void testDates()
   {
      assert new DvDate(value: '2024-10-17').toLocalDate() == LocalDate.of(2024, 10, 17)
      assert new DvDate(value: '20241017').toLocalDate()   == LocalDate.of(2024, 10, 17)
      assert new DvDate(value: '2024-02-29').toLocalDate() == LocalDate.of(2024, 2, 29)
   }

   // ---- values that can't be converted ----

   void testPartialValuesThrowPartialTemporalValueException()
   {
      [['2024', Precision.YEAR], ['2024-10', Precision.MONTH]].each { value, precision ->
         def dv = new DvDate(value: value)
         assert !dv.canConvertToLocalDate()

         def e = shouldThrow { dv.toLocalDate() }
         assert e instanceof PartialTemporalValueException
         assert e instanceof TemporalConversionException
         assert e.value == value
         assert e.kind == Kind.DATE
         assert e.precision == precision
         assert e.requiredPrecision == Precision.DAY
         assert e.target == LocalDate
         assert e.message == "value '${value}' has ${precision} precision, converting it to java.time.LocalDate needs at least DAY precision".toString()
      }

      [['2024', Precision.YEAR], ['2024-10', Precision.MONTH], ['2024-10-17', Precision.DAY], ['20241017', Precision.DAY], ['2024-10-17Z', null]].each { value, precision ->
         def dv = new DvDateTime(value: value)
         assert !dv.canConvertToDate(), value

         def e = shouldThrow { dv.toDate() }
         if (precision)
         {
            assert e instanceof PartialTemporalValueException, value
            assert e.precision == precision
            assert e.requiredPrecision == Precision.HOUR
            assert e.target == Date
         }
         else // 2024-10-17Z is not a valid date/time
         {
            assert e instanceof InvalidTemporalValueException, value
         }
      }
   }

   void testInvalidValuesThrowInvalidTemporalValueException()
   {
      def check = { dv, boolean can, Closure convert, Closure problem, String value, Kind kind ->
         assert !can, "'${value}' should not be convertible"

         def e = shouldThrow { convert() }
         assert e instanceof InvalidTemporalValueException, "'${value}': ${e}"
         assert e instanceof TemporalConversionException
         assert e instanceof IllegalArgumentException
         assert e.value == value
         assert e.kind == kind
         assert e.message.startsWith("value '${value}' is not a valid ISO 8601"), e.message

         // the problem is the same exception, not thrown
         def p = problem()
         assert p instanceof InvalidTemporalValueException
         assert p.message == e.message
      }

      ['garbage', '', '2024-13', '2024-02-30', '2023-02-29', '2024/10/17', ' 2024', '202410'].each { v ->
         def dv = new DvDate(value: v)
         check(dv, dv.canConvertToLocalDate(), { dv.toLocalDate() }, { dv.toLocalDateProblem() }, v, Kind.DATE)
      }

      ['garbage', '', '24:00', '10:60', '10:30:60', '1:30', '10:3', 'T10:30', '10:30:45Zjunk', '10:30:45+25:00'].each { v ->
         def dv = new DvTime(value: v)
         check(dv, dv.canConvertToLocalTime(), { dv.toLocalTime() }, { dv.toLocalTimeProblem() }, v, Kind.TIME)
      }

      ['garbage', '', '2024-10-17 10:30', '2024-10-17T25:00', '2024-02-30T10:00', '2024-10-17T10:30:45Zjunk', '2024-10-17T'].each { v ->
         def dv = new DvDateTime(value: v)
         check(dv, dv.canConvertToDate(), { dv.toDate() }, { dv.toDateProblem() }, v, Kind.DATE_TIME)
      }
   }

   void testNullValue()
   {
      def date = new DvDate()
      assert !date.canConvertToLocalDate()
      assert shouldThrow { date.toLocalDate() } instanceof InvalidTemporalValueException

      def time = new DvTime()
      assert !time.canConvertToLocalTime()
      assert shouldThrow { time.toLocalTime() } instanceof InvalidTemporalValueException

      def date_time = new DvDateTime()
      assert !date_time.canConvertToDate()
      assert shouldThrow { date_time.toDate() } instanceof InvalidTemporalValueException
   }

   // a value is a date, a time or a date/time, not other kind
   void testValueOfOtherKind()
   {
      assert shouldThrow { new DvDate(value: '2024-10-17T10:30').toLocalDate() } instanceof InvalidTemporalValueException
      assert shouldThrow { new DvDate(value: '10:30').toLocalDate() } instanceof InvalidTemporalValueException
      assert shouldThrow { new DvTime(value: '2024-10-17').toLocalTime() } instanceof InvalidTemporalValueException
      assert shouldThrow { new DvTime(value: '2024-10-17T10:30').toLocalTime() } instanceof InvalidTemporalValueException
      assert shouldThrow { new DvDateTime(value: '10:30').toDate() } instanceof InvalidTemporalValueException
   }

   // ---- all the values of the corpus: can convert <=> the conversion doesn't throw ----

   // components: the number of components of the value, a date has 3 at most (the value has the date and the time in the date/time)
   private void checkCorpus(Map valid, List bad, Closure can, Closure convert, Closure problem, Closure convertible_components)
   {
      int checked = 0

      valid.each { components, list ->
         list.each { value ->
            boolean expected = convertible_components(components)

            assert can(value) == expected, "'${value}' (${components} components) should ${expected ? '' : 'not '}be convertible"
            assert (problem(value) == null) == expected, value

            if (expected)
            {
               assert convert(value) != null, value
            }
            else
            {
               def e = shouldThrow { convert(value) }
               assert e instanceof PartialTemporalValueException, "'${value}': ${e}"
               assert problem(value).message == e.message
               assert problem(value).class == e.class
            }
            checked++
         }
      }

      bad.each { value ->
         assert !can(value), "'${value}' should not be convertible"
         def e = shouldThrow { convert(value) }
         assert e instanceof InvalidTemporalValueException, "'${value}': ${e}"
         assert problem(value).message == e.message
         checked++
      }

      assert checked > 15
   }

   void testDateCorpus()
   {
      checkCorpus(Corpus.DATE_VALUES, Corpus.BAD_DATES,
         { new DvDate(value: it).canConvertToLocalDate() },
         { new DvDate(value: it).toLocalDate() },
         { new DvDate(value: it).toLocalDateProblem() },
         { it == 3 }) // year, month and day
   }

   void testTimeCorpus()
   {
      checkCorpus(Corpus.TIME_VALUES, Corpus.BAD_TIMES,
         { new DvTime(value: it).canConvertToLocalTime() },
         { new DvTime(value: it).toLocalTime() },
         { new DvTime(value: it).toLocalTimeProblem() },
         { true }) // all the times have the hour
   }

   void testDateTimeCorpus()
   {
      checkCorpus(Corpus.DATE_TIME_VALUES, Corpus.BAD_DATE_TIMES,
         { new DvDateTime(value: it).canConvertToDate() },
         { new DvDateTime(value: it).toDate() },
         { new DvDateTime(value: it).toDateProblem() },
         { it >= 4 }) // year, month, day and hour
   }

   // ---- from the java types and back ----

   void testRoundTrip()
   {
      def date = new Date(1729161045500L) // has milliseconds
      assert new DvDateTime(date).toDate() == date

      def local_date = LocalDate.of(2024, 10, 17)
      assert new DvDate(local_date).toLocalDate() == local_date

      [LocalTime.of(10, 30), LocalTime.of(10, 30, 45), LocalTime.of(10, 30, 45, 500_000_000), LocalTime.of(10, 30, 45, 123_456_789), LocalTime.of(0, 0)].each { time ->
         assert new DvTime(time).toLocalTime() == time
      }
   }

   // the canConvert and the problem don't throw and can be called many times
   void testCheckDoesNotThrow()
   {
      ['garbage', null, '2024', '2024-10-17T10:30Z'].each { v ->
         3.times {
            new DvDate(value: v).canConvertToLocalDate()
            new DvTime(value: v).canConvertToLocalTime()
            new DvDateTime(value: v).canConvertToDate()
         }
      }
   }

   // other java types are not supported by the converter
   void testUnsupportedTarget()
   {
      shouldFail(IllegalArgumentException) { TemporalConverter.problem('2024-10-17', Kind.DATE, String) }
   }

   // ---- the result of the conversion of all the values that can be converted, against java.time ----
   // The expected values are calculated with java.time from the value, not with the converter: the value is
   // completed with the missing minutes and seconds, and the basic format and the comma are written as extended.

   // [date part, hour, minute, second, fraction, zone] of a date/time (extended or basic)
   private static List split(String value)
   {
      def m = value =~ /^(\d{4})-?(\d{2})-?(\d{2})T(\d{2}):?(\d{2})?:?(\d{2})?(?:[.,](\d+))?(Z|[+-]\d{2}(?::?\d{2})?)?$/
      assert m.matches(), value
      return [m.group(1) +'-'+ m.group(2) +'-'+ m.group(3), m.group(4), m.group(5) ?: '00', m.group(6) ?: '00', m.group(7), m.group(8)]
   }

   private static String extendedZone(String zone)
   {
      if (zone == null || zone == 'Z') return zone
      def m = zone =~ /^([+-]\d{2}):?(\d{2})?$/
      assert m.matches(), zone
      return m.group(1) +':'+ (m.group(2) ?: '00')
   }

   private static String extended(String value)
   {
      def (date, h, mi, s, fraction, zone) = split(value)
      return "${date}T${h}:${mi}:${s}" + (fraction ? '.' + fraction : '') + (extendedZone(zone) ?: '')
   }

   // the epoch millisecond of the date/time, the one without zone in the zone
   private static long expectedMillis(String value, ZoneId default_zone)
   {
      String ext = extended(value)
      // java.time reads the digits after the dot as a fraction, up to nanoseconds, and we truncate to milliseconds
      String fraction = split(value)[4]
      if (fraction && fraction.size() > 9) ext = ext.replace('.'+ fraction, '.'+ fraction.substring(0, 9))

      def zone = split(value)[5]
      def instant = zone ? OffsetDateTime.parse(ext).toInstant() : LocalDateTime.parse(ext).atZone(default_zone).toInstant()
      return instant.toEpochMilli()
   }

   void testDateTimeResultsAgainstJavaTime()
   {
      int checked = 0
      Corpus.DATE_TIME_VALUES.each { components, list ->
         if (components < 4) return // no hour

         list.each { value ->
            assert new DvDateTime(value: value).canConvertToDate(), value

            assert new DvDateTime(value: value).toDate().time == expectedMillis(value, ZoneId.systemDefault()), value
            assert new DvDateTime(value: value).toDate(ZoneOffset.ofHours(-5)).time == expectedMillis(value, ZoneOffset.ofHours(-5)), value
            assert new DvDateTime(value: value).toDate(null).time == expectedMillis(value, ZoneId.systemDefault()), value
            checked++
         }
      }
      assert checked >= 12
   }

   void testTimeResultsAgainstJavaTime()
   {
      int checked = 0
      Corpus.TIME_VALUES.each { components, list ->
         list.each { value ->
            assert new DvTime(value: value).canConvertToLocalTime(), value

            // the date is not used, the time of the value is the time of the date/time of that day
            def m = value =~ /^(\d{2}):?(\d{2})?:?(\d{2})?(?:[.,](\d+))?(?:Z|[+-]\d{2}(?::?\d{2})?)?$/
            assert m.matches(), value
            String fraction = m.group(4)
            if (fraction && fraction.size() > 9) fraction = fraction.substring(0, 9)
            String ext = "${m.group(1)}:${m.group(2) ?: '00'}:${m.group(3) ?: '00'}" + (fraction ? '.' + fraction : '')

            assert new DvTime(value: value).toLocalTime() == LocalTime.parse(ext), value
            checked++
         }
      }
      assert checked > 10
   }

   void testDateResultsAgainstJavaTime()
   {
      int checked = 0
      Corpus.DATE_VALUES[3].each { value ->
         def m = value =~ /^(\d{4})-?(\d{2})-?(\d{2})$/
         assert m.matches(), value
         assert new DvDate(value: value).toLocalDate() == LocalDate.parse("${m.group(1)}-${m.group(2)}-${m.group(3)}"), value
         checked++
      }
      assert checked >= 3
   }

   // ---- canConvertTo...() and toX(ZoneId) ----

   // the overload with the zone has the same needs and the same exceptions
   void testToDateWithZoneHasTheSameNeedsAndExceptions()
   {
      Corpus.DATE_TIME_VALUES.each { components, list ->
         list.each { value ->
            def dv = new DvDateTime(value: value)
            if (dv.canConvertToDate())
            {
               assert dv.toDate(ZoneOffset.UTC) != null
            }
            else
            {
               def e = shouldThrow { dv.toDate(ZoneOffset.UTC) }
               assert e.class == dv.toDateProblem().class, value
               assert e.message == dv.toDateProblem().message, value
               assert e.class == shouldThrow { dv.toDate() }.class
            }
         }
      }

      Corpus.BAD_DATE_TIMES.each { value ->
         def dv = new DvDateTime(value: value)
         assert !dv.canConvertToDate()
         assert shouldThrow { dv.toDate(ZoneOffset.UTC) } instanceof InvalidTemporalValueException, value
      }
   }

   // the value of the data value can change, the checks and the conversions use the current value
   void testChecksUseTheCurrentValue()
   {
      def dv = new DvDateTime(value: '2024-10-17')
      assert !dv.canConvertToDate()
      assert dv.toDateProblem() instanceof PartialTemporalValueException

      dv.value = '2024-10-17T10:30:45Z'
      assert dv.canConvertToDate()
      assert dv.toDateProblem() == null
      assert dv.toDate().time == epoch(2024, 10, 17, 10, 30, 45, 0, ZoneOffset.UTC)

      dv.value = 'garbage'
      assert !dv.canConvertToDate()
      assert dv.toDateProblem() instanceof InvalidTemporalValueException
      assert shouldThrow { dv.toDate() } instanceof InvalidTemporalValueException

      dv.value = null
      assert !dv.canConvertToDate()
      assert shouldThrow { dv.toDate() } instanceof InvalidTemporalValueException
   }

   // the days of the month are checked with the leap years
   void testLeapDays()
   {
      assert new DvDate(value: '2024-02-29').canConvertToLocalDate()
      assert !new DvDate(value: '2023-02-29').canConvertToLocalDate()
      assert new DvDate(value: '2000-02-29').canConvertToLocalDate()
      assert !new DvDate(value: '1900-02-29').canConvertToLocalDate()

      assert new DvDateTime(value: '2024-02-29T10').canConvertToDate()
      assert !new DvDateTime(value: '2023-02-29T10').canConvertToDate()
      assert shouldThrow { new DvDateTime(value: '2023-02-29T10').toDate() } instanceof InvalidTemporalValueException
   }

   // the exception of a partial value reports the value as it was written, with the time zone
   void testPartialDateTimeWithZoneReportsTheValue()
   {
      def e = shouldThrow { new DvDateTime(value: '2024-10-17Z').toDate() }
      assert e instanceof InvalidTemporalValueException // a date with zone is not a valid date/time

      e = shouldThrow { new DvDateTime(value: '20241017').toDate() }
      assert e instanceof PartialTemporalValueException
      assert e.value == '20241017'
      assert e.message == "value '20241017' has DAY precision, converting it to java.util.Date needs at least HOUR precision"
   }

   // ---- TemporalConverter ----

   void testConverterCanConvertAndProblemAreConsistent()
   {
      def cases = [
         ['2024-10-17',          Kind.DATE,      LocalDate, true],
         ['2024-10',             Kind.DATE,      LocalDate, false],
         ['10:30',               Kind.TIME,      LocalTime, true],
         ['2024-10-17T10',       Kind.DATE_TIME, Date,      true],
         ['2024-10-17',          Kind.DATE_TIME, Date,      false],
         ['2024-10-17',          Kind.TIME,      LocalTime, false], // the kind is not the one of the value
         ['10:30',               Kind.DATE,      LocalDate, false],
         [null,                  Kind.DATE,      LocalDate, false]
      ]

      cases.each { value, kind, target, expected ->
         assert TemporalConverter.canConvert(value, kind, target) == expected, "${value} ${kind} ${target}"
         assert (TemporalConverter.problem(value, kind, target) == null) == expected
      }
   }

   void testConverterConversionsThrowTheProblem()
   {
      def e = shouldThrow { TemporalConverter.toLocalDate('2024-10') }
      assert e.class == TemporalConverter.problem('2024-10', Kind.DATE, LocalDate).class
      assert e.message == TemporalConverter.problem('2024-10', Kind.DATE, LocalDate).message

      e = shouldThrow { TemporalConverter.toLocalTime('x') }
      assert e.class == TemporalConverter.problem('x', Kind.TIME, LocalTime).class

      e = shouldThrow { TemporalConverter.toDate('2024-10-17') }
      assert e.class == TemporalConverter.problem('2024-10-17', Kind.DATE_TIME, Date).class

      shouldFail(IllegalArgumentException) { TemporalConverter.canConvert('2024-10-17', Kind.DATE, null) }
   }

   void testNanosOfTheFraction()
   {
      assert TemporalConverter.nanos(null)         == 0
      assert TemporalConverter.nanos('')           == 0
      assert TemporalConverter.nanos('0')          == 0
      assert TemporalConverter.nanos('5')          == 500_000_000
      assert TemporalConverter.nanos('50')         == 500_000_000
      assert TemporalConverter.nanos('05')         == 50_000_000
      assert TemporalConverter.nanos('123456789')  == 123_456_789
      assert TemporalConverter.nanos('999999999')  == 999_999_999
      assert TemporalConverter.nanos('9999999999') == 999_999_999 // truncated
   }

   private Throwable shouldThrow(Closure c)
   {
      try { c() } catch (Throwable t) { return t }
      fail('it should have thrown')
   }
}
