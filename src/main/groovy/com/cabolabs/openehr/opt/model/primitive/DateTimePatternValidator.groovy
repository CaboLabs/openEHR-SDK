package com.cabolabs.openehr.opt.model.primitive

import com.cabolabs.openehr.opt.model.validation.ValidationResult

import com.cabolabs.openehr.temporal.InvalidTemporalValueException
import com.cabolabs.openehr.temporal.Iso8601Parser

import java.util.regex.Matcher

/**
 * Validates ISO 8601 date, time and date/time values against ADL 1.4 date/time patterns
 * (C_DATE.pattern, C_TIME.pattern, C_DATE_TIME.pattern).
 *
 * Each component of an ADL pattern after the year can be:
 *  - required:  yyyy, mm, dd, hh, mm, ss (letters, case insensitive)
 *  - optional:  ??
 *  - forbidden: XX
 * e.g. 'yyyy-mm-??' allows a full date or a date without the day, and 'yyyy-??-XX' allows
 * a year or a year and month, but never the day.
 *
 * When there is no pattern (null or empty), any valid ISO 8601 value is allowed, including
 * partial values (e.g. '2024' or '2024-10' for a date, '10' or '10:30' for a time). That is the
 * constraint used for date/time nodes that the OPT doesn't constrain (e.g. injected by complete()).
 *
 * The value is parsed by Iso8601Parser, that checks it is a valid ISO 8601 value in its whole
 * (see its documentation for the supported formats), then the components present in the value
 * are checked against the pattern. The time zone and the decimals of the second are not
 * constrained by the pattern.
 */
class DateTimePatternValidator {

   static final String REQUIRED  = 'required'
   static final String OPTIONAL  = 'optional'
   static final String FORBIDDEN = 'forbidden'

   // ADL 1.4 patterns, the year is always required
   private static final def DATE_PATTERN      = ~/(?i)^yyyy-(mm|\?\?|XX)-(dd|\?\?|XX)$/
   private static final def TIME_PATTERN      = ~/(?i)^(hh|\?\?|XX):(mm|\?\?|XX):(ss|\?\?|XX)$/
   private static final def DATE_TIME_PATTERN = ~/(?i)^yyyy-(mm|\?\?|XX)-(dd|\?\?|XX)T(hh|\?\?|XX):(mm|\?\?|XX):(ss|\?\?|XX)$/

   static ValidationResult validateDate(String value, String pattern)
   {
      List rules = rulesFor(pattern, DATE_PATTERN, [REQUIRED, OPTIONAL, OPTIONAL])
      if (rules == null) return unsupportedPattern(pattern, 'date')

      try
      {
         return check(value, pattern, Iso8601Parser.parseDate(value).components.take(3), rules, 'date')
      }
      catch (InvalidTemporalValueException e)
      {
         return new ValidationResult(isValid: false, message: e.message)
      }
   }

   static ValidationResult validateTime(String value, String pattern)
   {
      List rules = rulesFor(pattern, TIME_PATTERN, [REQUIRED, OPTIONAL, OPTIONAL])
      if (rules == null) return unsupportedPattern(pattern, 'time')

      try
      {
         // the time components are the last 3 of the 6 components: hour, minute, second
         return check(value, pattern, Iso8601Parser.parseTime(value).components.drop(3), rules, 'time')
      }
      catch (InvalidTemporalValueException e)
      {
         return new ValidationResult(isValid: false, message: e.message)
      }
   }

   static ValidationResult validateDateTime(String value, String pattern)
   {
      List rules = rulesFor(pattern, DATE_TIME_PATTERN, [REQUIRED, OPTIONAL, OPTIONAL, OPTIONAL, OPTIONAL, OPTIONAL])
      if (rules == null) return unsupportedPattern(pattern, 'datetime')

      try
      {
         return check(value, pattern, Iso8601Parser.parseDateTime(value).components, rules, 'datetime')
      }
      catch (InvalidTemporalValueException e)
      {
         return new ValidationResult(isValid: false, message: e.message)
      }
   }

   /**
    * Rules (required/optional/forbidden) for each component of the pattern, the year is always
    * required. Returns the defaults for an empty pattern and null for an unsupported pattern.
    */
   static List rulesFor(String pattern, def regex, List defaults)
   {
      if (!pattern?.trim()) return defaults

      Matcher m = (pattern.trim() =~ regex)
      if (!m.matches()) return null

      List rules = [REQUIRED] // year
      for (int i = 1; i <= m.groupCount(); i++)
      {
         rules << rule(m.group(i))
      }

      // time patterns don't have the year
      if (regex.is(TIME_PATTERN)) rules = rules.drop(1)

      // a component can't be required after an optional or forbidden one, and nothing can be
      // allowed after a forbidden one, since ISO 8601 partial values only omit the lower components
      for (int i = 1; i < rules.size(); i++)
      {
         if (rules[i] == REQUIRED && rules[i-1] != REQUIRED) return null
         if (rules[i] != FORBIDDEN && rules[i-1] == FORBIDDEN) return null
      }

      return rules
   }

   private static String rule(String component)
   {
      if (component == '??') return OPTIONAL
      if (component.equalsIgnoreCase('XX')) return FORBIDDEN
      return REQUIRED
   }

   private static ValidationResult check(String value, String pattern, List components, List rules, String kind)
   {
      for (int i = 0; i < rules.size(); i++)
      {
         if (rules[i] == REQUIRED && components[i] == null)
         {
            return new ValidationResult(isValid: false, message: "value '${value}' is missing components required by the ${kind} pattern '${pattern}'")
         }
         if (rules[i] == FORBIDDEN && components[i] != null)
         {
            return new ValidationResult(isValid: false, message: "value '${value}' has components not allowed by the ${kind} pattern '${pattern}'")
         }
      }

      return new ValidationResult(isValid: true)
   }

   private static ValidationResult unsupportedPattern(String pattern, String kind)
   {
      return new ValidationResult(isValid: false, message: "the ${kind} pattern '${pattern}' is not a valid ADL ${kind} pattern")
   }
}
