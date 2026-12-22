package com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time

import groovy.util.GroovyTestCase
import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.DvCount

class DvDurationTest extends GroovyTestCase {

   void testIsValid()
   {
      assert DvDuration.isValid('P1Y2M3DT4H5M6S')
      assert DvDuration.isValid('-P2W3D')
      assert !DvDuration.isValid('P')
      assert !DvDuration.isValid(null)
   }

   void testMagnitude()
   {
      assert new DvDuration(value: 'PT1H').magnitude == 3600
      assert new DvDuration(value: 'PT0.5S').magnitude == 0.5
      assert new DvDuration(value: '-P1D').magnitude == -86400
   }

   void testMagnitudeInvalidValue()
   {
      shouldFail(IllegalArgumentException) { new DvDuration(value: 'P1.5Y2M').magnitude }
      shouldFail(IllegalArgumentException) { new DvDuration().magnitude }
   }

   void testCompareTo()
   {
      // DV_ORDERED doesn't implement Comparable, so compareTo is called directly, not with < or >
      assert new DvDuration(value: 'PT36H').compareTo(new DvDuration(value: 'P1D')) > 0
      assert new DvDuration(value: 'P1D').compareTo(new DvDuration(value: 'PT36H')) < 0
      assert new DvDuration(value: 'PT24H').compareTo(new DvDuration(value: 'P1D')) == 0
      assert new DvDuration(value: '-PT1S').compareTo(new DvDuration(value: 'PT0S')) < 0
   }

   void testCompareToOtherType()
   {
      shouldFail(IllegalArgumentException) { new DvDuration(value: 'P1D').compareTo(new DvCount(magnitude: 1)) }
      shouldFail(IllegalArgumentException) { new DvDuration(value: 'P1D').compareTo(null) }
   }

   // ---- edge cases ----

   void testIsValidEdgeCases()
   {
      assert DvDuration.isValid('P0D')
      assert DvDuration.isValid('-PT0S')
      assert DvDuration.isValid('P'+ Long.MAX_VALUE +'D')
      assert !DvDuration.isValid('')
      assert !DvDuration.isValid(' P1D')
      assert !DvDuration.isValid('PT0,5S') // only '.' as the decimal sign
   }

   void testMagnitudeEdgeCases()
   {
      assert new DvDuration(value: 'P0D').magnitude == 0
      assert new DvDuration(value: '-PT0S').magnitude == 0
      assert new DvDuration(value: 'P1Y').magnitude == 365.2425 * 86400
      assert new DvDuration(value: 'P1M').magnitude == 30.436875 * 86400
      assert new DvDuration(value: 'P1W').magnitude == 7 * 86400
      assert new DvDuration(value: 'PT1.000S').magnitude == 1
      assert new DvDuration(value: 'PT1H').magnitude instanceof BigDecimal
   }

   void testToIso8601Duration()
   {
      def d = new DvDuration(value: '-P1Y2M3W4DT5H6M7.5S').toIso8601Duration()
      assert d.negative
      assert [d.years, d.months, d.weeks, d.days, d.hours, d.minutes] == [1, 2, 3, 4, 5, 6]
      assert d.seconds == 7.5

      shouldFail(IllegalArgumentException) { new DvDuration(value: 'PT').toIso8601Duration() }
   }

   void testCompareToEdgeCases()
   {
      def d = new DvDuration(value: 'P1D')
      assert d.compareTo(d) == 0
      assert new DvDuration(value: 'P1W').compareTo(new DvDuration(value: 'P7D')) == 0
      assert new DvDuration(value: 'P1Y').compareTo(new DvDuration(value: 'P12M')) == 0
      assert new DvDuration(value: 'P1M').compareTo(new DvDuration(value: 'P30D')) > 0
      assert new DvDuration(value: '-P2D').compareTo(new DvDuration(value: '-P1D')) < 0
      assert new DvDuration(value: 'PT0.1S').compareTo(new DvDuration(value: 'PT0.10S')) == 0
   }

   void testCompareToInvalidValues()
   {
      // invalid value on either side
      shouldFail(IllegalArgumentException) { new DvDuration(value: 'P').compareTo(new DvDuration(value: 'P1D')) }
      shouldFail(IllegalArgumentException) { new DvDuration(value: 'P1D').compareTo(new DvDuration(value: 'P')) }
      shouldFail(IllegalArgumentException) { new DvDuration(value: 'P1D').compareTo(new DvDuration()) }
   }
}
