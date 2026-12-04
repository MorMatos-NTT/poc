import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { DevUserSelector } from './dev/dev-tools';
import { LanguageService } from './i18n/language.service';

@Component({
  imports: [RouterOutlet, TranslocoDirective, DevUserSelector],
  selector: 'app-root',
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly language = inject(LanguageService);

  protected choose(lang: string) {
    this.language.set(lang);
  }
}
