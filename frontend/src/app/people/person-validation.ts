import { ErrorField, FieldErrorCode } from './api-types';

export const MAX_LENGTH = 50;

/** Field values as typed in the form (strings only; the date inputs hold `yyyy-MM-dd` or ''). */
export type FormValues = Record<ErrorField, string>;

const isBlank = (value: string) => value.trim() === '';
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
