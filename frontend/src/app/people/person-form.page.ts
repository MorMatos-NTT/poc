import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, Injector, afterNextRender, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { ErrorField, Person, PersonInput } from './api-types';
import { ErrorKey, FIELD_ORDER, FieldMessage, mapError, mapSaveError } from './error-mapper';
import { PeopleApi } from './people-api';
import { FormValues, MAX_LENGTH, validateField } from './person-validation';

type LoadState = { kind: 'loading' } | { kind: 'ready' } | { kind: 'error'; key: ErrorKey; retry: boolean };
type Messages = Partial<Record<ErrorField, FieldMessage>>;

const EMPTY: FormValues = { name: '', surname: '', dateOfBirth: '', dateOfDeath: '' };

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
  protected readonly values = signal<FormValues>(EMPTY);
  /** Field messages are codes, not text, so they re-translate when the language changes. */
  protected readonly messages = signal<Messages>({});
  protected readonly formKey = signal<ErrorKey | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    inject(ActivatedRoute)
      .paramMap.pipe(takeUntilDestroyed(inject(DestroyRef)))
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

  protected fetch(): void {
    const id = this.id();
    if (id === null) return;
    this.load.set({ kind: 'loading' });
    this.api.get(id).subscribe({
      next: (person) => {
        this.values.set(this.toValues(person));
        this.load.set({ kind: 'ready' });
      },
      error: (e: HttpErrorResponse) => {
        const key = mapError(e);
        this.load.set({ kind: 'error', key, retry: key === 'errors.GENERIC' });
      },
    });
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
    const id = this.id();
    this.saving.set(true);
    (id === null ? this.api.create(input) : this.api.update(id, input)).subscribe({
      // Stays disabled after success: the app is leaving this page.
      next: () => void this.router.navigate(['/app/people'], { state: { saved: id === null ? 'created' : 'updated' } }),
      error: (e: HttpErrorResponse) => {
        const failure = mapSaveError(e);
        this.saving.set(false);
        this.messages.set(failure.fields);
        this.formKey.set(failure.formKey);
        this.focusFirstMessage();
      },
    });
  }

  private open(id: string | null): void {
    this.id.set(id);
    this.values.set(EMPTY);
    this.messages.set({});
    this.formKey.set(null);
    this.saving.set(false);
    this.load.set({ kind: id === null ? 'ready' : 'loading' });
    this.fetch();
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
