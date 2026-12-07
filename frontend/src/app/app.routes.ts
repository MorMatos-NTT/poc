import { Routes } from '@angular/router';
import { PeopleListPage } from './people/people-list.page';
import { PersonFormPage } from './people/person-form.page';

// SPA routes carry the `/app` prefix: the API owns `/people` and `/people/{id}` on the same origin.
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'app/people' },
  {
    path: 'app',
    children: [
      { path: '', pathMatch: 'full', redirectTo: '/app/people' },
      { path: 'people', component: PeopleListPage },
      { path: 'people/new', component: PersonFormPage }, // matched before ':id'
      { path: 'people/:id', component: PersonFormPage },
      { path: '**', redirectTo: '/app/people' }, // unknown /app/** URL
    ],
  },
];
