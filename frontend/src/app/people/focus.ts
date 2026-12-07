import { Injector, afterNextRender } from '@angular/core';

/** Focuses `selector` inside `host` after the next render, once the target region exists in the DOM. */
export function focusWhenRendered(injector: Injector, host: HTMLElement, selector: string): void {
  afterNextRender(() => host.querySelector<HTMLElement>(selector)?.focus(), { injector });
}
