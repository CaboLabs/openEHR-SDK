package com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time

import com.cabolabs.openehr.rm_1_0_2.data_types.quantity.DvAmount
import com.cabolabs.openehr.rm_1_0_2.support.date_time.Iso8601Duration

/**
 * The value is an ISO 8601 duration, see Iso8601Duration for the accepted syntax.
 */
class DvDuration extends DvAmount {

   String value

   /**
    * DV_DURATION.Value_valid: true if the value is a valid ISO 8601 duration, see Iso8601Duration for the rules.
    */
   static boolean isValid(String value)
   {
      return Iso8601Duration.isValid(value)
   }

   /**
    * Parses the value.
    * @throws IllegalArgumentException if the value is not a valid ISO 8601 duration.
    */
   Iso8601Duration toIso8601Duration()
   {
      return Iso8601Duration.parse(this.value)
   }

   /**
    * Compares the magnitudes, see getMagnitude() for how years and months are counted.
    * @throws IllegalArgumentException if o is not a DvDuration or one of the values is not a valid duration.
    */
   @Override
   int compareTo(Object o)
   {
      if (!(o instanceof DvDuration))
      {
         throw new IllegalArgumentException("Can't compare "+ o?.getClass() +" to DvDuration")
      }

      return this.getMagnitude() <=> ((DvDuration)o).getMagnitude()
   }

   /**
    * Number of seconds of the duration, negative for a negative duration. Years and months use the average lengths
    * from TimeDefinitions (365.2425 and 30.436875 days), see Iso8601Duration.toSeconds().
    * @throws IllegalArgumentException if the value is not a valid ISO 8601 duration.
    */
   @Override
   Number getMagnitude()
   {
      return this.toIso8601Duration().toSeconds()
   }

   @Override
   DvAmount negative()
   {
      return null
   }

   @Override
   DvAmount plus(DvAmount e)
   {
      return null
   }

   @Override
   DvAmount minus(DvAmount e)
   {
      return null
   }


}
