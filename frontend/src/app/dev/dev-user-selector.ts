import { Component, inject } from '@angular/core';
import { DEV_USERS, DevUser, DevUserService } from './dev-user.service';

/** Development only. Its text is the only string exempt from i18n because it never ships. */
@Component({
  selector: 'app-dev-user-selector',
  templateUrl: './dev-user-selector.html',
})
export class DevUserSelector {
  protected readonly service = inject(DevUserService);
  protected readonly users = DEV_USERS;

  protected choose(user: string) {
    this.service.user.set(user as DevUser);
  }
}
