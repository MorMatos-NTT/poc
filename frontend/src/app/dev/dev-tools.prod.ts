// Production replacement of `dev-tools.ts`: no selector, no interceptor, no header, no credentials.
import { HttpInterceptorFn } from '@angular/common/http';
import { Component } from '@angular/core';

@Component({ selector: 'app-dev-user-selector', template: '' })
export class DevUserSelector {}

export const devInterceptors: HttpInterceptorFn[] = [];
