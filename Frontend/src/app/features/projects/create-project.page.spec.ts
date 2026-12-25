import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../core/http/api-error';
import { ToastService } from '../../shared/toast.service';
import { TEST_PROJECT, TEST_ROADMAP } from '../../testing/fixtures';
import { ProjectsApi } from './data/projects.api';
import { Project } from './data/projects.models';
import { CreateProjectPage } from './create-project.page';

const VALID = {
  name: 'Atelier',
  sector: 'Artisanat',
  activity: 'Céramique décorative',
  region: 'Tunis',
  projectType: 'SOCIETE' as const,
  legalForm: 'SARL' as const,
  regenerate: true,
};

describe('Création d’un projet', () => {
  const api = { create: vi.fn(), get: vi.fn(), update: vi.fn(), regenerate: vi.fn() };
  beforeEach(() => {
    vi.resetAllMocks();
    api.create.mockReturnValue(of(TEST_PROJECT));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ProjectsApi, useValue: api },
        { provide: ToastService, useValue: { show: vi.fn() } },
      ],
    });
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  });

  it('exige un nom et un secteur non vides', () => {
    const fixture = TestBed.createComponent(CreateProjectPage);
    fixture.detectChanges();
    fixture.componentInstance.form.patchValue({ name: '   ', sector: '' });
    fixture.componentInstance.submit();
    fixture.detectChanges();
    expect(api.create).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).toContain('Donnez un nom');
  });

  it('crée un projet avec activité et statut, puis ouvre sa feuille de route', () => {
    const fixture = TestBed.createComponent(CreateProjectPage);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({ ...VALID, name: ' Atelier ' });
    fixture.componentInstance.submit();
    expect(api.create).toHaveBeenCalledWith({
      name: 'Atelier',
      sector: 'Artisanat',
      activity: 'Céramique décorative',
      region: 'Tunis',
      projectType: 'SOCIETE',
      legalForm: 'SARL',
    });
    expect(TestBed.inject(Router).navigate).toHaveBeenCalledWith([
      '/projets',
      7,
      'feuille-de-route',
    ]);
  });

  it('propose les statuts du type choisi et efface un statut devenu incompatible', () => {
    const fixture = TestBed.createComponent(CreateProjectPage);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    expect(page.legalForms().map((option) => option.value)).toEqual([
      'AUTO_ENTREPRENEUR',
      'ENTREPRISE_INDIVIDUELLE',
    ]);
    page.form.patchValue({ projectType: 'SOCIETE', legalForm: 'SUARL' });
    expect(page.legalForms().map((option) => option.value)).toEqual(['SUARL', 'SARL']);
    page.form.controls.projectType.setValue('INDIVIDUEL');
    expect(page.form.controls.legalForm.value).toBeNull();
  });

  it('bloque les doubles envois pendant la création', () => {
    const pending = new Subject<Project>();
    api.create.mockReturnValue(pending);
    const fixture = TestBed.createComponent(CreateProjectPage);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue(VALID);
    fixture.componentInstance.submit();
    fixture.componentInstance.submit();
    fixture.detectChanges();
    expect(api.create).toHaveBeenCalledTimes(1);
    expect(fixture.nativeElement.querySelector('button[type=submit]').disabled).toBe(true);
    pending.next(TEST_PROJECT);
    pending.complete();
  });

  it('préserve les informations en cas d’indisponibilité', () => {
    api.create.mockReturnValue(
      throwError(() => new ApiError(503, 'Le service est temporairement indisponible.')),
    );
    const fixture = TestBed.createComponent(CreateProjectPage);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue(VALID);
    fixture.componentInstance.submit();
    fixture.detectChanges();
    expect(fixture.componentInstance.form.controls.name.value).toBe('Atelier');
    expect(fixture.nativeElement.textContent).toContain('temporairement indisponible');
    expect(fixture.componentInstance.pending()).toBe(false);
  });
});

describe('Modification d’un projet', () => {
  const api = { create: vi.fn(), get: vi.fn(), update: vi.fn(), regenerate: vi.fn() };
  beforeEach(() => {
    vi.resetAllMocks();
    api.get.mockReturnValue(of(TEST_PROJECT));
    api.update.mockReturnValue(of(TEST_PROJECT));
    api.regenerate.mockReturnValue(of({ roadmap: TEST_ROADMAP, added: 3, removed: 1, kept: 5 }));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ProjectsApi, useValue: api },
        { provide: ToastService, useValue: { show: vi.fn() } },
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ projectId: '7' }) } },
        },
      ],
    });
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  });

  it('pré-remplit le formulaire avec le projet', () => {
    const fixture = TestBed.createComponent(CreateProjectPage);
    fixture.detectChanges();
    expect(fixture.componentInstance.editing).toBe(true);
    expect(fixture.componentInstance.form.getRawValue()).toMatchObject({
      name: 'Atelier de test',
      activity: 'Céramique décorative vendue en boutique',
      legalForm: 'SARL',
    });
  });

  it('ne recalcule pas la feuille de route si seul le nom change', () => {
    const fixture = TestBed.createComponent(CreateProjectPage);
    fixture.detectChanges();
    fixture.componentInstance.form.patchValue({ name: 'Nouveau nom' });
    expect(fixture.componentInstance.planChanged()).toBe(false);
    fixture.componentInstance.submit();
    expect(api.update).toHaveBeenCalledWith(7, expect.objectContaining({ name: 'Nouveau nom' }));
    expect(api.regenerate).not.toHaveBeenCalled();
  });

  it('recalcule la feuille de route quand le secteur change', () => {
    const fixture = TestBed.createComponent(CreateProjectPage);
    fixture.detectChanges();
    fixture.componentInstance.form.patchValue({ sector: 'Restauration' });
    fixture.detectChanges();
    expect(fixture.componentInstance.planChanged()).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Mettre à jour la feuille de route');
    fixture.componentInstance.submit();
    expect(api.regenerate).toHaveBeenCalledWith(7);
  });
});
