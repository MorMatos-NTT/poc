import { HttpTestingController, TestRequest } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Routes } from '@angular/router';
import { ApiError, ErrorCode, ErrorField, Person, PersonInput } from './api-types';
import { PersonFormPage } from './person-form.page';
import { isBlank } from './person-validation';
import { Mounted, mount, RAW_KEY, StubPage, switchLanguage, text, translations } from '../../testing/test-app';

// Stub route for the list: this story is testable without US-006-FE.
const formRoutes: Routes = [
  { path: 'app/people', component: StubPage },
  { path: 'app/people/new', component: PersonFormPage },
  { path: 'app/people/:id', component: PersonFormPage },
];

const t = translations.en;
const person: Person = { id: 5, name: 'Ada', surname: 'Lovelace', dateOfBirth: '1815-12-10', dateOfDeath: '1852-11-27' };
const alive: Person = { id: 6, name: 'Grace', surname: 'Murray', dateOfBirth: '1980-05-17', dateOfDeath: null };

const fail = (req: TestRequest, status: number, body: ApiError | string | null) =>
  req.flush(body, { status, statusText: `status ${status}` });
const validation = (...fieldErrors: NonNullable<ApiError['fieldErrors']>): ApiError => ({ code: 'VALIDATION_FAILED', fieldErrors });

const openNew = () => mount(formRoutes, '/app/people/new');
async function openEdit(p: Person = person, url = `/app/people/${p.id}`) {
  const m = await mount(formRoutes, url);
  m.http.expectOne(`/people/${p.id}`).flush(p);
  await m.settle();
  return m;
}

const field = (m: Mounted, f: ErrorField) => m.el.querySelector<HTMLInputElement>(`#person-${f}`)!;
const message = (m: Mounted, f: ErrorField) => m.el.querySelector(`#person-${f}-error`)?.textContent?.trim();
const formAlert = (m: Mounted) => m.el.querySelector('main [role="alert"]')?.textContent?.trim();
const saveButton = (m: Mounted) => m.el.querySelector<HTMLButtonElement>('button[type="submit"]')!;
const backLink = (m: Mounted) => m.el.querySelector<HTMLAnchorElement>('main a[href="/app/people"]');

async function typeIn(m: Mounted, f: ErrorField, value: string) {
  const input = field(m, f);
  input.value = value;
  input.dispatchEvent(new Event('input'));
  await m.settle();
}
async function fill(m: Mounted, v: Partial<Record<ErrorField, string>>) {
  for (const [f, value] of Object.entries(v)) await typeIn(m, f as ErrorField, value);
}
async function save(m: Mounted) {
  saveButton(m).click();
  await m.settle();
}
const valid = { name: 'Alan', surname: 'Turing', dateOfBirth: '1912-06-23' };
const fieldOrder: ErrorField[] = ['name', 'surname', 'dateOfBirth', 'dateOfDeath'];

