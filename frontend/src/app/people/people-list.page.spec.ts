import { HttpTestingController, TestRequest } from '@angular/common/http/testing';
import { formatDate, PlatformLocation } from '@angular/common';
import { TestBed } from '@angular/core/testing';
import { Routes } from '@angular/router';
import { routes } from '../app.routes';
import { ApiError, ErrorCode, Person } from './api-types';
import { PeopleListPage } from './people-list.page';
import {
  historyGo,
  historyState,
  Mounted,
  mount,
  mountReloaded,
  RAW_KEY,
  StubPage,
  switchLanguage,
  text,
  translations,
} from '../../testing/test-app';

// Stub routes: this story is testable without US-008-FE (the form is not rendered here).
const listRoutes: Routes = [
  { path: 'app/people', component: PeopleListPage },
  { path: 'app/people/new', component: StubPage },
  { path: 'app/people/:id', component: StubPage },
];

const ada: Person = { id: 2, name: 'Ada', surname: 'Lovelace', dateOfBirth: '1815-12-10', dateOfDeath: '1852-11-27' };
const grace: Person = { id: 1, name: 'Grace', surname: 'Murray', dateOfBirth: '1980-05-17', dateOfDeath: null };
const alan: Person = { id: 7, name: 'Alan', surname: 'Zed', dateOfBirth: '1912-06-23', dateOfDeath: null };

const apiError = (code: ErrorCode): ApiError => ({ code });
const fail = (req: TestRequest, status: number, body: ApiError | string | null) =>
  req.flush(body, { status, statusText: `status ${status}` });
const networkError = (req: TestRequest) => req.error(new ProgressEvent('error'));

const openList = (state?: Record<string, unknown>) => mount(listRoutes, '/app/people', state);
const rows = (el: HTMLElement) => Array.from(el.querySelectorAll('tbody tr'));
const cells = (row: Element) => Array.from(row.querySelectorAll('td')).map((c) => text(c));
const alertText = (el: HTMLElement) => el.querySelector('[role="alert"]')?.textContent?.trim();
const t = translations.en;

async function answer(m: Mounted, people: Person[]) {
  m.http.expectOne('/people').flush(people);
  await m.settle();
}

describe('Translation files (US-006-FE, US-008-FE)', () => {
  // US-006-FE/AC-14, US-008-FE/AC-21
  it('US-006-FE/AC-14 US-008-FE/AC-21 en.json and pt.json have identical keys', () => {
    const keys = (o: object, p = ''): string[] =>
      Object.entries(o).flatMap(([k, v]) => (typeof v === 'object' ? keys(v, `${p}${k}.`) : [`${p}${k}`]));
    expect(keys(translations.pt).sort()).toEqual(keys(translations.en).sort());
  });
});

