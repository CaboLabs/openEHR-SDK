package com.cabolabs.openehr.temporal

import com.cabolabs.openehr.temporal.TemporalValue.Kind
import com.cabolabs.openehr.temporal.TemporalValue.Precision
import groovy.util.GroovyTestCase

/**
 * The ISO 8601 parser that is shared by the validation of C_DATE, C_TIME and C_DATE_TIME.
 * The values come from JSON, so the decimal separator is always a dot.
 */
class Iso8601ParserTest extends GroovyTestCase {

   private void invalid(Kind kind, List values)
   {
      values.each { v ->
         InvalidTemporalValueException e = null
         try
         {
            Iso8601Parser.parse(v, kind)
         }
         catch (InvalidTemporalValueException ex)
         {
            e = ex
         }
         assert e != null, "'${v}' should not be a valid ${kind}"
         assert e.value == v
         assert e.kind == kind
         assert e.message.contains('is not a valid ISO 8601')
      }
   }

   // ---- dates ----

   void testDatePrecisions()
   {
      def y = Iso8601Parser.parseDate('2024')
      assert y.kind == Kind.DATE
      assert y.precision == Precision.YEAR
      assert y.components == [2024, null, null, null, null, null]

      def m = Iso8601Parser.parseDate('2024-10')
      assert m.precision == Precision.MONTH
      assert m.year == 2024 && m.month == 10 && m.day == null

      def d = Iso8601Parser.parseDate('2024-10-17')
      assert d.precision == Precision.DAY
      assert d.components == [2024, 10, 17, null, null, null]
      assert !d.basic
      assert !d.hasTimeZone()
   }

   void testDateBasic()
   {
      def d = Iso8601Parser.parseDate('20241017')
      assert d.precision == Precision.DAY
      assert d.basic
      assert d.components == [2024, 10, 17, null, null, null]

      // the same in both formats is reported as extended
      assert !Iso8601Parser.parseDate('2024').basic
   }

   void testDateLeapYears()
   {
      assert Iso8601Parser.parseDate('2024-02-29').day == 29
      assert Iso8601Parser.parseDate('2000-02-29').day == 29
      invalid(Kind.DATE, ['2023-02-29', '1900-02-29'])
   }

   void testDateInvalid()
   {
      invalid(Kind.DATE, [
         null, '', ' ', 'garbage', '2024-1', '2024-10-1', '24-10-17', '2024-13', '2024-00', '2024-10-00', '2024-10-32',
         '2024-04-31', '2024-02-30', ' 2024', '2024 ', '2024-10-17 ', '2024/10/17', '2024-1017', '202410-17',
         '202410', // YYYYMM in the basic format is not ISO 8601
         '2024-10-17T10:30', '2024-10-17Z', '+2024', '2024-W42', '2024-291'
      ])
   }

   // ---- times ----

   void testTimePrecisions()
   {
      def h = Iso8601Parser.parseTime('10')
      assert h.kind == Kind.TIME
      assert h.precision == Precision.HOUR
      assert h.components == [null, null, null, 10, null, null]

      def m = Iso8601Parser.parseTime('10:30')
      assert m.precision == Precision.MINUTE
      assert m.minute == 30

      def s = Iso8601Parser.parseTime('10:30:45')
      assert s.precision == Precision.SECOND
      assert s.components == [null, null, null, 10, 30, 45]
      assert s.fraction == null
      assert !s.hasTimeZone()
   }

   void testTimeFraction()
   {
      assert Iso8601Parser.parseTime('10:30:45.5').fraction == '5'
      assert Iso8601Parser.parseTime('10:30:45.5').precision == Precision.FRACTION
      assert Iso8601Parser.parseTime('10:30:45.50').fraction == '50' // as written
      assert Iso8601Parser.parseTime('10:30:45.123456789012').fraction == '123456789012'
      assert Iso8601Parser.parseTime('103045.25').fraction == '25'
   }

   // the comma is the preferred decimal separator in ISO 8601 and it is used in the openEHR XML
   void testFractionWithComma()
   {
      def t = Iso8601Parser.parseTime('10:30:45,5')
      assert t.fraction == '5'
      assert t.precision == Precision.FRACTION

      def dt = Iso8601Parser.parseDateTime('20210718T193321,704-0300')
      assert dt.components == [2021, 7, 18, 19, 33, 21]
      assert dt.fraction == '704'
      assert dt.zone == '-0300'
      assert dt.basic

      assert Iso8601Parser.parseDateTime('2024-10-17T10:30:45,123Z').fraction == '123'
   }

   void testTimeZone()
   {
      ['Z', '+02:00', '-03:00', '+0530', '+02', '-00:00'].each { z ->
         def t = Iso8601Parser.parseTime('10:30:45'+ z)
         assert t.zone == z
         assert t.hasTimeZone()
         assert t.second == 45
      }

      assert Iso8601Parser.parseTime('10Z').zone == 'Z' // zone with reduced precision
      assert Iso8601Parser.parseTime('10:30:45.5+02:00').zone == '+02:00'
   }

