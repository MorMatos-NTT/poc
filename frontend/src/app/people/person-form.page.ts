import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, Injector, afterNextRender, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { EMPTY, Observable, Subject, catchError, map, of, switchMap } from 'rxjs';
import { ErrorField, Person, PersonInput } from './api-types';
import { ErrorKey, FIELD_ORDER, FieldMessage, mapError, mapSaveError } from './error-mapper';
import { focusWhenRendered } from './focus';
import { PeopleApi } from './people-api';
import { FormValues, MAX_LENGTH, validateField } from './person-validation';

type LoadState = { kind: 'loading' } | { kind: 'ready' } | { kind: 'error'; key: ErrorKey; retry: boolean };
type Messages = Partial<Record<ErrorField, FieldMessage>>;
type Saved = 'created' | 'updated';
type FetchResult = { person: Person } | { error: HttpErrorResponse };
type SaveResult = { saved: Saved } | { error: HttpErrorResponse };

const EMPTY_VALUES: FormValues = { name: '', surname: '', dateOfBirth: '', dateOfDeath: '' };

/** One form for `/app/people/new` (create) and `/app/people/:id` (view and update). */
@Component({
  selector: 'app-person-form-page',
  imports: [RouterLink, TranslocoDirective],
  templateUrl: './person-form.page.html',
  styleUrl: './person-form.page.css',
})
export class PersonFormPage {
  private readonly api = inject(PeopleApi);
  private readonly router = inject(Router);
  private readonly injector = inject(Injector);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly fields = FIELD_ORDER;
  protected readonly maxLength = MAX_LENGTH;

  /** `null` in create mode. */
  protected readonly id = signal<string | null>(null);
  protected readonly load = signal<LoadState>({ kind: 'ready' });
  /** What the user typed: the model for validation and for the request. Never written back to the inputs. */
  protected readonly values = signal<FormValues>(EMPTY_VALUES);
  /**
   * What the inputs show when the form is loaded or reset. Separate from `values` on purpose: writing the
   * typed value back to a native `type="date"` input wipes a partial entry (the input event reports '').
   */
  protected readonly initial = signal<FormValues>(EMPTY_VALUES);
  /** Field messages are codes, not text, so they re-translate when the language changes. */
  protected readonly messages = signal<Messages>({});
  protected readonly formKey = signal<ErrorKey | null>(null);
  protected readonly saving = signal(false);

  /** GET requests: `switchMap` drops a pending GET when the id changes, on retry and on destroy. `null` = create mode. */
  private readonly loads = new Subject<string | null>();
  /** Save requests: dropped when the id changes or the page is left, so a late answer never navigates. `null` = cancel. */
  private readonly saves = new Subject<{ id: string | null; input: PersonInput } | null>();

  constructor() {
    const destroyRef = inject(DestroyRef);

    this.loads
      .pipe(
        switchMap((id): Observable<FetchResult> => (id === null ? EMPTY : this.fetchPerson(id))),
        takeUntilDestroyed(destroyRef),
      )
      .subscribe((result) => this.onFetched(result));

    this.saves
      .pipe(
        switchMap((request): Observable<SaveResult> => (request === null ? EMPTY : this.savePerson(request.id, request.input))),
        takeUntilDestroyed(destroyRef),
      )
      .subscribe((result) => this.onSaved(result));

    inject(ActivatedRoute)
      .paramMap.pipe(takeUntilDestroyed(destroyRef))
      .subscribe((params) => this.open(params.get('id')));
  }

  protected inputType(field: ErrorField): 'text' | 'date' {
    return field === 'dateOfBirth' || field === 'dateOfDeath' ? 'date' : 'text';
  }

  protected edit(field: ErrorField, value: string): void {
    this.values.update((v) => ({ ...v, [field]: value }));
    this.clearMessage(field);
  }

  protected blur(field: ErrorField): void {
    const code = validateField(field, this.values());
    if (code) this.messages.update((m) => ({ ...m, [field]: code }));
  }

