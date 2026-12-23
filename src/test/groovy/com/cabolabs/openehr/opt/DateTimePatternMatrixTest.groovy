package com.cabolabs.openehr.opt

import com.cabolabs.openehr.opt.model.primitive.*
import groovy.util.GroovyTestCase

/**
 * All the ADL 1.4 date, time and date/time patterns against values of every precision (year, month,
 * day, hour, minute, second, decimals of the second, with and without time zone, extended and basic
 * formats), checking the valid and invalid combinations, plus the values that are not valid ISO 8601
 * for any pattern.
 *
 * The expectation for each combination is calculated here in a different way than the validator:
 * a pattern with R required components, O optional ones and F forbidden ones in that order (any
 * other order is not a valid pattern) allows the values that have between R and R+O components.
 */
class DateTimePatternMatrixTest extends GroovyTestCase {

   // ---- values by the number of components they have (year is 1 for dates and date/times, hour is 1 for times) ----

   static final Map DATE_VALUES = [
      1: ['2024'],
      2: ['2024-10'],
      3: ['2024-10-17', '20241017', '2024-02-29']
   ]

   static final Map TIME_VALUES = [
      1: ['10', '10Z', '10+02:00'],
      2: ['10:30', '1030', '10:30-03:00'],
      3: ['10:30:45', '103045', '10:30:45Z', '10:30:45.5', '10:30:45.123456+0530', '103045.5', '10:30:45.50', '10:30:45,5', '103045,25Z']
   ]

   static final Map DATE_TIME_VALUES = [
      1: ['2024'],
      2: ['2024-10'],
      3: ['2024-10-17', '20241017'],
      4: ['2024-10-17T10', '2024-10-17T10Z', '20241017T10'],
      5: ['2024-10-17T10:30', '2024-10-17T10:30+02:00', '20241017T1030'],
      6: ['2024-10-17T10:30:45', '2024-10-17T10:30:45Z', '2024-10-17T10:30:45.5', '2024-10-17T10:30:45.123456-03:00',
          '20241017T103045', '20241017T103045.5Z', '2024-10-17T10:30:45.123Z', '2024-10-17T10:30:45,123Z', '20210718T193321,704-0300']
   ]

   // not valid ISO 8601 (or not valid values of the type), invalid for any pattern
   static final List BAD_DATES = [
      '', 'garbage', '2024-1', '2024-13', '2024-02-30', '2023-02-29', ' 2024', '2024 ', '24-10-17', '2024/10/17', '202410',
      '2024-10-17T10:30', '2024-10-17Z', '10:30'
   ]

   static final List BAD_TIMES = [
      '', 'garbage', '1:30', '10:3', '24:00', '10:60', '10:30:60', '10.5', '10,5', 'T10:30', ' 10:30', '10:30:45Zjunk',
      '10:30:45+25:00', '2024-10-17', '2024-10-17T10:30'
   ]

   static final List BAD_DATE_TIMES = [
      '', 'garbage', '2024-10-17T', '2024-10-17 10:30', '2024-10-17T25:00', '2024-02-30T10:00', '2024-10-17T10:30:45,',
      '2024-10-17T10:30:45Zjunk', '20241017T10:30', '2024-10-17T1030', '202410', '2024-10T10:00', '2024-10-17T10:30:45+25:00',
      '2024-10-17Z', '10:30'
   ]


   // The values come in JSON with a dot, the comma is used in the openEHR XML, so the JSON schemas don't accept it
   static boolean jsonValue(String value)
   {
      !value.contains(',')
   }


   // ---- patterns: every combination of required (token), optional (??) and forbidden (XX) ----

   private static List combinations(List tokens)
   {
      List combos = [[]]
      tokens.each { token ->
         combos = combos.collectMany { c -> [token, '??', 'XX'].collect { c + [it] } }
      }
      return combos
   }

   // [required, optional] if the sequence of rules is R* O* F*, null if it is not a valid pattern
   static List ranges(List components)
   {
      def state = 0 // 0 required, 1 optional, 2 forbidden
      int required = 0, optional = 0
      for (int i = 0; i < components.size(); i++)
      {
         def rank = (components[i] == '??') ? 1 : (components[i] == 'XX' ? 2 : 0)
         if (rank < state) return null
         state = rank
         if (rank == 0) required++
         if (rank == 1) optional++
      }
      return [required, optional]
   }

