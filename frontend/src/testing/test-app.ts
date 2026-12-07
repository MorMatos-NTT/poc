import { PlatformLocation } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, Injectable } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router, Routes } from '@angular/router';
import { provideTransloco, TranslocoLoader } from '@jsverse/transloco';
import { of } from 'rxjs';
import en from '../../public/i18n/en.json';
import pt from '../../public/i18n/pt.json';
import { App } from '../app/app';
import { registerAppLocales } from '../app/i18n/locales';

/** Empty page used as a stub route target. */
@Component({ selector: 'app-stub-page', template: '' })
export class StubPage {}

/** Real `en.json` and `pt.json` through Transloco. */
@Injectable()
class JsonLoader implements TranslocoLoader {
  getTranslation(lang: string) {
    return of(lang === 'pt' ? pt : en);
  }
}

export const translations = { en, pt };

export function provideTestApp(routes: Routes) {
  registerAppLocales(); // `pt-PT` registered with registerLocaleData in the test setup
  return [
    provideRouter(routes),
    provideHttpClient(),
    provideHttpClientTesting(),
    provideTransloco({
      config: { availableLangs: ['en', 'pt'], defaultLang: 'en', fallbackLang: 'en', reRenderOnLangChange: true },
      loader: JsonLoader,
    }),
  ];
}

export interface Mounted {
  fixture: ComponentFixture<App>;
  http: HttpTestingController;
  router: Router;
  el: HTMLElement;
  /** Wait for pending work and render. */
  settle: () => Promise<void>;
}

function create(routes: Routes) {
  TestBed.resetTestingModule(); // a test may mount more than once
  TestBed.configureTestingModule({ providers: provideTestApp(routes) });
  const fixture = TestBed.createComponent(App);
  const router = TestBed.inject(Router);
  const http = TestBed.inject(HttpTestingController);
  const settle = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const mounted: Mounted = { fixture, http, router, el: fixture.nativeElement as HTMLElement, settle };
  return mounted;
}

/** Mounts the application shell, then navigates to `url` (optionally with router navigation state). */
export async function mount(routes: Routes, url: string, state?: Record<string, unknown>): Promise<Mounted> {
  const m = create(routes);
  await m.settle();
  await m.router.navigateByUrl(url, state ? { state } : undefined);
  await m.settle();
  return m;
}

/**
 * Mounts the shell as a browser does on a reload: the history entry already holds `entryState`
 * (as the router wrote it, with its own keys) and the router runs its initial navigation to `url`.
 */
export async function mountReloaded(routes: Routes, url: string, entryState: Record<string, unknown>): Promise<Mounted> {
  const m = create(routes);
  await m.settle();
  TestBed.inject(PlatformLocation).replaceState(entryState, '', url);
  m.router.initialNavigation();
  await m.settle();
  return m;
}

/** The state of the current history entry. */
export const historyState = () => TestBed.inject(PlatformLocation).getState() as Record<string, unknown> | null;

/** Back or Forward in the browser: the history entry is restored and a `popstate` event is fired. */
export async function historyGo(m: Mounted, delta: -1 | 1): Promise<void> {
  m.router.initialNavigation(); // registers the popstate listener as the bootstrap does; a navigation was already requested
  TestBed.inject(PlatformLocation).historyGo?.(delta);
  await new Promise((resolve) => setTimeout(resolve)); // the router handles popstate in a timeout
  await m.settle();
}

export const text = (el: Element) => (el.textContent ?? '').replace(/\s+/g, ' ').trim();

/** A raw translation key shown to the user, for example `people.list.title`. */
export const RAW_KEY = /\b(?:app|common|people|errors|fieldErrors)\.[A-Za-z]+(?:\.[A-Za-z]+)*\b/;

export async function switchLanguage(m: Mounted, lang: 'en' | 'pt') {
  const select = m.el.querySelector<HTMLSelectElement>('#language')!;
  select.value = lang;
  select.dispatchEvent(new Event('change'));
  await m.settle();
}
