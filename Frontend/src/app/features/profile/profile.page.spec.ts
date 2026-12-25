import { TestBed } from '@angular/core/testing';
import { Subject, of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { ApiError } from '../../core/http/api-error';
import { ToastService } from '../../shared/toast.service';
import { TEST_PROFILE, TEST_USER } from '../../testing/fixtures';
import { ProfileResponse } from '../../core/auth/auth.models';
import { ProfilePage } from './profile.page';
import { UserApi } from './data/user.api';
describe('Édition du profil', () => {
  const api = { me: vi.fn(), profile: vi.fn(), saveProfile: vi.fn() };
  beforeEach(() => {
    vi.resetAllMocks();
    api.me.mockReturnValue(of(TEST_USER));
    api.profile.mockReturnValue(of(TEST_PROFILE));
    api.saveProfile.mockReturnValue(
      of({ ...TEST_PROFILE, company: 'Atelier', updatedAt: '2026-12-21T12:00:00Z' }),
    );
    TestBed.configureTestingModule({
      providers: [
        { provide: UserApi, useValue: api },
        { provide: AuthService, useValue: { initials: () => 'SB' } },
        { provide: ToastService, useValue: { show: vi.fn() } },
      ],
    });
  });
  it('présente un formulaire vide quand le profil n’a jamais été renseigné', () => {
    const fixture = TestBed.createComponent(ProfilePage);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Sarra Ben Ali');
    expect(fixture.nativeElement.textContent).toContain('n’a pas encore été renseigné');
    expect(fixture.componentInstance.form.controls.phone.value).toBe('');
  });
  it('refuse un téléphone qui contient des lettres', () => {
    const fixture = TestBed.createComponent(ProfilePage);
    fixture.detectChanges();
    fixture.componentInstance.form.patchValue({ phone: 'abc123456' });
    fixture.componentInstance.save();
    fixture.detectChanges();
    expect(api.saveProfile).not.toHaveBeenCalled();
    expect(fixture.componentInstance.form.controls.phone.invalid).toBe(true);
    expect(fixture.nativeElement.querySelector('#profile-phone').getAttribute('aria-invalid')).toBe(
      'true',
    );
  });
  it('enregistre des champs vides comme valeurs nulles et garde l’identité hors de la requête', () => {
    const fixture = TestBed.createComponent(ProfilePage);
    fixture.detectChanges();
    fixture.componentInstance.form.patchValue({ company: 'Atelier' });
    fixture.componentInstance.form.markAsDirty();
    fixture.componentInstance.save();
    expect(api.saveProfile).toHaveBeenCalledWith({
      phone: null,
      company: 'Atelier',
      region: null,
      bio: null,
    });
    expect(fixture.componentInstance.form.pristine).toBe(true);
    expect(TestBed.inject(ToastService).show).toHaveBeenCalledWith(
      'Votre profil a été enregistré.',
    );
  });
  it('préserve la saisie après un échec et autorise un nouvel essai', () => {
    const pending = new Subject<ProfileResponse>();
    api.saveProfile.mockReturnValue(pending);
    const fixture = TestBed.createComponent(ProfilePage);
    fixture.detectChanges();
    fixture.componentInstance.form.patchValue({ company: 'Atelier' });
    fixture.componentInstance.form.markAsDirty();
    fixture.componentInstance.save();
    expect(fixture.componentInstance.saving()).toBe(true);
    pending.error(new ApiError(503, 'Le service est temporairement indisponible.'));
    fixture.detectChanges();
    expect(fixture.componentInstance.form.controls.company.value).toBe('Atelier');
    expect(fixture.componentInstance.form.dirty).toBe(true);
    expect(fixture.componentInstance.saving()).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('temporairement indisponible');
  });
});
