import type { people } from '@team/contracts';

// Only aliases of the generated contract types (@team/contracts 0.1.0, openapi/people.yaml).
// No type with fields of its own is declared here.
type Schemas = people.components['schemas'];

export type Person = Schemas['Person'];
export type PersonInput = Schemas['PersonInput'];
/** The contract's `Error` model; renamed to avoid the global `Error`. */
export type ApiError = Schemas['Error'];
export type FieldError = Schemas['FieldError'];
export type ErrorCode = Schemas['ErrorCode'];
export type ErrorField = Schemas['ErrorField'];
export type FieldErrorCode = Schemas['FieldErrorCode'];
