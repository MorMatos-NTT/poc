import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, Injector, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe, Location } from '@angular/common';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { filter, take } from 'rxjs';
import { LanguageService } from '../i18n/language.service';
import { Person } from './api-types';
import { ErrorKey, mapError } from './error-mapper';
import { PeopleApi } from './people-api';
import { focusWhenRendered } from './focus';

type ListState = { kind: 'loading' } | { kind: 'ready'; people: Person[] } | { kind: 'error'; key: ErrorKey };
type Saved = 'created' | 'updated';

@Component({
  selector: 'app-people-list-page',
  imports: [DatePipe, RouterLink, TranslocoDirective],
  templateUrl: './people-list.page.html',
  styleUrl: './people-list.page.css',
})
export class PeopleListPage {
  private readonly api = inject(PeopleApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly injector = inject(Injector);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly location = inject(Location);
  protected readonly locale = inject(LanguageService).locale;

  protected readonly state = signal<ListState>({ kind: 'loading' });
  /**
   * One-time success notice. Read only from the router navigation state of a navigation started by the
   * app (the form's save). The router copies the history entry state into the extras of the navigations
   * it restores itself (initial load or reload, and popstate: Back/Forward, both with `replaceUrl`), so
   * those are ignored, and the `saved` key is removed from the history entry once the navigation ends.
   */
  protected readonly notice: Saved | null;

  constructor() {
    const router = inject(Router);
    const navigation = router.currentNavigation();
    const own = navigation?.trigger === 'imperative' && navigation.extras.replaceUrl !== true;
    const saved: unknown = own ? navigation.extras.state?.['saved'] : undefined;
    this.notice = saved === 'created' || saved === 'updated' ? saved : null;
    router.events
      .pipe(
        filter((e) => e instanceof NavigationEnd),
        take(1),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(() => this.clearSavedFromHistory());
    this.load();
  }

  protected load(): void {
    this.state.set({ kind: 'loading' });
    this.api
      .list()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (people) => {
          const lostFocus = this.hasFocus('#list-loading');
          this.state.set({ kind: 'ready', people });
          if (lostFocus) this.focus('h1');
        },
        error: (e: HttpErrorResponse) => {
          this.state.set({ kind: 'error', key: mapError(e) });
          this.focus('#list-error');
        },
      });
  }

  protected retry(): void {
    this.load();
    this.focus('#list-loading'); // the button is removed: focus must not fall to the body
  }

  /** Removes `saved` from the current history entry (keeps the router's own keys), so a reload cannot replay it. */
  private clearSavedFromHistory(): void {
    const entry = (this.location.getState() ?? {}) as Record<string, unknown>;
    if (!('saved' in entry)) return;
    const rest = { ...entry };
    delete rest['saved'];
    this.location.replaceState(this.location.path(true), '', rest);
  }

  private hasFocus(selector: string): boolean {
    const region = this.host.nativeElement.querySelector(selector);
    return region !== null && region === document.activeElement;
  }

  private focus(selector: string): void {
    focusWhenRendered(this.injector, this.host.nativeElement, selector);
  }
}
