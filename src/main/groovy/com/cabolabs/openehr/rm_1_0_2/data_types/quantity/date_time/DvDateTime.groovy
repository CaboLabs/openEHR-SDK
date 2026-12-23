package com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time

import java.text.SimpleDateFormat
import com.cabolabs.openehr.temporal.TemporalConversionException
import com.cabolabs.openehr.temporal.TemporalConverter
import com.cabolabs.openehr.temporal.TemporalValue.Kind

import java.time.ZoneId

class DvDateTime extends DvTemporal {

   String value

   // Prevents groovy.lang.GroovyRuntimeException: Could not find named-arg compatible constructor with the second constructor
   DvDateTime()
   {

   }

   DvDateTime(Date date)
   {
      SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX"); // ISO date format
      this.value = formatter.format(date)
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
    * Checks if the value can be converted to a java.util.Date, call it before toDate().
    * The value needs the year, the month, the day and the hour, e.g. 2024-10-17T10 or 20241017T1030, the minutes and
    * seconds that are not in the value are 0. It can't be converted if it is not a valid ISO 8601 date/time or if it
    * is a partial date/time without the hour (2024, 2024-10, 2024-10-17).
    */
   boolean canConvertToDate()
   {
      TemporalConverter.canConvert(this.value, Kind.DATE_TIME, Date)
   }

   /**
    * The reason why the value can't be converted to a java.util.Date (InvalidTemporalValueException or
    * PartialTemporalValueException), null if it can be converted. The exception is not thrown.
    */
   TemporalConversionException toDateProblem()
   {
      TemporalConverter.problem(this.value, Kind.DATE_TIME, Date)
   }

   /**
    * Converts the value to a java.util.Date, it needs the year, the month, the day and the hour. Call canConvertToDate()
    * before to know if it can be done. The fraction of the second is a decimal fraction (.5 is 500 ms).
    * A value with time zone (Z, +02:00) is converted to its instant, a value without time zone is
    * interpreted in the default time zone of the JVM, use toDate(ZoneId) to set the time zone.
    *
    * @throws InvalidTemporalValueException if the value is not a valid ISO 8601 date/time
    * @throws PartialTemporalValueException if the value doesn't have the date and the hour
    */
   Date toDate()
   {
      TemporalConverter.toDate(this.value)
   }

   /**
    * Same as toDate(), with the same needs and exceptions (canConvertToDate() tells if it can be done), but the value
    * without time zone is interpreted in the given zone. The zone is not used if the value has a time zone.
    * If zone is null the default time zone of the JVM is used.
    */
   Date toDate(ZoneId zone)
   {
      TemporalConverter.toDate(this.value, zone)
   }
}
