import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { ProjectsApi } from './projects.api';
import { TEST_PROJECT, TEST_ROADMAP } from '../../../testing/fixtures';
describe('Contrat ProjectsApi', () => {
  let api: ProjectsApi, http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(ProjectsApi);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());
  it('crée par la Gateway avec les seuls champs du contrat', () => {
    const request = {
      name: 'Atelier',
      sector: 'Artisanat',
      activity: 'Céramique décorative',
      region: 'Tunis',
      projectType: 'SOCIETE' as const,
      legalForm: 'SARL' as const,
    };
    api.create(request).subscribe((project) => expect(project.id).toBe(7));
    const call = http.expectOne('http://localhost:8888/api/projects');
    expect(call.request.method).toBe('POST');
    expect(call.request.body).toEqual(request);
    expect(call.request.body.ownerId).toBeUndefined();
    call.flush(TEST_PROJECT);
  });
  it('lit la feuille de route et modifie le statut sur les chemins existants', () => {
    api.roadmap(7).subscribe();
    http.expectOne('http://localhost:8888/api/projects/7/roadmap').flush(TEST_ROADMAP);
    api.updateStatus(10, 'DONE').subscribe();
    const call = http.expectOne('http://localhost:8888/api/steps/10/status');
    expect(call.request.method).toBe('PATCH');
    expect(call.request.body).toEqual({ status: 'DONE' });
    call.flush({ ...TEST_ROADMAP.steps[0], status: 'DONE' });
  });
  it('modifie, supprime et recalcule par les routes du contrat', () => {
    const request = {
      name: 'Atelier',
      sector: 'Artisanat',
      activity: '',
      region: '',
      projectType: 'INDIVIDUEL' as const,
      legalForm: 'AUTO_ENTREPRENEUR' as const,
    };
    api.update(7, request).subscribe();
    const put = http.expectOne('http://localhost:8888/api/projects/7');
    expect(put.request.method).toBe('PUT');
    expect(put.request.body).toEqual(request);
    put.flush(TEST_PROJECT);
    api.remove(7).subscribe();
    const del = http.expectOne('http://localhost:8888/api/projects/7');
    expect(del.request.method).toBe('DELETE');
    del.flush(null, { status: 204, statusText: 'No Content' });
    api.regenerate(7).subscribe();
    const regen = http.expectOne('http://localhost:8888/api/projects/7/roadmap/regenerate');
    expect(regen.request.method).toBe('POST');
    regen.flush({ roadmap: TEST_ROADMAP, added: 1, removed: 0, kept: 2 });
  });
});
