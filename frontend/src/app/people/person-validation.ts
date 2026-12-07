import { ErrorField, FieldErrorCode } from './api-types';

export const MAX_LENGTH = 50;

/** Field values as typed in the form (strings only; the date inputs hold `yyyy-MM-dd` or ''). */
export type FormValues = Record<ErrorField, string>;

/**
 * Blank means every code point is `Character.isWhitespace` in Java, because the backend uses `String.isBlank()`.
 * Not `trim()`: JavaScript treats U+00A0, U+2007, U+202F and U+FEFF as blank (Java does not) and U+001C-U+001F as not blank (Java does).
 */
const JAVA_WHITESPACE_RANGES: readonly (readonly [number, number])[] = [
  [0x0009, 0x000d],
  [0x001c, 0x0020],
  [0x1680, 0x1680],
  [0x2000, 0x2006],
  [0x2008, 0x200a],
  [0x2028, 0x2029],
  [0x205f, 0x205f],
  [0x3000, 0x3000],
];
const isJavaWhitespace = (codePoint: number) => JAVA_WHITESPACE_RANGES.some(([from, to]) => codePoint >= from && codePoint <= to);
export const isBlank = (value: string) => Array.from(value).every((char) => isJavaWhitespace(char.codePointAt(0) ?? 0));
/** Length in Unicode code points (not UTF-16 units), like the backend. */
const codePoints = (value: string) => Array.from(value).length;

/**
 * Client check of one field: required, length and date order only (never trims, never rejects anything else).
 * Blank is checked before length, as in the backend.
 */
export function validateField(field: ErrorField, values: FormValues): FieldErrorCode | null {
  switch (field) {
    case 'name':
    case 'surname': {
      const value = values[field];
      if (isBlank(value)) return 'REQUIRED';
      return codePoints(value) > MAX_LENGTH ? 'TOO_LONG' : null;
    }
    case 'dateOfBirth': {
      const birth = values.dateOfBirth;
      if (birth === '') return 'REQUIRED';
      const death = values.dateOfDeath;
      // ISO dates compare correctly as strings; equal dates pass; skipped when death is empty.
      return death !== '' && birth > death ? 'DATE_OF_BIRTH_AFTER_DATE_OF_DEATH' : null;
    }
    case 'dateOfDeath':
      return null;
  }
}
