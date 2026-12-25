import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { Subject, of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../core/http/api-error';
import { ToastService } from '../../shared/toast.service';
import { TEST_DASHBOARD, TEST_ROADMAP } from '../../testing/fixtures';
import { ProjectsApi } from './data/projects.api';
import { Step } from './data/projects.models';
import { RoadmapPage } from './roadmap.page';

describe('Feuille de route', () => {
  const api = { roadmap: vi.fn(), dashboard: vi.fn(), updateStatus: vi.fn(), regenerate: vi.fn() };
  const toasts = { show: vi.fn() };
  beforeEach(() => {
    vi.resetAllMocks();
    api.roadmap.mockReturnValue(of(TEST_ROADMAP));
    api.dashboard.mockReturnValue(of(TEST_DASHBOARD));
    TestBed.configureTestingModule({
      providers: [
        { provide: ProjectsApi, useValue: api },
        { provide: ToastService, useValue: toasts },
        {
          provide: ActivatedRoute,
          useValue: { parent: { snapshot: { paramMap: convertToParamMap({ projectId: '7' }) } } },
        },
      ],
    });
  });

  function render(view: 'graph' | 'list' = 'graph') {
    const fixture = TestBed.createComponent(RoadmapPage);
    fixture.detectChanges();
    fixture.componentInstance.setView(view);
    fixture.detectChanges();
    return fixture;
  }

  it('affiche le parcours en nœuds, avec les liens entre étapes et la base du plan', () => {
    const fixture = render();
    const element: HTMLElement = fixture.nativeElement;
    expect(element.querySelectorAll('.roadmap-node')).toHaveLength(2);
    expect(element.querySelectorAll('.roadmap-edges path')).toHaveLength(1);
    expect(element.querySelector('.plan-basis')?.textContent).toContain('SARL');
    expect(element.querySelector('.plan-basis')?.textContent).toContain('Artisanat');
    expect(element.querySelector('.roadmap-node.waiting')?.textContent).toContain('campagne');
  });

  it('ouvre le détail d’une étape : points à faire, lieu, délai, information à confirmer', () => {
    const fixture = render();
    (fixture.nativeElement.querySelector('.roadmap-node') as HTMLButtonElement).click();
    fixture.detectChanges();
    const detail: HTMLElement = fixture.nativeElement.querySelector('.step-detail');
    expect(detail.textContent).toContain('Déposer le capital à la banque');
    expect(detail.textContent).toContain('Capital minimum : 1 000 DT');
    expect(detail.textContent).toContain('Banque tunisienne');
    expect(detail.textContent).toContain('≈ 2 jours');
    expect(detail.textContent).toContain('Information indicative');
  });

  it('propose comme prochaines étapes celles dont les prérequis sont terminés', () => {
    const fixture = render();
    expect(fixture.componentInstance.nextSteps().map((step) => step.id)).toEqual([10]);
  });

  it('affiche l’indisponibilité du bilan sans inventer de montants', () => {
    const fixture = render();
    expect(fixture.nativeElement.textContent).toContain('Le bilan est indisponible');
    expect(fixture.nativeElement.querySelector('.finance-row')).toBeNull();
  });

  it('actualise immédiatement la progression puis confirme l’enregistrement', () => {
    const response = new Subject<Step>();
    api.updateStatus.mockReturnValue(response);
    const fixture = render('list');
    const select: HTMLSelectElement = fixture.nativeElement.querySelector('select');
    select.value = 'DONE';
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(fixture.componentInstance.progress()).toBe(50);
    expect(select.disabled).toBe(true);
    expect(api.updateStatus).toHaveBeenCalledWith(10, 'DONE');
    response.next({ ...TEST_ROADMAP.steps[0], status: 'DONE' });
    response.complete();
    fixture.detectChanges();
    expect(select.disabled).toBe(false);
    expect(select.value).toBe('DONE');
  });

  it('revient au statut précédent si la sauvegarde échoue', () => {
    const response = new Subject<Step>();
    api.updateStatus.mockReturnValue(response);
    const fixture = render('list');
    const select: HTMLSelectElement = fixture.nativeElement.querySelector('select');
    select.value = 'DONE';
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    response.error(new ApiError(503, 'Le service est temporairement indisponible.'));
    fixture.detectChanges();
    expect(fixture.componentInstance.progress()).toBe(0);
    expect(select.value).toBe('TODO');
    expect(fixture.nativeElement.textContent).toContain('Le statut précédent a été conservé');
  });

  it('ne perd pas la modification d’une autre étape lors d’un retour arrière', () => {
    const first = new Subject<Step>(),
      second = new Subject<Step>();
    api.updateStatus.mockReturnValueOnce(first).mockReturnValueOnce(second);
    const fixture = render('list');
    const selects: NodeListOf<HTMLSelectElement> = fixture.nativeElement.querySelectorAll('select');
    selects[0].value = 'DONE';
    selects[0].dispatchEvent(new Event('change'));
    selects[1].value = 'IN_PROGRESS';
    selects[1].dispatchEvent(new Event('change'));
    first.error(new ApiError(503, 'Indisponible'));
    second.next({ ...TEST_ROADMAP.steps[1], status: 'IN_PROGRESS' });
    second.complete();
    fixture.detectChanges();
    expect(fixture.componentInstance.roadmap()?.steps.map((step) => step.status)).toEqual([
      'TODO',
      'IN_PROGRESS',
    ]);
  });

  it('recalcule le plan et annonce ce qui a changé', () => {
    const updated = { ...TEST_ROADMAP, steps: [TEST_ROADMAP.steps[0]] };
    api.regenerate.mockReturnValue(of({ roadmap: updated, added: 0, removed: 1, kept: 1 }));
    const fixture = render();
    fixture.componentInstance.regenerate();
    fixture.detectChanges();
    expect(api.regenerate).toHaveBeenCalledWith(7);
    expect(fixture.componentInstance.total()).toBe(1);
    expect(toasts.show).toHaveBeenCalledWith(expect.stringContaining('1 retirée'));
  });
});