  /** "Try again": shows the loading state and sends the GET again. */
  protected fetch(): void {
    const id = this.id();
    if (id === null) return;
    this.load.set({ kind: 'loading' });
    this.loads.next(id);
    this.focus('#person-loading'); // the button is removed: focus must not fall to the body
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.saving() || this.load().kind !== 'ready') return;

    const values = this.values();
    const messages: Messages = {};
    for (const field of FIELD_ORDER) {
      const code = validateField(field, values);
      if (code) messages[field] = code;
    }
    this.messages.set(messages);
    this.formKey.set(null);
    if (Object.keys(messages).length > 0) {
      this.focusFirstMessage();
      return;
    }

    // Values are sent as typed (never trimmed); an empty date of death is `null`.
    const input: PersonInput = {
      name: values.name,
      surname: values.surname,
      dateOfBirth: values.dateOfBirth,
      dateOfDeath: values.dateOfDeath === '' ? null : values.dateOfDeath,
    };
    this.saving.set(true);
    this.saves.next({ id: this.id(), input });
  }

  private fetchPerson(id: string): Observable<FetchResult> {
    return this.api.get(id).pipe(
      map((person): FetchResult => ({ person })),
      catchError((error: HttpErrorResponse) => of<FetchResult>({ error })),
    );
  }

  private savePerson(id: string | null, input: PersonInput): Observable<SaveResult> {
    const saved: Saved = id === null ? 'created' : 'updated';
    return (id === null ? this.api.create(input) : this.api.update(id, input)).pipe(
      map((): SaveResult => ({ saved })),
      catchError((error: HttpErrorResponse) => of<SaveResult>({ error })),
    );
  }

  private onFetched(result: FetchResult): void {
    if ('person' in result) {
      const lostFocus = this.hasFocus('#person-loading');
      const values = this.toValues(result.person);
      this.values.set(values);
      this.initial.set(values);
      this.load.set({ kind: 'ready' });
      if (lostFocus) this.focus('h1');
      return;
    }
    const key = mapError(result.error);
    this.load.set({ kind: 'error', key, retry: key === 'errors.GENERIC' });
    this.focus('#person-load-error');
  }

  private onSaved(result: SaveResult): void {
    if ('saved' in result) {
      // Stays disabled after success: the app is leaving this page.
      void this.router.navigate(['/app/people'], { state: { saved: result.saved } });
      return;
    }
    const failure = mapSaveError(result.error);
    this.saving.set(false);
    this.messages.set(failure.fields);
    this.formKey.set(failure.formKey);
    this.focusFirstMessage();
  }

  private open(id: string | null): void {
    this.saves.next(null); // a save started for the previous id must not navigate
    this.id.set(id);
    this.values.set(EMPTY_VALUES);
    this.initial.set(EMPTY_VALUES);
    this.messages.set({});
    this.formKey.set(null);
    this.saving.set(false);
    this.load.set({ kind: id === null ? 'ready' : 'loading' });
    this.loads.next(id);
  }

  private toValues(person: Person): FormValues {
    return {
      name: person.name,
      surname: person.surname,
      dateOfBirth: person.dateOfBirth,
      dateOfDeath: person.dateOfDeath ?? '',
    };
  }

  private clearMessage(field: ErrorField): void {
    if (!this.messages()[field]) return;
    this.messages.update((m) => {
      const rest = { ...m };
      delete rest[field];
      return rest;
    });
  }

  private hasFocus(selector: string): boolean {
    const region = this.host.nativeElement.querySelector(selector);
    return region !== null && region === document.activeElement;
  }

  private focus(selector: string): void {
    focusWhenRendered(this.injector, this.host.nativeElement, selector);
  }

  /** First invalid field in form order; otherwise the form-level message region. */
  private focusFirstMessage(): void {
    afterNextRender(
      () => {
        const first = FIELD_ORDER.find((field) => this.messages()[field]);
        const target = this.host.nativeElement.querySelector<HTMLElement>(first ? `#person-${first}` : '#person-form-error');
        target?.focus();
      },
      { injector: this.injector },
    );
  }
}
