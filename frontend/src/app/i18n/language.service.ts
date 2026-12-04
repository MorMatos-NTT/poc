import { DOCUMENT } from '@angular/common';
import { Injectable, computed, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Title } from '@angular/platform-browser';
import { TranslocoService } from '@jsverse/transloco';
import { ANGULAR_LOCALES, APP_LANGS, AppLang, registerAppLocales } from './locales';

/** Active application language: drives Transloco, the Angular locale of the pipes and `<html lang>`. */
@Injectable({ providedIn: 'root' })
export class LanguageService {
  private readonly transloco = inject(TranslocoService);
  private readonly document = inject(DOCUMENT);
  private readonly title = inject(Title);

  readonly languages = APP_LANGS;
  readonly lang = toSignal(this.transloco.langChanges$, { initialValue: this.transloco.getActiveLang() });
  /** Angular locale id for the active language (`en` = `en-US`, `pt` = `pt-PT`). */
  readonly locale = computed(() => ANGULAR_LOCALES[this.lang() as AppLang] ?? ANGULAR_LOCALES.en);

  constructor() {
    registerAppLocales();
    effect(() => {
      this.document.documentElement.lang = this.lang();
    });
    this.transloco.selectTranslate('app.title').subscribe((text) => this.title.setTitle(text));
  }

  set(lang: string): void {
    if ((APP_LANGS as string[]).includes(lang)) this.transloco.setActiveLang(lang);
  }
}