   void testTimeBasic()
   {
      def t = Iso8601Parser.parseTime('103045')
      assert t.basic
      assert t.components == [null, null, null, 10, 30, 45]
      assert Iso8601Parser.parseTime('1030').basic
      assert Iso8601Parser.parseTime('103045.5Z').basic
      assert !Iso8601Parser.parseTime('10:30:45').basic
   }

   void testTimeInvalid()
   {
      invalid(Kind.TIME, [
         null, '', 'garbage', '1', '1:30', '10:3', '10:30:4', '24:00', '24:00:00', '25:00', '10:60', '10:30:60', // leap seconds are not supported
         '10.5', '10,5', '10:30.5', // decimals only on the seconds
         '10:30:45.', '10:30:45.5.5', 'T10:30', ' 10:30', '10:30 ', '10:30:45Zjunk', '10:30:45+25:00', '10:30:45+02:60',
         '10:30:45+2', '10:30:45 +02:00', '10:3000', '1030:45', '10:30:45+02:00:00', '2024-10-17T10:30'
      ])
   }

   // ---- date times ----

   void testDateTimePrecisions()
   {
      [
         '2024': Precision.YEAR, '2024-10': Precision.MONTH, '2024-10-17': Precision.DAY,
         '2024-10-17T10': Precision.HOUR, '2024-10-17T10:30': Precision.MINUTE,
         '2024-10-17T10:30:45': Precision.SECOND, '2024-10-17T10:30:45.1': Precision.FRACTION,
         '20241017': Precision.DAY, '20241017T10': Precision.HOUR, '20241017T1030': Precision.MINUTE,
         '20241017T103045': Precision.SECOND, '20241017T103045.123': Precision.FRACTION
      ].each { value, precision ->
         def dt = Iso8601Parser.parseDateTime(value)
         assert dt.kind == Kind.DATE_TIME
         assert dt.precision == precision, value
      }
   }

   void testDateTimeComponents()
   {
      def dt = Iso8601Parser.parseDateTime('2024-10-17T10:30:45.123+02:00')
      assert dt.components == [2024, 10, 17, 10, 30, 45]
      assert dt.fraction == '123'
      assert dt.zone == '+02:00'
      assert !dt.basic

      dt = Iso8601Parser.parseDateTime('20241017T103045.5Z')
      assert dt.components == [2024, 10, 17, 10, 30, 45]
      assert dt.fraction == '5'
      assert dt.zone == 'Z'
      assert dt.basic

      // like a JavaScript Date.toISOString()
      dt = Iso8601Parser.parseDateTime('2024-10-17T10:30:45.123Z')
      assert dt.precision == Precision.FRACTION
      assert dt.hasTimeZone()
   }

   void testDateTimeInvalid()
   {
      invalid(Kind.DATE_TIME, [
         null, '', 'garbage', '2024-10-17T', '2024-10-17T1', '2024-10-17 10:30', '2024-10-17t10:30', '2024-10-17T25:00', '2024-10-17T24:00:00',
         '2024-10-17T10:60', '2024-10-17T10:30:60', '2024-02-30T10:00', '2023-02-29T10:00', '2024-13-01T10:00',
         '2024-10-17T10:30:45.', '2024-10-17T10:30:45,', '2024-10-17T10.5', '2024-10-17T10:30.5',
         '2024-10-17T10:30:45Zjunk', '2024-10-17T10:30:45+25:00', '2024-10-17T10:30:45 ', ' 2024-10-17T10:30:45',
         '20241017T10:30', '2024-10-17T1030', '2024-1017T10:30', '202410', '202410T1030', '2024-10T10:00', '2024T10:00',
         '2024-10-17Z', '2024Z', '2024-10-17T10:30:45+2', '10:30:45'
      ])
   }

   // ---- parse(value, kind) ----

   void testParseByKind()
   {
      assert Iso8601Parser.parse('2024-10', Kind.DATE).kind == Kind.DATE
      assert Iso8601Parser.parse('10:30', Kind.TIME).kind == Kind.TIME
      assert Iso8601Parser.parse('2024-10-17T10', Kind.DATE_TIME).kind == Kind.DATE_TIME

      // a value of another kind is not valid
      invalid(Kind.DATE, ['10:30', '2024-10-17T10:30'])
      invalid(Kind.TIME, ['2024-10-17'])
      invalid(Kind.DATE_TIME, ['10:30'])
   }

   void testExceptionMessages()
   {
      assert shouldFail(InvalidTemporalValueException) { Iso8601Parser.parseDate('x') } == "value 'x' is not a valid ISO 8601 date"
      assert shouldFail(InvalidTemporalValueException) { Iso8601Parser.parseTime('x') } == "value 'x' is not a valid ISO 8601 time"
      assert shouldFail(InvalidTemporalValueException) { Iso8601Parser.parseDateTime('x') } == "value 'x' is not a valid ISO 8601 datetime"
   }
}
