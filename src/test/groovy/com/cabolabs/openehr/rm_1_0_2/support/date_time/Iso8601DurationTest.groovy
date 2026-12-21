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

   // ---- edge cases ----

   private static final String LONG_MAX      = String.valueOf(Long.MAX_VALUE)
   private static final String LONG_MAX_PLUS = new BigInteger(LONG_MAX).add(BigInteger.ONE).toString()

   void testZero()
   {
      ['P0D', 'PT0S', 'P0Y0M0W0DT0H0M0S', 'PT0.0S', '-P0D', '-PT0S'].each {
         assert Iso8601Duration.parse(it).toSeconds() == 0, it
         assert Iso8601Duration.parse(it).compareTo(Iso8601Duration.parse('PT0S')) == 0, it
      }

      // the sign is kept even if the duration is zero
      assert Iso8601Duration.parse('-PT0S').negative
      assert Iso8601Duration.parse('-PT0S').toString() == '-PT0S'
   }

   void testLeadingZeros()
   {
      assert Iso8601Duration.parse('P01D').days == 1
      assert Iso8601Duration.parse('PT007S').seconds == 7
      assert Iso8601Duration.parse('P0001Y').years == 1
      assert Iso8601Duration.parse('P01D').toString() == 'P01D' // the value is kept as written
   }

   void testFraction()
   {
      assert Iso8601Duration.parse('PT1.000S').toSeconds() == 1
      assert Iso8601Duration.parse('PT0.000000001S').toSeconds() == 0.000000001
      assert Iso8601Duration.parse('PT59.999S').seconds == 59.999
      assert Iso8601Duration.parse('PT1H0.5S').toSeconds() == 3600.5
      assert Iso8601Duration.parse('-PT0.5S').toSeconds() == -0.5
      assert Iso8601Duration.parse('PT0.1S').compareTo(Iso8601Duration.parse('PT0.10S')) == 0

      // fraction without integer part or without decimals
      assert !Iso8601Duration.isValid('PT.5S')
      assert !Iso8601Duration.isValid('PT5.S')
      assert !Iso8601Duration.isValid('PT1.2.3S')
      // fraction on any other component
      ['P1.5Y', 'P1.5M', 'P1.5W', 'P1.5D', 'PT1.5H', 'PT1.5M', 'P1.5DT1S', 'PT1.5M1S'].each {
         assert !Iso8601Duration.isValid(it), it
      }
   }

   void testLargestComponents()
   {
      ['Y', 'M', 'W', 'D'].each { designator ->
         assert Iso8601Duration.isValid('P'+ LONG_MAX + designator), designator
         assert !Iso8601Duration.isValid('P'+ LONG_MAX_PLUS + designator), designator
      }
      ['H', 'M'].each { designator ->
         assert Iso8601Duration.isValid('PT'+ LONG_MAX + designator), designator
         assert !Iso8601Duration.isValid('PT'+ LONG_MAX_PLUS + designator), designator
      }

      // seconds are a BigDecimal, no limit
      assert Iso8601Duration.isValid('PT'+ LONG_MAX_PLUS +'S')
      assert Iso8601Duration.parse('PT'+ LONG_MAX_PLUS +'S').toSeconds() == new BigDecimal(LONG_MAX_PLUS)
   }

   void testToSecondsDoesNotOverflow()
   {
      BigDecimal max = new BigDecimal(LONG_MAX)

      assert Iso8601Duration.parse('PT'+ LONG_MAX +'M').toSeconds() == max * 60
      assert Iso8601Duration.parse('PT'+ LONG_MAX +'H').toSeconds() == max * 3600
      assert Iso8601Duration.parse('P'+ LONG_MAX +'D').toSeconds() == max * DAY
      assert Iso8601Duration.parse('P'+ LONG_MAX +'W').toSeconds() == max * 7 * DAY
      assert Iso8601Duration.parse('P'+ LONG_MAX +'M').toSeconds() == max * TimeDefinitions.nominalDaysInMonth * DAY
      assert Iso8601Duration.parse('P'+ LONG_MAX +'Y').toSeconds() == max * TimeDefinitions.averageDaysInYear * DAY
      assert Iso8601Duration.parse('-P'+ LONG_MAX +'W').toSeconds() == -max * 7 * DAY

      assert Iso8601Duration.parse('PT'+ LONG_MAX +'H') > Iso8601Duration.parse('PT'+ LONG_MAX +'M')
   }

   void testMonthsAndMinutes()
   {
      // M is months before T and minutes after T
      def d = Iso8601Duration.parse('P1MT1M')
      assert d.months == 1
      assert d.minutes == 1
      assert d.toSeconds() == TimeDefinitions.nominalDaysInMonth * DAY + 60
   }

   void testWrongOrderOrRepeated()
   {
      ['P1M1Y', 'P1D1W', 'P1W1M', 'P1D1M', 'PT1M1H', 'PT1S1M', 'P1Y1Y', 'P1W1W', 'PT1H1H', 'PT1S1S',
       'P1DT1H1D', 'PTT1H', 'P1DTT1H', 'P1DT1HT1M', 'PP1D', 'P1DP'].each {
         assert !Iso8601Duration.isValid(it), it
      }
   }

   void testSign()
   {
      ['--P1D', '-+P1D', '+P1D', 'P-1D', 'P1D-', '-', 'PT-1H', '- P1D'].each {
         assert !Iso8601Duration.isValid(it), it
      }
   }

   void testWhitespaceAndOtherCharacters()
   {
      [' P1D', 'P1D ', '\tP1D', 'P1D\n', 'P\n1D', 'P 1D', 'P1 D', 'P1D\u0000',
       'P\uFF11D', // fullwidth digit one
       'P\u0661D', // arabic-indic digit one
       'P1d', 'p1D', 'Pt1H', 'P1DT1h', 'P1X', 'P1DT1X', 'P1,000D', 'P1_000D'].each {
         assert !Iso8601Duration.isValid(it), it.inspect()
      }
   }

   void testNegativeComparisons()
   {
      assert Iso8601Duration.parse('-P2D') < Iso8601Duration.parse('-P1D')
      assert Iso8601Duration.parse('-P1D') < Iso8601Duration.parse('P1D')
      assert Iso8601Duration.parse('-PT1H').compareTo(Iso8601Duration.parse('-PT60M')) == 0
      assert Iso8601Duration.parse('-P1W').compareTo(Iso8601Duration.parse('-P7D')) == 0
   }

   void testParseErrorMessages()
   {
      def e = shouldFail(IllegalArgumentException) { Iso8601Duration.parse('P1.5Y') }
      assert e == "'P1.5Y' is not a valid ISO 8601 duration"

      e = shouldFail(IllegalArgumentException) { Iso8601Duration.parse('P'+ LONG_MAX_PLUS +'D') }
      assert e.contains('a component is too large')

      e = shouldFail(IllegalArgumentException) { Iso8601Duration.parse(null) }
      assert e == 'Duration value is null'
   }
}
