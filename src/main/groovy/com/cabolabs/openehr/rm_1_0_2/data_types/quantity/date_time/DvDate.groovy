package com.cabolabs.openehr.rm_1_0_2.data_types.quantity.date_time

import com.cabolabs.openehr.temporal.TemporalConversionException
import com.cabolabs.openehr.temporal.TemporalConverter
import com.cabolabs.openehr.temporal.TemporalValue.Kind

import java.text.SimpleDateFormat
import java.time.LocalDate

class DvDate extends DvTemporal {

   String value

   // Prevents groovy.lang.GroovyRuntimeException: Could not find named-arg compatible constructor with the second constructor
   DvDate()
   {

   }

   DvDate(Date date)
   {
      SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd"); // ISO date format
      this.value = formatter.format(date)
   }

   DvDate(LocalDate date)
   {
      this.value = date.toString() // ISO date format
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
    * Checks if the value can be converted to a java.time.LocalDate, call it before toLocalDate().
    * The value needs the year, the month and the day: 2024-10-17 or 20241017. It can't be converted if it is
    * not a valid ISO 8601 date or if it is a partial date (2024, 2024-10).
    */
   boolean canConvertToLocalDate()
   {
      TemporalConverter.canConvert(this.value, Kind.DATE, LocalDate)
   }

   // The reason why the value can't be converted (InvalidTemporalValueException or PartialTemporalValueException), null if it can. It is not thrown.
   TemporalConversionException toLocalDateProblem()
   {
      TemporalConverter.problem(this.value, Kind.DATE, LocalDate)
   }

   /**
    * Converts the value to a java.time.LocalDate, it needs the year, the month and the day.
    * Call canConvertToLocalDate() before to know if it can be done.
    *
    * @throws InvalidTemporalValueException if the value is not a valid ISO 8601 date
    * @throws PartialTemporalValueException if the value is a partial date (2024, 2024-10)
    */
   LocalDate toLocalDate()
   {
      TemporalConverter.toLocalDate(this.value)
   }
}