   private void check(Closure make, String pattern, List range, Map values, List bad)
   {
      // case insensitive pattern letters
      [pattern, pattern.toUpperCase()].each { p ->
         def c = make(p)

         if (range == null)
         {
            // not a valid ADL pattern: nothing is valid
            (values.values().flatten() + bad).each { v ->
               def r = c.isValid(v)
               assert !r.isValid, "'${v}' with the invalid pattern '${p}' should not be valid"
               assert r.message.contains('is not a valid ADL')
            }
            return
         }

         int min = range[0], max = range[0] + range[1]

         values.each { components, list ->
            list.each { v ->
               def r = c.isValid(v)
               boolean expected = (components >= min && components <= max)
               assert r.isValid == expected, "'${v}' (${components} components) with pattern '${p}' (allows ${min} to ${max} components) should be ${expected ? 'valid' : 'invalid'}: ${r.message}"
               if (!expected) assert r.message
            }
         }

         bad.each { v ->
            def r = c.isValid(v)
            assert !r.isValid, "'${v}' should not be valid with pattern '${p}'"
            assert r.message.contains('is not a valid ISO 8601'), r.message
         }
      }
   }

   void testDatePatterns()
   {
      def patterns = combinations(['mm', 'dd'])
      assert patterns.size() == 9

      int valid_patterns = 0
      patterns.each { comps ->
         // the year is always required
         def range = ranges(['yyyy'] + comps)
         if (range) valid_patterns++
         check({ new CDate(pattern: it) }, 'yyyy-'+ comps.join('-'), range, DATE_VALUES, BAD_DATES)
      }

      // yyyy-mm-dd, yyyy-mm-??, yyyy-mm-XX, yyyy-??-??, yyyy-??-XX, yyyy-XX-XX
      assert valid_patterns == 6
   }

   void testTimePatterns()
   {
      def patterns = combinations(['hh', 'mm', 'ss'])
      assert patterns.size() == 27

      int valid_patterns = 0
      patterns.each { comps ->
         def range = ranges(comps)
         if (range) valid_patterns++
         check({ new CTime(pattern: it) }, comps.join(':'), range, TIME_VALUES, BAD_TIMES)
      }

      // R*O*F* over 3 components
      assert valid_patterns == 10
   }

   void testDateTimePatterns()
   {
      def patterns = combinations(['mm', 'dd', 'hh', 'mm', 'ss'])
      assert patterns.size() == 243

      int valid_patterns = 0
      patterns.each { comps ->
         def range = ranges(['yyyy'] + comps)
         if (range) valid_patterns++
         check({ new CDateTime(pattern: it) }, 'yyyy-'+ comps[0] +'-'+ comps[1] +'T'+ comps[2] +':'+ comps[3] +':'+ comps[4], range, DATE_TIME_VALUES, BAD_DATE_TIMES)
      }

      // R*O*F* over 5 components after the required year
      assert valid_patterns == 21
   }

   // no pattern: any valid value, every precision
   void testNoPattern()
   {
      [null, ''].each { p ->
         [[new CDate(pattern: p), DATE_VALUES, BAD_DATES],
          [new CTime(pattern: p), TIME_VALUES, BAD_TIMES],
          [new CDateTime(pattern: p), DATE_TIME_VALUES, BAD_DATE_TIMES]].each { c, values, bad ->
            values.values().flatten().each { v -> assert c.isValid(v).isValid, "'${v}' should be valid with no pattern" }
            bad.each { v -> assert !c.isValid(v).isValid, "'${v}' should not be valid with no pattern" }
         }
      }
   }

   // the patterns of the OPT are not always trimmed
   void testPatternWithSpaces()
   {
      assert new CDate(pattern: ' yyyy-mm-?? ').isValid('2024-10').isValid
      assert !new CDate(pattern: ' yyyy-mm-?? ').isValid('2024').isValid
   }
}
