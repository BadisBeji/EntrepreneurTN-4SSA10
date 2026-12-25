import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { ProjectsApi } from './projects.api';
import { ProjectsStore } from './projects.store';
import { TEST_PROJECT, TEST_ROADMAP } from '../../../testing/fixtures';
describe('Chargement des progressions', () => {
  it('conserve tous les projets si une progression ne peut pas être chargée', () => {
    TestBed.configureTestingModule({
      providers: [
        ProjectsStore,
        {
          provide: ProjectsApi,
          useValue: {
            list: () => of([TEST_PROJECT, { ...TEST_PROJECT, id: 8 }]),
            roadmap: (id: number) =>
              id === 7
                ? of({ ...TEST_ROADMAP, progress: 50 })
                : throwError(() => new Error('unavailable')),
          },
        },
      ],
    });
    const store = TestBed.inject(ProjectsStore);
    store.load();
    expect(store.error()).toBe('');
    expect(store.loading()).toBe(false);
    expect(store.projects().map((item) => item.progress)).toEqual([50, null]);
  });
});
