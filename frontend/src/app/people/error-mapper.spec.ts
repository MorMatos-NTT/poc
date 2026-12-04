import { HttpErrorResponse } from '@angular/common/http';
import { translations } from '../../testing/test-app';
import { ApiError, ErrorCode, FieldErrorCode } from './api-types';
import { mapError, mapSaveError } from './error-mapper';

const failure = (status: number, error: unknown) => new HttpErrorResponse({ status, error });
const responseCodes: ErrorCode[] = ['UNAUTHENTICATED', 'FORBIDDEN', 'PERSON_NOT_FOUND', 'VALIDATION_FAILED', 'MALFORMED_REQUEST'];
const fieldCodes: FieldErrorCode[] = [
  'REQUIRED',
  'TOO_LONG',
  'INVALID_FORMAT',
  'DATE_OF_BIRTH_NOT_BEFORE_TODAY',
  'DATE_OF_BIRTH_AFTER_DATE_OF_DEATH',
];

describe('Shared error mapper', () => {
  // US-006-FE/AC-16
  it.each(responseCodes)('US-006-FE/AC-16 maps the response code %s to errors.%s', (code) => {
    const body: ApiError = { code };
    expect(mapError(failure(400, body))).toBe(`errors.${code}`);
    expect(Object.hasOwn(translations.en.errors, code)).toBe(true);
    expect(Object.hasOwn(translations.pt.errors, code)).toBe(true);
  });

  // US-006-FE/AC-16
  it.each(fieldCodes)('US-006-FE/AC-16 the field code %s is a field error code only; as a response code it is generic', (code) => {
    expect(mapError(failure(400, { code }))).toBe('errors.GENERIC');
    expect(Object.hasOwn(translations.en.fieldErrors, code)).toBe(true);
    expect(Object.hasOwn(translations.pt.fieldErrors, code)).toBe(true);
  });

  // US-006-FE/AC-16
  it.each<[string, HttpErrorResponse]>([
    ['unknown code', failure(400, { code: 'SOMETHING_NEW' })],
    ['prototype property as code', failure(400, { code: 'constructor' })],
    ['missing code', failure(400, {})],
    ['non-string code', failure(400, { code: 7 })],
    ['body that is not JSON', failure(400, 'plain text')],
    ['null body', failure(404, null)],
    ['array body', failure(400, [{ code: 'FORBIDDEN' }])],
    ['network failure (status 0)', failure(0, new ProgressEvent('error'))],
    ['500 with a known code', failure(500, { code: 'FORBIDDEN' })],
    ['503 without body', failure(503, null)],
  ])('US-006-FE/AC-16 %s shows errors.GENERIC', (_name, e) => {
    expect(mapError(e)).toBe('errors.GENERIC');
    expect(mapSaveError(e)).toEqual({ formKey: 'errors.GENERIC', fields: {} });
  });

  // US-006-FE/AC-16
  it('US-006-FE/AC-16 knows exactly the keys errors.* of the closed set plus GENERIC', () => {
    expect(Object.keys(translations.en.errors).sort()).toEqual([...responseCodes, 'GENERIC'].sort());
  });

  // US-008-FE/AC-15
  it('US-008-FE/AC-15 maps fieldErrors to their fields, all at once; unknown code on a known field is GENERIC', () => {
    const body: ApiError = {
      code: 'VALIDATION_FAILED',
      fieldErrors: [
        { field: 'name', code: 'REQUIRED' },
        { field: 'surname', code: 'TOO_LONG' },
        { field: 'dateOfBirth', code: 'DATE_OF_BIRTH_AFTER_DATE_OF_DEATH' },
        { field: 'dateOfDeath', code: 'INVALID_FORMAT' },
      ],
    };
    expect(mapSaveError(failure(400, body))).toEqual({
      formKey: null,
      fields: { name: 'REQUIRED', surname: 'TOO_LONG', dateOfBirth: 'DATE_OF_BIRTH_AFTER_DATE_OF_DEATH', dateOfDeath: 'INVALID_FORMAT' },
    });
    expect(mapSaveError(failure(400, { code: 'VALIDATION_FAILED', fieldErrors: [{ field: 'name', code: 'NEW_RULE' }] }))).toEqual({
      formKey: null,
      fields: { name: 'GENERIC' },
    });
    // unknown field: form-level errors.GENERIC (known entries are still shown)
    expect(
      mapSaveError(failure(400, { code: 'VALIDATION_FAILED', fieldErrors: [{ field: 'nickname', code: 'REQUIRED' }, { field: 'name', code: 'REQUIRED' }] })),
    ).toEqual({ formKey: 'errors.GENERIC', fields: { name: 'REQUIRED' } });
  });

  // US-008-FE/AC-17
  it.each([[undefined], [[]], ['x']])('US-008-FE/AC-17 VALIDATION_FAILED without usable fieldErrors (%j) is form-level', (fieldErrors) => {
    expect(mapSaveError(failure(400, { code: 'VALIDATION_FAILED', fieldErrors }))).toEqual({ formKey: 'errors.VALIDATION_FAILED', fields: {} });
  });
});
