import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { UserApi } from './user.api';
import { TEST_PROFILE, TEST_USER } from '../../../testing/fixtures';
describe('Contrat UserApi', () => {
  let api: UserApi, http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(UserApi);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());
  it('lit séparément l’identité et le profil applicatif', () => {
    api.me().subscribe();
    api.profile().subscribe();
    http.expectOne('http://localhost:8888/api/users/me').flush(TEST_USER);
    http.expectOne('http://localhost:8888/api/users/me/profile').flush(TEST_PROFILE);
  });
  it('sauvegarde le profil sans identifiant utilisateur dans la requête', () => {
    const body = { phone: '+216 20 123 456', company: 'Atelier', region: 'Tunis', bio: null };
    api.saveProfile(body).subscribe();
    const request = http.expectOne('http://localhost:8888/api/users/me/profile');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual(body);
    request.flush({ ...TEST_PROFILE, ...body });
  });
});