describe('People list page (US-006-FE)', () => {
  afterEach(() => TestBed.inject(HttpTestingController).verify());

  // US-006-FE/AC-01
  it('US-006-FE/AC-01 redirects / and /app to /app/people', async () => {
    for (const url of ['/', '/app']) {
      const m = await mount(routes, url);
      expect(m.router.url).toBe('/app/people');
      await answer(m, []);
      expect(m.el.querySelector('h1')?.textContent).toBe(t.people.list.title);
    }
  });

  // US-006-FE/AC-01
  it.each(['/app/nowhere', '/app/people/1/extra', '/app/people/new/x', '/app/a/b/c'])(
    'US-006-FE/AC-01 the unknown URL %s redirects to /app/people',
    async (url) => {
      const m = await mount(routes, url);
      expect(m.router.url).toBe('/app/people');
      await answer(m, []);
      expect(m.el.querySelector('h1')?.textContent).toBe(t.people.list.title);
    },
  );

  // US-006-FE/AC-02
  it('US-006-FE/AC-02 sends exactly one GET /people and shows only the loading indicator until it answers', async () => {
    const m = await openList();
    const req = m.http.expectOne('/people');
    expect(req.request.method).toBe('GET');
    expect(req.request.urlWithParams).toBe('/people');
    expect(req.request.params.keys()).toEqual([]);
    expect(req.request.body).toBeNull();

    const status = m.el.querySelector('[role="status"]');
    expect(status?.textContent).toBe(t.people.list.loading);
    expect(m.el.querySelector('table')).toBeNull();
    expect(m.el.querySelector('[role="alert"]')).toBeNull();
    expect(text(m.el)).not.toContain(t.people.list.empty);

    req.flush([ada]);
    await m.settle();
    expect(m.el.querySelector('[role="status"]')).toBeNull();
  });

  // US-006-FE/AC-03
  it('US-006-FE/AC-03 shows one row per person in the order received, without id', async () => {
    const m = await openList();
    await answer(m, [grace, ada, alan]); // received order, not sorted by the client

    const headers = Array.from(m.el.querySelectorAll('thead th')).map((h) => text(h));
    expect(headers).toEqual([t.people.fields.name, t.people.fields.surname, t.people.fields.dateOfBirth, t.people.fields.dateOfDeath]);
    expect(rows(m.el).map((r) => cells(r).slice(0, 2))).toEqual([
      ['Grace', 'Murray'],
      ['Ada', 'Lovelace'],
      ['Alan', 'Zed'],
    ]);
    expect(m.el.querySelector('[role="status"]')).toBeNull();
    // the id is not displayed anywhere in the table (only in the link target)
    expect(rows(m.el).map((r) => cells(r).join('|')).join('|')).not.toMatch(/\b(?:1|2|7)\b(?!\d)/);
  });

  // US-006-FE/AC-04
  it('US-006-FE/AC-04 renders dates with the date pipe (mediumDate) and the locale of the active language', async () => {
    const m = await openList();
    await answer(m, [ada, grace]);

    const [adaRow, graceRow] = rows(m.el).map(cells);
    expect(adaRow[2]).toBe(formatDate('1815-12-10', 'mediumDate', 'en-US'));
    expect(adaRow[2]).toBe('Dec 10, 1815');
    expect(adaRow[3]).toBe(formatDate('1852-11-27', 'mediumDate', 'en-US'));
    expect(graceRow[2]).toBe(formatDate('1980-05-17', 'mediumDate', 'en-US'));
    // unknown date of death: empty cell, no placeholder, no "null"
    expect(graceRow[3]).toBe('');

    await switchLanguage(m, 'pt');
    const [adaPt, gracePt] = rows(m.el).map(cells);
    expect(adaPt[2]).toBe(formatDate('1815-12-10', 'mediumDate', 'pt-PT'));
    expect(adaPt[2]).toBe('10/12/1815');
    expect(adaPt[3]).toBe(formatDate('1852-11-27', 'mediumDate', 'pt-PT'));
    expect(gracePt[3]).toBe('');
    expect(text(m.el)).not.toContain('null');
  });

  // US-006-FE/AC-04
  describe('US-006-FE/AC-04 no time-zone shift under a real non-UTC process time zone', () => {
    // `@types/node` is not a dependency: reach the Node process through globalThis.
    const env = (globalThis as unknown as { process: { env: Record<string, string | undefined> } }).process.env;
    const original = env['TZ'];
    afterEach(() => {
      if (original === undefined) delete env['TZ'];
      else env['TZ'] = original;
    });

    // [zone, getTimezoneOffset() in January, local day of the UTC-midnight instant of 2000-01-01]
    it.each<[string, number, number]>([
      ['Pacific/Pago_Pago', 660, 31], // UTC-11: a UTC-based conversion would show the previous day
      ['America/Los_Angeles', 480, 31],
      ['Pacific/Kiritimati', -840, 1], // UTC+14
    ])('%s', async (zone, offset, naiveDay) => {
      env['TZ'] = zone;
      // the zone really took effect (otherwise this test would be vacuous)
      expect(new Date(2000, 0, 1).getTimezoneOffset()).toBe(offset);
      expect(new Date('2000-01-01').getDate()).toBe(naiveDay);

      const people: Person[] = [
        { id: 1, name: 'A', surname: 'A', dateOfBirth: '1815-12-10', dateOfDeath: '1852-11-27' },
        { id: 2, name: 'B', surname: 'B', dateOfBirth: '2000-01-01', dateOfDeath: '1999-12-31' },
      ];
      const m = await openList();
      await answer(m, people);
      expect(rows(m.el).map((r) => cells(r).slice(2))).toEqual([
        ['Dec 10, 1815', 'Nov 27, 1852'],
        ['Jan 1, 2000', 'Dec 31, 1999'],
      ]);
      await switchLanguage(m, 'pt');
      expect(rows(m.el).map((r) => cells(r).slice(2))).toEqual([
        ['10/12/1815', '27/11/1852'],
        ['01/01/2000', '31/12/1999'],
      ]);
    });
  });

  // US-006-FE/AC-05
  it('US-006-FE/AC-05 the name is a real link to /app/people/{id} and navigates on activation', async () => {
    const m = await openList();
    await answer(m, [ada]);

    const link = m.el.querySelector<HTMLAnchorElement>('tbody a')!;
    expect(link.tagName).toBe('A');
    expect(link.getAttribute('href')).toBe('/app/people/2');
    expect(text(link)).toBe('Ada'); // accessible name = the person's name
    link.click(); // a real <a href> is also activated by Enter in a browser
    await m.settle();
    expect(m.router.url).toBe('/app/people/2');
  });

  // US-006-FE/AC-06
  it('US-006-FE/AC-06 the Add person link is present in every state and navigates to /app/people/new', async () => {
    const m = await openList();
    const addLink = () => m.el.querySelector<HTMLAnchorElement>('a[href="/app/people/new"]');

    expect(text(addLink()!)).toBe(t.people.list.add); // loading
    m.http.expectOne('/people').flush([ada]);
    await m.settle();
    expect(text(addLink()!)).toBe(t.people.list.add); // list

    m.fixture.destroy();
    const empty = await openList();
    await answer(empty, []);
    expect(text(empty.el.querySelector('a[href="/app/people/new"]')!)).toBe(t.people.list.add); // empty

    const failed = await openList();
    fail(failed.http.expectOne('/people'), 500, null);
    await failed.settle();
    const link = failed.el.querySelector<HTMLAnchorElement>('a[href="/app/people/new"]')!; // error
    expect(link.tagName).toBe('A');
    link.click();
    await failed.settle();
    expect(failed.router.url).toBe('/app/people/new');
  });

  // US-006-FE/AC-07
  it('US-006-FE/AC-07 shows the empty state for [] (not an error) and keeps the Add person link', async () => {
    const m = await openList();
    await answer(m, []);
    expect(text(m.el)).toContain(t.people.list.empty);
    expect(m.el.querySelector('table')).toBeNull();
    expect(m.el.querySelector('[role="alert"]')).toBeNull();
    expect(m.el.querySelector('a[href="/app/people/new"]')).not.toBeNull();
  });

  // US-006-FE/AC-08
  it.each([
    ['created', t.people.list.created],
    ['updated', t.people.list.updated],
  ])('US-006-FE/AC-08 shows the %s success notice once, from the router navigation state', async (saved, message) => {
    const m = await openList({ saved });
    await answer(m, [ada]);
    const notice = Array.from(m.el.querySelectorAll('[role="status"]')).find((n) => text(n) === message);
    expect(notice).toBeDefined();
    // above the list
    expect(notice!.compareDocumentPosition(m.el.querySelector('table')!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();

    // consumed once: a new navigation to the list without state shows no message
    await m.router.navigateByUrl('/app/people/new');
    await m.settle();
    await m.router.navigateByUrl('/app/people');
    await m.settle();
    await answer(m, [ada]);
    expect(text(m.el)).not.toContain(message);
    expect(m.el.querySelector('[role="status"]')).toBeNull();
  });

  // US-006-FE/AC-08
  it.each([[undefined], [{}], [{ saved: 'deleted' }], [{ saved: true }]])(
    'US-006-FE/AC-08 shows no message for missing or other state %j',
    async (state) => {
      const m = await openList(state as Record<string, unknown> | undefined);
      await answer(m, [ada]);
      expect(text(m.el)).not.toContain(t.people.list.created);
      expect(text(m.el)).not.toContain(t.people.list.updated);
      expect(m.el.querySelector('[role="status"]')).toBeNull();
    },
  );

  // US-006-FE/AC-08
  it('US-006-FE/AC-08 a reload (initial navigation) whose history entry still carries saved shows no message and cleans the entry', async () => {
    const m = await mountReloaded(listRoutes, '/app/people', { saved: 'created', navigationId: 7, ɵrouterPageId: 7 });
    await answer(m, [ada]);
    expect(text(m.el)).not.toContain(t.people.list.created);
    expect(m.el.querySelector('[role="status"]')).toBeNull();
    expect(historyState()).not.toHaveProperty('saved');
  });

  // US-006-FE/AC-08
  it.each(['created', 'updated'])('US-006-FE/AC-08 %s: after the notice is shown the history entry no longer carries it, so a reload shows nothing', async (saved) => {
    const first = await openList({ saved });
    await answer(first, [ada]);
    expect(first.el.querySelector('[role="status"]')).not.toBeNull();

    const entry = historyState();
    expect(entry).not.toHaveProperty('saved');
    expect(entry).toHaveProperty('navigationId'); // the router's own keys are kept

    const reloaded = await mountReloaded(listRoutes, '/app/people', entry!);
    await answer(reloaded, [ada]);
    expect(reloaded.el.querySelector('[role="status"]')).toBeNull();
    expect(text(reloaded.el)).not.toContain(t.people.list[saved as 'created' | 'updated']);
  });

  // US-006-FE/AC-08
  it('US-006-FE/AC-08 Back/Forward (popstate) restoring an entry that carries saved shows no message', async () => {
    const m = await openList();
    await answer(m, [ada]);
    // the entry of the list carries `saved` again, as if it had been written by an earlier visit
    TestBed.inject(PlatformLocation).replaceState({ ...historyState(), saved: 'created' }, '', '/app/people');
    await m.router.navigateByUrl('/app/people/new');
    await m.settle();

    await historyGo(m, -1); // Back: popstate with the restored state { saved: 'created', navigationId, ... }
    expect(m.router.url).toBe('/app/people');
    await answer(m, [ada]);
    expect(m.el.querySelector('h1')?.textContent).toBe(t.people.list.title);
    expect(m.el.querySelector('[role="status"]')).toBeNull();
    expect(historyState()).not.toHaveProperty('saved');

    await historyGo(m, 1); // Forward to the form and Back again: still nothing
    await historyGo(m, -1);
    await answer(m, [ada]);
    expect(m.el.querySelector('[role="status"]')).toBeNull();
  });

  // US-006-FE/AC-08
  it('US-006-FE/AC-08 a notice shown by a navigation of the app is not replayed by Back after leaving the list', async () => {
    const m = await openList({ saved: 'updated' });
    await answer(m, [ada]);
    expect(text(m.el)).toContain(t.people.list.updated);
    await m.router.navigateByUrl('/app/people/new');
    await m.settle();
    await historyGo(m, -1);
    await answer(m, [ada]);
    expect(m.el.querySelector('[role="status"]')).toBeNull();
  });

  // US-006-FE/AC-09
  it('US-006-FE/AC-09 401 UNAUTHENTICATED: translated alert, no table, no redirect', async () => {
    const m = await openList();
    fail(m.http.expectOne('/people'), 401, apiError('UNAUTHENTICATED'));
    await m.settle();
    expect(alertText(m.el)).toBe(t.errors.UNAUTHENTICATED);
    expect(m.el.querySelector('table')).toBeNull();
    expect(m.router.url).toBe('/app/people');
  });

  // US-006-FE/AC-10
  it('US-006-FE/AC-10 403 FORBIDDEN: translated alert, no table', async () => {
    const m = await openList();
    fail(m.http.expectOne('/people'), 403, apiError('FORBIDDEN'));
    await m.settle();
    expect(alertText(m.el)).toBe(t.errors.FORBIDDEN);
    expect(m.el.querySelector('table')).toBeNull();
  });

  // US-006-FE/AC-11
  it.each<[string, (r: TestRequest) => void]>([
    ['network error', networkError],
    ['500 with a known code', (r) => fail(r, 500, apiError('FORBIDDEN'))],
    ['503 without body', (r) => fail(r, 503, null)],
    ['4xx with an unknown code', (r) => r.flush({ code: 'TEAPOT' }, { status: 418, statusText: 'x' })],
    ['4xx without code', (r) => r.flush({ message: 'boom' }, { status: 400, statusText: 'x' })],
    ['4xx with a non-string code', (r) => r.flush({ code: 42 }, { status: 400, statusText: 'x' })],
    ['4xx with a field code as response code', (r) => r.flush({ code: 'REQUIRED' }, { status: 400, statusText: 'x' })],
    ['4xx with a body that is not JSON', (r) => fail(r, 400, '<html>stack trace</html>')],
  ])('US-006-FE/AC-11 shows errors.GENERIC for %s, never status, body or stack trace', async (_name, respond) => {
    const m = await openList();
    respond(m.http.expectOne('/people'));
    await m.settle();
    expect(alertText(m.el)).toBe(t.errors.GENERIC);
    expect(m.el.querySelector('table')).toBeNull();
    expect(text(m.el)).not.toMatch(/\b(?:400|418|500|503|0)\b|TEAPOT|stack trace|boom/);
  });

  // US-006-FE/AC-11
  it('US-006-FE/AC-11 another 4xx with a known code shows the message of that code', async () => {
    const m = await openList();
    fail(m.http.expectOne('/people'), 404, apiError('PERSON_NOT_FOUND'));
    await m.settle();
    expect(alertText(m.el)).toBe(t.errors.PERSON_NOT_FOUND);
  });

  // US-006-FE/AC-12
  it('US-006-FE/AC-12 "Try again" shows loading, sends GET /people once and replaces the error', async () => {
    const m = await openList();
    fail(m.http.expectOne('/people'), 500, null);
    await m.settle();

    const retry = Array.from(m.el.querySelectorAll('button')).find((b) => text(b) === t.common.retry)!;
    retry.click();
    await m.settle();
    expect(m.el.querySelector('[role="status"]')?.textContent).toBe(t.people.list.loading);
    expect(m.el.querySelector('[role="alert"]')).toBeNull();
    m.http.expectOne('/people').flush([ada]); // exactly one request
    await m.settle();
    expect(rows(m.el)).toHaveLength(1);
    expect(m.el.querySelector('[role="alert"]')).toBeNull();

    // and a successful answer may also replace the error with the empty state
    const m2 = await openList();
    fail(m2.http.expectOne('/people'), 403, apiError('FORBIDDEN'));
    await m2.settle();
    m2.el.querySelector<HTMLButtonElement>('button')!.click();
    await m2.settle();
    await answer(m2, []);
    expect(text(m2.el)).toContain(t.people.list.empty);
  });

  // US-006-FE/AC-12
  it('US-006-FE/AC-12 focus moves to the alert after a failed load and to the loading region after "Try again", never to the body', async () => {
    const m = await openList();
    fail(m.http.expectOne('/people'), 500, null);
    await m.settle();
    expect(document.activeElement).toBe(m.el.querySelector('[role="alert"]'));

    const retry = () => Array.from(m.el.querySelectorAll('button')).find((b) => text(b) === t.common.retry)!;
    retry().click();
    await m.settle();
    expect(document.activeElement).toBe(m.el.querySelector('[role="status"]#list-loading'));

    fail(m.http.expectOne('/people'), 503, null);
    await m.settle();
    expect(document.activeElement).toBe(m.el.querySelector('[role="alert"]'));

    retry().click();
    await m.settle();
    m.http.expectOne('/people').flush([ada]);
    await m.settle();
    expect(document.activeElement).not.toBe(document.body);
    expect(document.activeElement).toBe(m.el.querySelector('h1'));
  });

  // US-006-FE/AC-13
  it('US-006-FE/AC-13 switching the language re-renders texts and dates without reload or new request', async () => {
    const m = await openList();
    await answer(m, [ada]);
    const pt = translations.pt;

    expect(document.documentElement.lang).toBe('en');
    await switchLanguage(m, 'pt');
    m.http.expectNone('/people');
    expect(document.documentElement.lang).toBe('pt');
    expect(m.el.querySelector('h1')?.textContent).toBe(pt.people.list.title);
    expect(text(m.el.querySelector('thead')!)).toContain(pt.people.fields.dateOfBirth);
    expect(text(m.el.querySelector('a[href="/app/people/new"]')!)).toBe(pt.people.list.add);
    expect(text(m.el.querySelector('caption')!)).toBe(pt.people.list.caption);
    expect(text(m.el.querySelector('label[for="language"]')!)).toBe(pt.common.language);
    expect(cells(rows(m.el)[0])[2]).toBe(formatDate('1815-12-10', 'mediumDate', 'pt-PT'));

    await switchLanguage(m, 'en');
    m.http.expectNone('/people');
    expect(document.documentElement.lang).toBe('en');
    expect(m.el.querySelector('h1')?.textContent).toBe(t.people.list.title);
    expect(cells(rows(m.el)[0])[2]).toBe('Dec 10, 1815');
  });

  // US-006-FE/AC-14
  describe.each(['en', 'pt'] as const)('US-006-FE/AC-14 no raw key is visible in %s', (lang) => {
    const states: [string, (m: Mounted) => Promise<void>][] = [
      ['loading', async () => undefined],
      ['list', (m) => answer(m, [ada, grace])],
      ['empty', (m) => answer(m, [])],
      ...(['UNAUTHENTICATED', 'FORBIDDEN', 'PERSON_NOT_FOUND', 'VALIDATION_FAILED', 'MALFORMED_REQUEST'] as const).map(
        (code): [string, (m: Mounted) => Promise<void>] => [
          `error ${code}`,
          async (m) => {
            fail(m.http.expectOne('/people'), 400, apiError(code));
            await m.settle();
          },
        ],
      ),
      [
        'error GENERIC',
        async (m) => {
          fail(m.http.expectOne('/people'), 500, null);
          await m.settle();
        },
      ],
    ];
    it.each(states)('state: %s', async (_name, arrange) => {
      const m = await openList({ saved: 'created' });
      await switchLanguage(m, lang);
      await arrange(m);
      const visible = text(m.el.querySelector('main')!) + ' ' + text(m.el.querySelector('header label')!);
      expect(visible).not.toMatch(RAW_KEY);
      expect(visible.length).toBeGreaterThan(0);
      // every visible string of the page comes from the active language file
      expect(text(m.el.querySelector('h1')!)).toBe(translations[lang].people.list.title);
      m.http.match('/people').forEach((r) => r.flush([])); // the loading state leaves one request open
    });
  });

  // US-006-FE/AC-15
  it('US-006-FE/AC-15 landmarks, headings, table semantics, roles and keyboard-reachable controls', async () => {
    const m = await openList();
    await answer(m, [ada, grace]);

    expect(m.el.querySelectorAll('header')).toHaveLength(1);
    expect(m.el.querySelector('header #language')).not.toBeNull(); // language selector inside header
    expect(m.el.querySelectorAll('main')).toHaveLength(1);
    expect(m.el.querySelectorAll('h1')).toHaveLength(1);
    expect(m.el.querySelector('main h1')).not.toBeNull();
    expect(m.el.querySelector('main table')).not.toBeNull();
    expect(text(m.el.querySelector('table caption')!)).toBe(t.people.list.caption);
    const ths = Array.from(m.el.querySelectorAll('thead th'));
    expect(ths).toHaveLength(4);
    ths.forEach((th) => expect(th.getAttribute('scope')).toBe('col'));

    // every interactive element is a real a (with href), button or form control; no positive tabindex
    m.el.querySelectorAll('a').forEach((a) => expect(a.getAttribute('href')).toBeTruthy());
    expect(m.el.querySelectorAll('[tabindex]:not([tabindex="-1"]):not([tabindex="0"])')).toHaveLength(0);
    expect(m.el.querySelectorAll('[role="button"], [role="link"]')).toHaveLength(0);

    // loading uses role=status, errors use role=alert (text, not colour)
    m.fixture.destroy();
    const loading = await openList();
    expect(loading.el.querySelector('main [role="status"]')?.textContent).toBe(t.people.list.loading);
    fail(loading.http.expectOne('/people'), 500, null);
    await loading.settle();
    expect(loading.el.querySelector('main [role="alert"]')?.textContent).toBe(t.errors.GENERIC);
    expect(loading.el.querySelectorAll('h1')).toHaveLength(1);
    expect(loading.el.querySelectorAll('main')).toHaveLength(1);
    loading.el.querySelectorAll('button').forEach((b) => expect(b.getAttribute('type')).toBe('button'));
  });
});
