import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Person, PersonInput } from './api-types';

/** Thin wrapper over the contract operations; always relative URLs without the `/app` prefix. */
@Injectable({ providedIn: 'root' })
export class PeopleApi {
  private readonly http = inject(HttpClient);

  /** listPeople */
  list() {
    return this.http.get<Person[]>('/people');
  }

  /** getPerson */
  get(id: string) {
    return this.http.get<Person>(`/people/${encodeURIComponent(id)}`);
  }

  /** createPerson */
  create(input: PersonInput) {
    return this.http.post<Person>('/people', input);
  }

  /** updatePerson */
  update(id: string, input: PersonInput) {
    return this.http.put<Person>(`/people/${encodeURIComponent(id)}`, input);
  }
}
