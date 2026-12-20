package com.cabolabs.openehr.rm_1_0_2.support.date_time

import groovy.util.GroovyTestCase

class Iso8601DurationTest extends GroovyTestCase {

   private static final BigDecimal DAY = 86400

   void testValid()
   {
      [
         'P1Y2M3DT4H5M6S',
         'P2W',
         'PT0.5S',
         'PT36H',
         'P1Y',
         'P0D',
         'PT0S',
         'PT1M',        // minutes, not months
         'P1M',         // months
         'P2W3D',       // openEHR: W mixed with other designators
         'P1Y2M3W4DT5H',
         '-P3M',        // openEHR: negative duration
         '-PT1.25S',
         'PT10.123456789S'
      ].each {
         assert Iso8601Duration.isValid(it), it
      }
   }

   void testInvalid()
   {
      [
         null,
         '',
         'P',
         'PT',
         '-P',
         '-PT',
         'P1YT',        // T without a time component
         'PT5',         // number without designator
         '1Y',          // no P
         'P1.5Y2M',     // fraction only on seconds
         'P1.5Y',
         'PT1.5H',
         'PT1.5M',
         'PT0,5S',      // only '.' as decimal sign
         'PT.5S',
         'PT1.S',
         'P1D2Y',       // wrong order
         'PT1S2M',
         'P1H',         // time designator in the date part
         'PT1D',        // date designator in the time part
         'P1W1W',
         '+P1D',
         'p1d',
         ' P1D',
         'P1D ',
         'P-1D',
         'P0001-02-03T04:05:06', // ISO 8601 alternative format is not supported by openEHR
         'P99999999999999999999Y' // too large
      ].each {
         assert !Iso8601Duration.isValid(it), String.valueOf(it)
      }
   }

   void testParseThrows()
   {
      shouldFail(IllegalArgumentException) { Iso8601Duration.parse('P') }
      shouldFail(IllegalArgumentException) { Iso8601Duration.parse(null) }
   }

   void testComponents()
   {
      def d = Iso8601Duration.parse('P1Y2M3W4DT5H6M7.5S')
      assert !d.negative
      assert d.years   == 1
      assert d.months  == 2
      assert d.weeks   == 3
      assert d.days    == 4
      assert d.hours   == 5
      assert d.minutes == 6
      assert d.seconds == 7.5
      assert d.toString() == 'P1Y2M3W4DT5H6M7.5S'

      def m = Iso8601Duration.parse('PT1M')
      assert m.minutes == 1
      assert m.months  == 0

      def n = Iso8601Duration.parse('-P3M')
      assert n.negative
      assert n.months == 3

      // not normalized
      assert Iso8601Duration.parse('PT36H').hours == 36
   }

   void testToSeconds()
   {
      assert Iso8601Duration.parse('PT0.5S').toSeconds() == 0.5
      assert Iso8601Duration.parse('PT1H1M1S').toSeconds() == 3661
      assert Iso8601Duration.parse('PT36H').toSeconds() == 36 * 3600
      assert Iso8601Duration.parse('P1D').toSeconds() == DAY
      assert Iso8601Duration.parse('P2W').toSeconds() == 14 * DAY
      assert Iso8601Duration.parse('P2W3D').toSeconds() == 17 * DAY
      assert Iso8601Duration.parse('-P1DT1S').toSeconds() == -(DAY + 1)

      // average lengths from TimeDefinitions
      assert Iso8601Duration.parse('P1Y').toSeconds() == TimeDefinitions.averageDaysInYear * DAY
      assert Iso8601Duration.parse('P1M').toSeconds() == TimeDefinitions.nominalDaysInMonth * DAY
      assert Iso8601Duration.parse('-P3M').toSeconds() == -3 * TimeDefinitions.nominalDaysInMonth * DAY
   }

   void testCompareTo()
   {
      assert Iso8601Duration.parse('PT36H') > Iso8601Duration.parse('P1D')
      assert Iso8601Duration.parse('PT24H').compareTo(Iso8601Duration.parse('P1D')) == 0
      assert Iso8601Duration.parse('P1W').compareTo(Iso8601Duration.parse('P7D')) == 0
      assert Iso8601Duration.parse('-P1D') < Iso8601Duration.parse('PT0S')
      // 12 * 30.436875 = 365.2425
      assert Iso8601Duration.parse('P1Y').compareTo(Iso8601Duration.parse('P12M')) == 0
      assert Iso8601Duration.parse('P1M') > Iso8601Duration.parse('P30D')
   }
}
