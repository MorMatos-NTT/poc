import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { LanguageService } from '../i18n/language.service';
import { Person } from './api-types';
import { ErrorKey, mapError } from './error-mapper';
import { PeopleApi } from './people-api';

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
  protected readonly locale = inject(LanguageService).locale;

  protected readonly state = signal<ListState>({ kind: 'loading' });
  /**
   * One-time success notice. Read only from the router navigation state of the navigation that creates
   * this page (never from `history.state`), so a later render without that state shows nothing.
   */
  protected readonly notice: Saved | null;

  constructor() {
    const saved: unknown = inject(Router).currentNavigation()?.extras.state?.['saved'];
    this.notice = saved === 'created' || saved === 'updated' ? saved : null;
    this.load();
  }

  protected load(): void {
    this.state.set({ kind: 'loading' });
    this.api
      .list()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (people) => this.state.set({ kind: 'ready', people }),
        error: (e: HttpErrorResponse) => this.state.set({ kind: 'error', key: mapError(e) }),
      });
  }
}