describe('Person form page (US-008-FE)', () => {
  afterEach(() => TestBed.inject(HttpTestingController).verify());

  // US-008-FE/AC-01
  it('US-008-FE/AC-01 /app/people/new sends no request and shows an empty, labelled form', async () => {
    const m = await openNew();
    m.http.expectNone(() => true);
    expect(m.el.querySelector('h1')?.textContent).toBe(t.people.form.titleCreate);
    const labels = fieldOrder.map((f) => text(m.el.querySelector(`label[for="person-${f}"]`)!));
    expect(labels).toEqual([
      t.people.fields.name,
      t.people.fields.surname,
      t.people.fields.dateOfBirth,
      `${t.people.fields.dateOfDeath} ${t.people.form.optional}`,
    ]);
    fieldOrder.forEach((f) => expect(field(m, f).value).toBe(''));
    expect(field(m, 'dateOfBirth').type).toBe('date');
    expect(field(m, 'dateOfDeath').type).toBe('date');
    expect(text(saveButton(m))).toBe(t.people.form.save);
    expect(saveButton(m).disabled).toBe(false);
    expect(text(backLink(m)!)).toBe(t.people.form.back);
  });

  // US-008-FE/AC-02
  it.each([['5'], ['abc']])('US-008-FE/AC-02 /app/people/%s sends exactly one GET /people/{id} and shows only the loading indicator', async (id) => {
    const m = await mount(formRoutes, `/app/people/${id}`);
    const req = m.http.expectOne(`/people/${id}`); // id unchanged, relative URL, no /app
    expect(req.request.method).toBe('GET');
    expect(m.el.querySelector('[role="status"]')?.textContent).toBe(t.people.form.loading);
    expect(m.el.querySelector('form')).toBeNull();
    req.flush(person);
  });

  // US-008-FE/AC-03
  it('US-008-FE/AC-03 prefills the form with the person (ISO dates, empty when null)', async () => {
    const m = await openEdit();
    expect(m.el.querySelector('h1')?.textContent).toBe(t.people.form.titleEdit);
    expect(field(m, 'name').value).toBe('Ada');
    expect(field(m, 'surname').value).toBe('Lovelace');
    expect(field(m, 'dateOfBirth').value).toBe('1815-12-10');
    expect(field(m, 'dateOfDeath').value).toBe('1852-11-27');
    expect(saveButton(m).disabled).toBe(false);
    expect(backLink(m)).not.toBeNull();
    expect(m.el.querySelector('[role="status"]')).toBeNull();

    const unknownDeath = await openEdit(alive);
    expect(field(unknownDeath, 'dateOfDeath').value).toBe('');
  });

  // US-008-FE/AC-04
  it('US-008-FE/AC-04 404 PERSON_NOT_FOUND shows the not-found alert with Back, no form and no Save', async () => {
    const m = await mount(formRoutes, '/app/people/99');
    fail(m.http.expectOne('/people/99'), 404, { code: 'PERSON_NOT_FOUND' });
    await m.settle();
    expect(formAlert(m)).toBe(t.errors.PERSON_NOT_FOUND);
    expect(backLink(m)).not.toBeNull();
    expect(m.el.querySelector('form')).toBeNull();
    expect(m.el.querySelector('button[type="submit"]')).toBeNull();
  });

  // US-008-FE/AC-05
  it.each<[number, ErrorCode]>([
    [401, 'UNAUTHENTICATED'],
    [403, 'FORBIDDEN'],
    [400, 'MALFORMED_REQUEST'],
  ])('US-008-FE/AC-05 %i %s shows its message with Back, no form (the route id is not pre-validated)', async (status, code) => {
    const m = await mount(formRoutes, '/app/people/abc');
    fail(m.http.expectOne('/people/abc'), status, { code });
    await m.settle();
    expect(formAlert(m)).toBe(t.errors[code]);
    expect(backLink(m)).not.toBeNull();
    expect(m.el.querySelector('form')).toBeNull();
  });

  // US-008-FE/AC-06
  it.each<[string, (r: TestRequest) => void]>([
    ['network error', (r) => r.error(new ProgressEvent('error'))],
    ['500', (r) => fail(r, 500, null)],
    ['unknown code', (r) => fail(r, 400, { code: 'NEW_CODE' } as unknown as ApiError)],
    ['missing code', (r) => r.flush({}, { status: 404, statusText: 'x' })],
  ])('US-008-FE/AC-06 %s shows errors.GENERIC with Try again and Back; Try again requests once more', async (_n, respond) => {
    const m = await mount(formRoutes, '/app/people/5');
    respond(m.http.expectOne('/people/5'));
    await m.settle();
    expect(formAlert(m)).toBe(t.errors.GENERIC);
    expect(backLink(m)).not.toBeNull();
    const retry = Array.from(m.el.querySelectorAll('button')).find((b) => text(b) === t.common.retry)!;
    retry.click();
    await m.settle();
    expect(m.el.querySelector('[role="status"]')?.textContent).toBe(t.people.form.loading);
    m.http.expectOne('/people/5').flush(person); // exactly one request
    await m.settle();
    expect(field(m, 'name').value).toBe('Ada');
  });

  // US-008-FE/AC-07
  it('US-008-FE/AC-07 empty or blank required fields: REQUIRED next to each, no request', async () => {
    const m = await openNew();
    await fill(m, { name: '   ', surname: ' '.repeat(51) });
    await save(m);
    m.http.expectNone('/people');
    expect(message(m, 'name')).toBe(t.fieldErrors.REQUIRED);
    expect(message(m, 'surname')).toBe(t.fieldErrors.REQUIRED); // 51 spaces: REQUIRED, never TOO_LONG
    expect(message(m, 'dateOfBirth')).toBe(t.fieldErrors.REQUIRED);
    expect(message(m, 'dateOfDeath')).toBeUndefined();
    // messages are next to their fields
    expect(field(m, 'name').closest('.field')?.querySelector('#person-name-error')).not.toBeNull();
  });

  // US-008-FE/AC-07
  it('US-008-FE/AC-07 a partially typed date (empty value) counts as empty', async () => {
    const m = await openNew();
    await fill(m, { ...valid, dateOfBirth: '' });
    await save(m);
    m.http.expectNone('/people');
    expect(message(m, 'dateOfBirth')).toBe(t.fieldErrors.REQUIRED);
  });

  // US-008-FE/AC-07
  it.each<[ErrorField]>([['dateOfBirth'], ['dateOfDeath']])(
    'US-008-FE/AC-07 an input event with an empty value on the %s date input never writes the element value back',
    async (f) => {
      const m = await openEdit();
      const input = field(m, f);
      // A browser reports '' for a partially typed date; record every programmatic write to the element.
      const native = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')!;
      const writes: string[] = [];
      Object.defineProperty(input, 'value', {
        configurable: true,
        get(this: HTMLInputElement) {
          return native.get!.call(this) as string;
        },
        set(this: HTMLInputElement, v: string) {
          writes.push(v);
          native.set!.call(this, v);
        },
      });
      input.value = ''; // what the browser does while the date is incomplete
      writes.length = 0;
      input.dispatchEvent(new Event('input'));
      await m.settle();
      expect(writes).toEqual([]); // the handler did not write to the element

      // the partial date still counts as empty on Save (birth: REQUIRED; death: sent as null)
      await save(m);
      if (f === 'dateOfBirth') {
        m.http.expectNone('/people/5');
        expect(message(m, 'dateOfBirth')).toBe(t.fieldErrors.REQUIRED);
      } else {
        expect(m.http.expectOne('/people/5').request.body.dateOfDeath).toBeNull();
      }
      expect(writes).toEqual([]);
    },
  );

  // US-008-FE/AC-07
  it.each(['\u001F', '\u3000', '\u1680', '\u2028', '\u000B'])(
    'US-008-FE/AC-07 %j is blank like Java isBlank: REQUIRED, never TOO_LONG, no request',
    async (blank) => {
      const m = await openNew();
      await fill(m, { name: blank, surname: blank.repeat(51), dateOfBirth: '1912-06-23' });
      await save(m);
      m.http.expectNone('/people');
      expect(message(m, 'name')).toBe(t.fieldErrors.REQUIRED);
      expect(message(m, 'surname')).toBe(t.fieldErrors.REQUIRED);
    },
  );

  // US-008-FE/AC-07
  it.each(['\u00A0', '\u2007', '\u202F', '\uFEFF'])(
    'US-008-FE/AC-07 %j is not blank for Java isBlank (JavaScript trim would say blank): the request is sent as typed',
    async (nonBlank) => {
      const m = await openNew();
      await fill(m, { name: nonBlank, surname: 'Turing', dateOfBirth: '1912-06-23' });
      await save(m);
      expect(message(m, 'name')).toBeUndefined();
      const req = m.http.expectOne('/people');
      expect(req.request.body.name).toBe(nonBlank);
      req.flush({ id: 9, ...req.request.body }, { status: 201, statusText: 'Created' });
    },
  );

  // US-008-FE/AC-08
  it('US-008-FE/AC-08 more than 50 code points is TOO_LONG (limit 50); exactly 50 emoji passes; no maxlength', async () => {
    const m = await openNew();
    const fifty = '😀'.repeat(50); // 100 UTF-16 units
    await fill(m, { ...valid, name: 'a'.repeat(51), surname: fifty });
    await save(m);
    m.http.expectNone('/people');
    expect(message(m, 'name')).toBe('Use at most 50 characters.');
    expect(message(m, 'surname')).toBeUndefined();
    expect(field(m, 'name').hasAttribute('maxlength')).toBe(false);
    expect(field(m, 'surname').hasAttribute('maxlength')).toBe(false);

    await typeIn(m, 'name', '😀'.repeat(51));
    await save(m);
    m.http.expectNone('/people');
    expect(message(m, 'name')).toBe('Use at most 50 characters.');

    await typeIn(m, 'name', 'a'.repeat(50));
    await save(m);
    const req = m.http.expectOne('/people'); // 50 code points pass the client check
    expect(req.request.body.surname).toBe(fifty);
    req.flush(alive, { status: 201, statusText: 'Created' });
  });

  // US-008-FE/AC-09
  it('US-008-FE/AC-09 birth after death is rejected next to date of birth; equal dates pass; skipped when death is empty', async () => {
    const m = await openNew();
    await fill(m, { ...valid, dateOfBirth: '2000-01-02', dateOfDeath: '2000-01-01' });
    await save(m);
    m.http.expectNone('/people');
    expect(message(m, 'dateOfBirth')).toBe(t.fieldErrors.DATE_OF_BIRTH_AFTER_DATE_OF_DEATH);
    expect(message(m, 'dateOfDeath')).toBeUndefined();

    await typeIn(m, 'dateOfBirth', '2000-01-01'); // equal
    await save(m);
    m.http.expectOne('/people').flush(alive, { status: 201, statusText: 'Created' });
    await m.settle();

    const m2 = await openNew();
    await fill(m2, { ...valid, dateOfBirth: '2999-01-01' }); // empty death: check skipped
    await save(m2);
    expect(message(m2, 'dateOfBirth')).toBeUndefined();
    m2.http.expectOne('/people').flush(alive, { status: 201, statusText: 'Created' });
  });

  // US-008-FE/AC-10
  it('US-008-FE/AC-10 values that pass the client checks are always sent as typed; the backend answer is shown', async () => {
    const m = await openNew();
    await fill(m, { name: '  Alan ', surname: ' Turing  ', dateOfBirth: '2999-12-31', dateOfDeath: '3000-01-01' });
    await save(m);
    const req = m.http.expectOne('/people');
    expect(req.request.body).toEqual({ name: '  Alan ', surname: ' Turing  ', dateOfBirth: '2999-12-31', dateOfDeath: '3000-01-01' }); // never trimmed
    fail(req, 400, validation({ field: 'dateOfBirth', code: 'DATE_OF_BIRTH_NOT_BEFORE_TODAY' }));
    await m.settle();
    expect(message(m, 'dateOfBirth')).toBe(t.fieldErrors.DATE_OF_BIRTH_NOT_BEFORE_TODAY); // never replaced by the client
  });

  // US-008-FE/AC-11
  it('US-008-FE/AC-11 validates on blur and on Save; editing clears the message; input is never cleared', async () => {
    const m = await openNew();
    fieldOrder.forEach((f) => expect(message(m, f)).toBeUndefined()); // pristine

    field(m, 'name').dispatchEvent(new Event('blur'));
    await m.settle();
    expect(message(m, 'name')).toBe(t.fieldErrors.REQUIRED);
    expect(message(m, 'surname')).toBeUndefined(); // only that field

    await typeIn(m, 'name', 'A');
    expect(message(m, 'name')).toBeUndefined(); // cleared on edit

    await fill(m, { surname: 'B' });
    await save(m); // all fields are validated
    expect(message(m, 'dateOfBirth')).toBe(t.fieldErrors.REQUIRED);
    expect(message(m, 'name')).toBeUndefined();
    expect(field(m, 'name').value).toBe('A');
    expect(field(m, 'surname').value).toBe('B');
  });

  // US-008-FE/AC-12
  it('US-008-FE/AC-12 creates with POST /people and returns to the list with state { saved: created }', async () => {
    const m = await openNew();
    await fill(m, valid);
    await save(m);
    const req = m.http.expectOne('/people');
    expect(req.request.method).toBe('POST');
    const body: PersonInput = { name: 'Alan', surname: 'Turing', dateOfBirth: '1912-06-23', dateOfDeath: null };
    expect(req.request.body).toEqual(body); // no id, null for an empty death date
    req.flush({ id: 9, ...body }, { status: 201, statusText: 'Created' });
    await m.settle();
    expect(m.router.url).toBe('/app/people');
    expect(m.router.lastSuccessfulNavigation()?.extras.state).toEqual({ saved: 'created' });
  });

  // US-008-FE/AC-12
  it('US-008-FE/AC-12 sends a known date of death as yyyy-MM-dd', async () => {
    const m = await openNew();
    await fill(m, { ...valid, dateOfDeath: '1954-06-07' });
    await save(m);
    const req = m.http.expectOne('/people');
    expect(req.request.body.dateOfDeath).toBe('1954-06-07');
    req.flush(alive, { status: 201, statusText: 'Created' });
  });

  // US-008-FE/AC-13
  it('US-008-FE/AC-13 updates with PUT /people/{id} (cleared death date as null) and returns with { saved: updated }', async () => {
    const m = await openEdit();
    await typeIn(m, 'surname', 'King');
    await typeIn(m, 'dateOfDeath', '');
    await save(m);
    const req = m.http.expectOne('/people/5');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ name: 'Ada', surname: 'King', dateOfBirth: '1815-12-10', dateOfDeath: null });
    req.flush({ ...person, surname: 'King', dateOfDeath: null });
    await m.settle();
    expect(m.router.url).toBe('/app/people');
    expect(m.router.lastSuccessfulNavigation()?.extras.state).toEqual({ saved: 'updated' });
  });

  // US-008-FE/AC-14
  it('US-008-FE/AC-14 no second request while in flight; Save is enabled again after an error answer', async () => {
    const m = await openNew();
    await fill(m, valid);
    await save(m);
    expect(saveButton(m).disabled).toBe(true);
    await save(m); // click
    m.el.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true })); // Enter
    await m.settle();
    const req = m.http.expectOne('/people'); // still exactly one
    fail(req, 500, null);
    await m.settle();
    expect(saveButton(m).disabled).toBe(false);
  });

  // US-008-FE/AC-15
  it('US-008-FE/AC-15 shows every fieldErrors entry next to its field at once; the form stays and input is kept', async () => {
    const m = await openNew();
    await fill(m, valid);
    await save(m);
    fail(
      m.http.expectOne('/people'),
      400,
      validation(
        { field: 'name', code: 'REQUIRED' },
        { field: 'surname', code: 'TOO_LONG' },
        { field: 'dateOfBirth', code: 'DATE_OF_BIRTH_NOT_BEFORE_TODAY' },
        { field: 'dateOfDeath', code: 'INVALID_FORMAT' },
      ),
    );
    await m.settle();
    expect(message(m, 'name')).toBe(t.fieldErrors.REQUIRED);
    expect(message(m, 'surname')).toBe('Use at most 50 characters.');
    expect(message(m, 'dateOfBirth')).toBe(t.fieldErrors.DATE_OF_BIRTH_NOT_BEFORE_TODAY);
    expect(message(m, 'dateOfDeath')).toBe(t.fieldErrors.INVALID_FORMAT);
    expect(formAlert(m)).toBeUndefined();
    expect(m.router.url).toBe('/app/people/new');
    expect(field(m, 'name').value).toBe('Alan');
  });

  // US-008-FE/AC-15
  it('US-008-FE/AC-15 an unknown code on a known field shows fieldErrors.GENERIC; an unknown field shows errors.GENERIC form-level', async () => {
    const m = await openNew();
    await fill(m, valid);
    await save(m);
    m.http.expectOne('/people').flush(
      { code: 'VALIDATION_FAILED', fieldErrors: [{ field: 'name', code: 'NEW_RULE' }, { field: 'nickname', code: 'REQUIRED' }] },
      { status: 400, statusText: 'Bad Request' },
    );
    await m.settle();
    expect(message(m, 'name')).toBe(t.fieldErrors.GENERIC);
    expect(formAlert(m)).toBe(t.errors.GENERIC);
    expect(m.router.url).toBe('/app/people/new');
  });

  // US-008-FE/AC-16
  it('US-008-FE/AC-16 403 FORBIDDEN: form-level alert, input kept, no success message, no navigation, Back available', async () => {
    const m = await openEdit();
    await typeIn(m, 'name', 'Changed');
    await save(m);
    fail(m.http.expectOne('/people/5'), 403, { code: 'FORBIDDEN' });
    await m.settle();
    expect(formAlert(m)).toBe(t.errors.FORBIDDEN);
    expect(field(m, 'name').value).toBe('Changed');
    expect(text(m.el)).not.toContain(t.people.list.updated);
    expect(m.router.url).toBe('/app/people/5');
    expect(backLink(m)).not.toBeNull();
  });

  // US-008-FE/AC-17
  it.each<[string, (r: TestRequest) => void, string]>([
    ['401 UNAUTHENTICATED', (r) => fail(r, 401, { code: 'UNAUTHENTICATED' }), t.errors.UNAUTHENTICATED],
    ['404 PERSON_NOT_FOUND', (r) => fail(r, 404, { code: 'PERSON_NOT_FOUND' }), t.errors.PERSON_NOT_FOUND],
    ['400 MALFORMED_REQUEST', (r) => fail(r, 400, { code: 'MALFORMED_REQUEST' }), t.errors.MALFORMED_REQUEST],
    ['400 VALIDATION_FAILED without fieldErrors', (r) => fail(r, 400, { code: 'VALIDATION_FAILED' }), t.errors.VALIDATION_FAILED],
    ['network error', (r) => r.error(new ProgressEvent('error')), t.errors.GENERIC],
    ['5xx', (r) => fail(r, 502, null), t.errors.GENERIC],
    ['unknown code', (r) => r.flush({ code: 'NEW' }, { status: 409, statusText: 'x' }), t.errors.GENERIC],
    ['body without code', (r) => r.flush({}, { status: 400, statusText: 'x' }), t.errors.GENERIC],
  ])('US-008-FE/AC-17 %s: form-level alert, input kept, no navigation, Save enabled', async (_n, respond, expected) => {
    const m = await openNew();
    await fill(m, valid);
    await save(m);
    respond(m.http.expectOne('/people'));
    await m.settle();
    expect(formAlert(m)).toBe(expected);
    expect(field(m, 'name').value).toBe('Alan');
    expect(m.router.url).toBe('/app/people/new');
    expect(saveButton(m).disabled).toBe(false);
  });

  // US-008-FE/AC-18
  it('US-008-FE/AC-18 focus goes to the first invalid field after the client check', async () => {
    const m = await openNew();
    await fill(m, { name: 'A' });
    await save(m); // surname is the first invalid field
    expect(document.activeElement).toBe(field(m, 'surname'));
    await fill(m, { surname: 'B', dateOfBirth: '2000-01-02', dateOfDeath: '2000-01-01' });
    await save(m);
    expect(document.activeElement).toBe(field(m, 'dateOfBirth'));
  });

  // US-008-FE/AC-18
  it('US-008-FE/AC-18 after a failed save focus goes to the first field message, else to the form-level region', async () => {
    const m = await openNew();
    await fill(m, valid);
    await save(m);
    fail(m.http.expectOne('/people'), 400, validation({ field: 'dateOfDeath', code: 'INVALID_FORMAT' }, { field: 'surname', code: 'TOO_LONG' }));
    await m.settle();
    expect(document.activeElement).toBe(field(m, 'surname')); // field order, not response order

    await save(m);
    fail(m.http.expectOne('/people'), 403, { code: 'FORBIDDEN' });
    await m.settle();
    const region = m.el.querySelector<HTMLElement>('#person-form-error')!;
    expect(region.getAttribute('tabindex')).toBe('-1');
    expect(document.activeElement).toBe(region);
  });

  // US-008-FE/AC-19
  it('US-008-FE/AC-19 Back is a real link to /app/people: no request, values discarded, no dialog', async () => {
    const dialog = vi.spyOn(window, 'confirm');
    const m = await openNew();
    await fill(m, valid);
    const back = backLink(m)!;
    expect(back.tagName).toBe('A');
    back.click(); // a real <a href> is also activated by Enter in a browser
    await m.settle();
    expect(m.router.url).toBe('/app/people');
    m.http.expectNone(() => true);
    expect(dialog).not.toHaveBeenCalled();
    expect(m.el.querySelector('form')).toBeNull();
  });

  // US-008-FE/AC-20
  it('US-008-FE/AC-20 labels, associated messages, aria-invalid, novalidate, submit button, single h1', async () => {
    const m = await openNew();
    expect(m.el.querySelectorAll('h1')).toHaveLength(1);
    const form = m.el.querySelector('form')!;
    expect(form.hasAttribute('novalidate')).toBe(true);
    expect(saveButton(m).type).toBe('submit');
    expect(form.contains(saveButton(m))).toBe(true);
    for (const f of fieldOrder) {
      const label = m.el.querySelector<HTMLLabelElement>(`label[for="person-${f}"]`)!;
      expect(label.htmlFor).toBe(field(m, f).id);
      expect(field(m, f).getAttribute('aria-invalid')).toBeNull();
    }
    await save(m);
    for (const f of ['name', 'surname', 'dateOfBirth'] as const) {
      const msg = m.el.querySelector(`#person-${f}-error`)!;
      expect(msg.tagName).toBe('P'); // text element
      expect(field(m, f).getAttribute('aria-describedby')).toBe(msg.id);
      expect(field(m, f).getAttribute('aria-invalid')).toBe('true');
    }
    expect(field(m, 'dateOfDeath').getAttribute('aria-invalid')).toBeNull();
    expect(field(m, 'dateOfDeath').getAttribute('aria-describedby')).toBeNull();
    await typeIn(m, 'name', 'A');
    expect(field(m, 'name').getAttribute('aria-invalid')).toBeNull();
    // every control is a real a, input, select or button
    m.el.querySelectorAll('main a').forEach((a) => expect(a.getAttribute('href')).toBeTruthy());
    expect(m.el.querySelectorAll('[role="button"], [role="link"]')).toHaveLength(0);
    expect(m.el.querySelectorAll('[tabindex]:not([tabindex="-1"]):not([tabindex="0"])')).toHaveLength(0);

    const loading = await mount(formRoutes, '/app/people/1');
    expect(loading.el.querySelector('[role="status"]')).not.toBeNull();
    expect(loading.el.querySelectorAll('h1')).toHaveLength(1);
    loading.http.expectOne('/people/1').flush(alive);
  });

  // US-008-FE/AC-21
  describe.each(['en', 'pt'] as const)('US-008-FE/AC-21 no raw key is visible in %s', (lang) => {
    const visible = (m: Mounted) => text(m.el.querySelector('main')!);
    it('create, field messages, form-level message', async () => {
      const m = await openNew();
      await switchLanguage(m, lang);
      expect(visible(m)).not.toMatch(RAW_KEY);
      expect(m.el.querySelector('h1')?.textContent).toBe(translations[lang].people.form.titleCreate);
      await save(m);
      expect(visible(m)).not.toMatch(RAW_KEY);
      expect(message(m, 'name')).toBe(translations[lang].fieldErrors.REQUIRED);
      await fill(m, valid);
      await save(m);
      fail(m.http.expectOne('/people'), 403, { code: 'FORBIDDEN' });
      await m.settle();
      expect(formAlert(m)).toBe(translations[lang].errors.FORBIDDEN);
      expect(visible(m)).not.toMatch(RAW_KEY);
    });
    it('loading, loaded, not found and generic error', async () => {
      const loading = await mount(formRoutes, '/app/people/5');
      await switchLanguage(loading, lang);
      expect(loading.el.querySelector('[role="status"]')?.textContent).toBe(translations[lang].people.form.loading);
      expect(visible(loading)).not.toMatch(RAW_KEY);
      loading.http.expectOne('/people/5').flush(person);
      await loading.settle();
      expect(visible(loading)).not.toMatch(RAW_KEY);
      expect(text(saveButton(loading))).toBe(translations[lang].people.form.save);

      const notFound = await mount(formRoutes, '/app/people/9');
      await switchLanguage(notFound, lang);
      fail(notFound.http.expectOne('/people/9'), 404, { code: 'PERSON_NOT_FOUND' });
      await notFound.settle();
      expect(visible(notFound)).not.toMatch(RAW_KEY);
      expect(formAlert(notFound)).toBe(translations[lang].errors.PERSON_NOT_FOUND);

      const generic = await mount(formRoutes, '/app/people/9');
      await switchLanguage(generic, lang);
      fail(generic.http.expectOne('/people/9'), 500, null);
      await generic.settle();
      expect(visible(generic)).not.toMatch(RAW_KEY);
      expect(formAlert(generic)).toBe(translations[lang].errors.GENERIC);
      expect(text(generic.el.querySelector('button')!)).toBe(translations[lang].common.retry);
    });
  });

  // US-008-FE/AC-21
  it('US-008-FE/AC-21 switching the language re-renders messages without losing input', async () => {
    const m = await openNew();
    await fill(m, { name: 'Keep me' });
    await save(m);
    expect(message(m, 'surname')).toBe(translations.en.fieldErrors.REQUIRED);
    await switchLanguage(m, 'pt');
    expect(message(m, 'surname')).toBe(translations.pt.fieldErrors.REQUIRED);
    expect(m.el.querySelector('h1')?.textContent).toBe(translations.pt.people.form.titleCreate);
    expect(field(m, 'name').value).toBe('Keep me');
    await fill(m, { surname: 'x'.repeat(51) });
    await save(m);
    expect(message(m, 'surname')).toBe('Use no máximo 50 caracteres.');
    await switchLanguage(m, 'en');
    expect(message(m, 'surname')).toBe('Use at most 50 characters.');
    expect(field(m, 'name').value).toBe('Keep me');
    expect(field(m, 'surname').value).toBe('x'.repeat(51));
  });

  // US-008-FE/AC-02
  it.each([
    ['another id', '/app/people/6', 'Grace'],
    ['create mode', '/app/people/new', ''],
  ])('US-008-FE/AC-02 a param change to %s while a GET is pending drops the old GET: its late answer cannot overwrite the state', async (_n, url, name) => {
    const m = await mount(formRoutes, '/app/people/5');
    const old = m.http.expectOne('/people/5');
    await m.router.navigateByUrl(url);
    await m.settle();
    expect(old.cancelled).toBe(true);
    expect(() => old.flush(person)).toThrow(); // the late answer cannot be delivered

    if (url !== '/app/people/new') m.http.expectOne('/people/6').flush(alive);
    await m.settle();
    expect(m.el.querySelector('[role="status"]')).toBeNull();
    expect(field(m, 'name').value).toBe(name);
    expect(field(m, 'surname').value).toBe(name === '' ? '' : 'Murray');
    expect(m.el.querySelector('h1')?.textContent).toBe(name === '' ? t.people.form.titleCreate : t.people.form.titleEdit);
  });

  // US-008-FE/AC-12
  it('US-008-FE/AC-12 leaving the page during a save: the late answer does not navigate', async () => {
    const m = await mount([...formRoutes, { path: 'elsewhere', component: StubPage }], '/app/people/new');
    await fill(m, valid);
    await save(m);
    const req = m.http.expectOne('/people');
    const navigate = vi.spyOn(m.router, 'navigate');

    await m.router.navigateByUrl('/elsewhere');
    await m.settle();
    expect(req.cancelled).toBe(true);
    expect(() => req.flush({ id: 9 }, { status: 201, statusText: 'Created' })).toThrow();
    await m.settle();
    expect(navigate).not.toHaveBeenCalled();
    expect(m.router.url).toBe('/elsewhere');
  });

  // US-008-FE/AC-13
  it('US-008-FE/AC-13 a param change during an update drops that save: it does not navigate and the new form can save', async () => {
    const m = await openEdit();
    await save(m);
    const req = m.http.expectOne('/people/5');
    const navigate = vi.spyOn(m.router, 'navigate');

    await m.router.navigateByUrl('/app/people/6');
    await m.settle();
    expect(req.cancelled).toBe(true);
    m.http.expectOne('/people/6').flush(alive);
    await m.settle();
    expect(navigate).not.toHaveBeenCalled();
    expect(m.router.url).toBe('/app/people/6');
    expect(saveButton(m).disabled).toBe(false);
  });

  // US-008-FE/AC-06
  it('US-008-FE/AC-06 focus moves to the alert after a failed load and to the loading region after "Try again", never to the body', async () => {
    const m = await mount(formRoutes, '/app/people/5');
    fail(m.http.expectOne('/people/5'), 500, null);
    await m.settle();
    expect(document.activeElement).toBe(m.el.querySelector('[role="alert"]'));

    const retry = () => Array.from(m.el.querySelectorAll('button')).find((b) => text(b) === t.common.retry)!;
    retry().click();
    await m.settle();
    expect(document.activeElement).toBe(m.el.querySelector('[role="status"]'));

    fail(m.http.expectOne('/people/5'), 503, null);
    await m.settle();
    expect(document.activeElement).toBe(m.el.querySelector('[role="alert"]'));

    retry().click();
    await m.settle();
    m.http.expectOne('/people/5').flush(person);
    await m.settle();
    expect(document.activeElement).not.toBe(document.body);
    expect(document.activeElement).toBe(m.el.querySelector('h1'));
  });

  // US-008-FE/AC-05
  it('US-008-FE/AC-05 focus moves to the alert after a failed load that has no Try again', async () => {
    const m = await mount(formRoutes, '/app/people/99');
    fail(m.http.expectOne('/people/99'), 404, { code: 'PERSON_NOT_FOUND' });
    await m.settle();
    expect(document.activeElement).toBe(m.el.querySelector('[role="alert"]'));
  });

  // US-008-FE/AC-20
  it('US-008-FE/AC-20 the required inputs have aria-required="true" and the optional one has none', async () => {
    const m = await openNew();
    for (const f of ['name', 'surname', 'dateOfBirth'] as const) expect(field(m, f).getAttribute('aria-required')).toBe('true');
    expect(field(m, 'dateOfDeath').hasAttribute('aria-required')).toBe(false);
  });
});

