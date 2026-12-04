import { Injectable, signal } from '@angular/core';

export const DEV_USERS = ['admin', 'registered'] as const;
export type DevUser = (typeof DEV_USERS)[number];

/** Development only: the test user whose credentials the development proxy applies. */
@Injectable({ providedIn: 'root' })
export class DevUserService {
  readonly user = signal<DevUser>('registered');
}
