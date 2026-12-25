import { describe, expect, it } from 'vitest';
import { TEST_ROADMAP } from '../../../testing/fixtures';
import { Step } from './projects.models';
import { COLUMN_GAP, NODE_WIDTH, layoutRoadmap, phaseOf } from './roadmap-layout';

const step = (overrides: Partial<Step>): Step => ({ ...TEST_ROADMAP.steps[0], ...overrides });

describe('Mise en page de la feuille de route en nœuds', () => {
  it('place une colonne par phase non vide, dans l’ordre des phases', () => {
    const layout = layoutRoadmap(TEST_ROADMAP.steps);
    expect(layout.columns.map((column) => column.phase)).toEqual(['CREATION', 'LANCEMENT']);
    const [creation, lancement] = layout.nodes;
    expect(lancement.x - creation.x).toBe(NODE_WIDTH + COLUMN_GAP);
  });

  it('relie un prérequis à son étape et signale l’étape en attente', () => {
    const layout = layoutRoadmap(TEST_ROADMAP.steps);
    expect(layout.edges).toHaveLength(1);
    expect(layout.edges[0]).toMatchObject({ from: 10, to: 11, done: false });
    expect(layout.nodes.find((node) => node.step.id === 11)?.waiting).toBe(true);
  });

  it('ne met plus l’étape en attente quand le prérequis est terminé', () => {
    const steps = [{ ...TEST_ROADMAP.steps[0], status: 'DONE' as const }, TEST_ROADMAP.steps[1]];
    const layout = layoutRoadmap(steps);
    expect(layout.nodes.find((node) => node.step.id === 11)?.waiting).toBe(false);
    expect(layout.edges[0].done).toBe(true);
  });

  it('dessine un coude à gauche entre deux étapes de la même phase', () => {
    const steps = [
      step({ id: 1, code: 'A', position: 1, prerequisites: [] }),
      step({ id: 2, code: 'B', position: 2, prerequisites: ['A'] }),
    ];
    expect(layoutRoadmap(steps).edges[0].path).toMatch(/^M \d+ \d+ H \d+ V \d+ H \d+$/);
  });

  it('ignore un prérequis inconnu et range une ancienne étape sans phase par domaine', () => {
    const legacy = step({
      id: 3,
      code: null,
      phase: null,
      domain: 'MARKETING',
      prerequisites: ['X'],
    });
    expect(phaseOf(legacy)).toBe('LANCEMENT');
    expect(layoutRoadmap([legacy]).edges).toEqual([]);
  });

  it('reste vide sans étape', () => {
    const layout = layoutRoadmap([]);
    expect(layout.nodes).toEqual([]);
    expect(layout.width).toBeGreaterThan(0);
  });
});
