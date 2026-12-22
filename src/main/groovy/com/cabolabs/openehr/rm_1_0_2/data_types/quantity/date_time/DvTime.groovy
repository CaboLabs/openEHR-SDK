package com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time

import com.cabolabs.openehr.temporal.TemporalConversionException
import com.cabolabs.openehr.temporal.TemporalConverter
import com.cabolabs.openehr.temporal.TemporalValue.Kind

import java.time.LocalTime

class DvTime extends DvTemporal {

   String value

   DvTime()
   {

   }

   DvTime(LocalTime time)
   {
      this.value = time.toString() // ISO time format
   }

   @Override
   public Number getMagnitude() {
      // TODO Auto-generated method stub
      return null;
   }

   @Override
   public int compareTo(Object o) {
      // TODO Auto-generated method stub
      return 0;
   }

   /**
    * Checks if the value can be converted to a java.time.LocalTime, call it before toLocalTime().
    * The value needs the hour: 10, 10:30, 10:30:45, 10:30:45.5 or 103045. It can't be converted only if it is not
    * a valid ISO 8601 time.
    */
   boolean canConvertToLocalTime()
   {
      TemporalConverter.canConvert(this.value, Kind.TIME, LocalTime)
   }

   // The reason why the value can't be converted (InvalidTemporalValueException or PartialTemporalValueException), null if it can. It is not thrown.
   TemporalConversionException toLocalTimeProblem()
   {
      TemporalConverter.problem(this.value, Kind.TIME, LocalTime)
   }

   /**
    * Converts the value to a java.time.LocalTime, it needs the hour. Call canConvertToLocalTime() before to know if it can be done.
    * It is the time of the day of the value, the minutes and seconds that are not in the value are 0, and the fraction
    * of the second is a decimal fraction (.5 is 500 ms). The time zone of the value, if it has one, is not used.
    *
    * @throws InvalidTemporalValueException if the value is not a valid ISO 8601 time
    */
   LocalTime toLocalTime()
   {
      TemporalConverter.toLocalTime(this.value)
   }
}
