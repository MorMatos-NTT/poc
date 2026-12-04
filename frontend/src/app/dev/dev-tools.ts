// Development tooling entry point. The production build replaces this file with `dev-tools.prod.ts`
// (angular.json, `fileReplacements`), so nothing under `src/app/dev/` ships.
import { HttpInterceptorFn } from '@angular/common/http';
import { DevUserSelector } from './dev-user-selector';
import { devUserInterceptor } from './dev-user.interceptor';

export { DevUserSelector };
export const devInterceptors: HttpInterceptorFn[] = [devUserInterceptor];