describe('Blank rule (US-008-FE)', () => {
  // US-008-FE/AC-07
  it('US-008-FE/AC-07 the blank rule is exactly Java Character.isWhitespace for every code point', () => {
    const range = (from: number, to: number) => Array.from({ length: to - from + 1 }, (_, i) => from + i);
    const whitespace = [
      ...range(0x09, 0x0d),
      ...range(0x1c, 0x20),
      0x1680,
      ...range(0x2000, 0x2006),
      ...range(0x2008, 0x200a),
      0x2028,
      0x2029,
      0x205f,
      0x3000,
    ];
    const notWhitespace = [0x00a0, 0x2007, 0x202f, 0xfeff, 0x85, 0x200b, 0x180e, 0x08, 0x0e, 0x1b, 0x21, 0x41];
    for (const cp of whitespace) expect(isBlank(String.fromCodePoint(cp)), `U+${cp.toString(16)}`).toBe(true);
    for (const cp of notWhitespace) expect(isBlank(String.fromCodePoint(cp)), `U+${cp.toString(16)}`).toBe(false);
    expect(isBlank('')).toBe(true);
    expect(isBlank(' \u3000\t')).toBe(true);
    expect(isBlank(' \u00A0 ')).toBe(false);
    expect(isBlank('😀')).toBe(false);
  });
});
