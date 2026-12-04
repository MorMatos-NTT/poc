import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { devUserInterceptor } from './dev-user.interceptor';
import { DevUserService } from './dev-user.service';

// Development tooling only (not covered by acceptance criteria).
describe('Dev user interceptor', () => {
  function setup() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([devUserInterceptor])), provideHttpClientTesting()],
    });
    return { http: TestBed.inject(HttpClient), ctl: TestBed.inject(HttpTestingController), user: TestBed.inject(DevUserService) };
  }

  it('adds X-Dev-User (default registered) to /people and /people/** only', () => {
    const { http, ctl } = setup();
    for (const url of ['/people', '/people/5', '/people?x=1']) {
      http.get(url).subscribe();
      expect(ctl.expectOne(url).request.headers.get('X-Dev-User')).toBe('registered');
    }
    for (const url of ['/app/people', '/i18n/en.json', '/peoplex']) {
      http.get(url).subscribe();
      expect(ctl.expectOne(url).request.headers.has('X-Dev-User')).toBe(false);
    }
  });

  it('applies the selection from the next request', () => {
    const { http, ctl, user } = setup();
    http.get('/people').subscribe();
    expect(ctl.expectOne('/people').request.headers.get('X-Dev-User')).toBe('registered');
    user.user.set('admin');
    http.post('/people', {}).subscribe();
    expect(ctl.expectOne('/people').request.headers.get('X-Dev-User')).toBe('admin');
  });
});
