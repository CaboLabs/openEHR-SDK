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
}
