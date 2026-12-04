import { HttpErrorResponse } from '@angular/common/http';
import { ErrorCode, ErrorField, FieldErrorCode } from './api-types';

// Closed sets of codes known by the frontend. The `Record` types make the compiler
// fail when the contract adds or removes a code, so these lists cannot drift silently.
const RESPONSE_CODES: Record<ErrorCode, true> = {
  UNAUTHENTICATED: true,
  FORBIDDEN: true,
  PERSON_NOT_FOUND: true,
  VALIDATION_FAILED: true,
  MALFORMED_REQUEST: true,
};

const FIELD_CODES: Record<FieldErrorCode, true> = {
  REQUIRED: true,
  TOO_LONG: true,
  INVALID_FORMAT: true,
  DATE_OF_BIRTH_NOT_BEFORE_TODAY: true,
  DATE_OF_BIRTH_AFTER_DATE_OF_DEATH: true,
};

const FIELDS: Record<ErrorField, true> = {
  name: true,
  surname: true,
  dateOfBirth: true,
  dateOfDeath: true,
};

/** The fixed field order of the form and of the backend. */
export const FIELD_ORDER = ['name', 'surname', 'dateOfBirth', 'dateOfDeath'] as const satisfies readonly ErrorField[];

/** Translation key of a response-level message. */
export type ErrorKey = `errors.${ErrorCode | 'GENERIC'}`;
/** Field-level message: a known field code, or `GENERIC` (`fieldErrors.GENERIC`). */
export type FieldMessage = FieldErrorCode | 'GENERIC';

const GENERIC: ErrorKey = 'errors.GENERIC';

const has = (set: object, key: unknown): boolean => typeof key === 'string' && Object.hasOwn(set, key);
const isRecord = (v: unknown): v is Record<string, unknown> => typeof v === 'object' && v !== null && !Array.isArray(v);

export const isFieldCode = (code: unknown): code is FieldErrorCode => has(FIELD_CODES, code);
export const isErrorField = (field: unknown): field is ErrorField => has(FIELDS, field);

/**
 * Response-level code of a failed HTTP call, or `null` when the failure is a network error,
 * a 5xx, or a body without a code of the closed set (all of them show `errors.GENERIC`).
 */
function responseCode(e: HttpErrorResponse): ErrorCode | null {
  if (e.status < 400 || e.status >= 500) return null;
  const body: unknown = e.error;
  if (!isRecord(body) || !has(RESPONSE_CODES, body['code'])) return null;
  return body['code'] as ErrorCode;
}

/** The one shared mapper for failures: code -> translation key. Never exposes status or body. */
export function mapError(e: HttpErrorResponse): ErrorKey {
  const code = responseCode(e);
  return code ? `errors.${code}` : GENERIC;
}

export interface SaveFailure {
  /** Form-level message key, when there is one. */
  formKey: ErrorKey | null;
  /** Messages next to their fields (codes, not text, so they re-translate on a language switch). */
  fields: Partial<Record<ErrorField, FieldMessage>>;
}

/** Mapper for save failures: like {@link mapError}, plus `fieldErrors` of a `400 VALIDATION_FAILED`. */
export function mapSaveError(e: HttpErrorResponse): SaveFailure {
  const code = responseCode(e);
  if (code !== 'VALIDATION_FAILED') return { formKey: mapError(e), fields: {} };

  const entries: unknown = (e.error as Record<string, unknown>)['fieldErrors'];
  if (!Array.isArray(entries) || entries.length === 0) return { formKey: 'errors.VALIDATION_FAILED', fields: {} };

  const fields: SaveFailure['fields'] = {};
  let formKey: ErrorKey | null = null;
  for (const entry of entries as unknown[]) {
    const record = isRecord(entry) ? entry : {};
    const field = record['field'];
    if (!isErrorField(field)) {
      formKey = GENERIC;
      continue;
    }
    const entryCode = record['code'];
    fields[field] ??= isFieldCode(entryCode) ? entryCode : 'GENERIC';
  }
  return { formKey, fields };
}
