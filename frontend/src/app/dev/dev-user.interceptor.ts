import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { DevUserService } from './dev-user.service';

/** API paths owned by the backend: `/people` and `/people/**` (never `/app/**`). */
const API_PATH = /^\/people(\/|$)/;

/** Development only: tells the development proxy which test user to use. */
export const devUserInterceptor: HttpInterceptorFn = (req, next) => {
  const path = req.url.split(/[?#]/)[0];
  if (!API_PATH.test(path)) return next(req);
  return next(req.clone({ setHeaders: { 'X-Dev-User': inject(DevUserService).user() } }));
};
