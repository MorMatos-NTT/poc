import { Routes } from '@angular/router';
import { PeopleListPage } from './people/people-list.page';
import { PersonFormPage } from './people/person-form.page';

// SPA routes carry the `/app` prefix: the API owns `/people` and `/people/{id}` on the same origin.
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'app/people' },
  { path: 'app', pathMatch: 'full', redirectTo: 'app/people' },
  { path: 'app/people', component: PeopleListPage },
  { path: 'app/people/new', component: PersonFormPage }, // matched before ':id'
  { path: 'app/people/:id', component: PersonFormPage },
];
