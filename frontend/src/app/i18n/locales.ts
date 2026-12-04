import { registerLocaleData } from '@angular/common';
import localePt from '@angular/common/locales/pt-PT';

/** Application language -> Angular locale used by the locale-aware pipes. `en-US` is built in. */
export const ANGULAR_LOCALES = { en: 'en-US', pt: 'pt-PT' } as const;
export type AppLang = keyof typeof ANGULAR_LOCALES;
export const APP_LANGS = Object.keys(ANGULAR_LOCALES) as AppLang[];

let registered = false;

export function registerAppLocales(): void {
  if (registered) return;
  registerLocaleData(localePt, 'pt-PT');
  registered = true;
}
