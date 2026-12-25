import { Domain, Phase, PHASES, Step } from './projects.models';

/** Dimensions de la vue en nœuds (px). Un nœud par étape, une colonne par phase. */
export const NODE_WIDTH = 236;
export const NODE_HEIGHT = 108;
export const COLUMN_GAP = 56;
export const ROW_GAP = 18;
export const HEADER_HEIGHT = 44;
export const PADDING = 16;

export interface PositionedNode {
  step: Step;
  phase: Phase;
  x: number;
  y: number;
  /** Prérequis pas encore terminés : l'étape peut attendre. */
  waiting: boolean;
}

export interface Edge {
  from: number;
  to: number;
  path: string;
  done: boolean;
  /** Nombre de colonnes traversées : un lien qui en saute plusieurs n'est montré qu'à la sélection. */
  span: number;
}

export interface RoadmapLayout {
  nodes: PositionedNode[];
  edges: Edge[];
  columns: { phase: Phase; x: number; total: number; done: number }[];
  width: number;
  height: number;
}

/** Phase d'une étape ; les anciennes feuilles de route (sans phase) sont rangées par domaine. */
export function phaseOf(step: Step): Phase {
  if (step.phase) return step.phase;
  const fallback: Record<Domain, Phase> = {
    LEGAL: 'CREATION',
    FINANCE: 'LANCEMENT',
    MARKETING: 'LANCEMENT',
  };
  return fallback[step.domain];
}

/**
 * Calcule la position de chaque nœud (colonnes = phases non vides, lignes = ordre du plan)
 * et le tracé des liens « prérequis → étape ». Fonction pure : pas de DOM, facile à tester.
 */
export function layoutRoadmap(steps: Step[]): RoadmapLayout {
  const byCode = new Map(steps.filter((s) => s.code).map((s) => [s.code as string, s]));
  const phases = PHASES.filter((phase) => steps.some((step) => phaseOf(step) === phase));
  const nodes: PositionedNode[] = [];
  const columns = phases.map((phase, column) => {
    const inPhase = steps
      .filter((step) => phaseOf(step) === phase)
      .sort((a, b) => a.position - b.position);
    const x = PADDING + column * (NODE_WIDTH + COLUMN_GAP);
    inPhase.forEach((step, row) =>
      nodes.push({
        step,
        phase,
        x,
        y: HEADER_HEIGHT + PADDING + row * (NODE_HEIGHT + ROW_GAP),
        waiting:
          step.status !== 'DONE' &&
          step.prerequisites.some(
            (code) => byCode.get(code) && byCode.get(code)!.status !== 'DONE',
          ),
      }),
    );
    return {
      phase,
      x,
      total: inPhase.length,
      done: inPhase.filter((step) => step.status === 'DONE').length,
    };
  });

  const positions = new Map(nodes.map((node) => [node.step.code ?? '#' + node.step.id, node]));
  const edges: Edge[] = [];
  for (const target of nodes) {
    for (const code of target.step.prerequisites) {
      const source = positions.get(code);
      if (!source) continue;
      edges.push({
        from: source.step.id,
        to: target.step.id,
        path: edgePath(source, target),
        done: source.step.status === 'DONE',
        span: Math.round(Math.abs(target.x - source.x) / (NODE_WIDTH + COLUMN_GAP)),
      });
    }
  }

  const rows = Math.max(0, ...columns.map((column) => column.total));
  return {
    nodes,
    edges,
    columns,
    width:
      PADDING * 2 +
      Math.max(1, phases.length) * NODE_WIDTH +
      Math.max(0, phases.length - 1) * COLUMN_GAP,
    height: HEADER_HEIGHT + PADDING * 2 + rows * NODE_HEIGHT + Math.max(0, rows - 1) * ROW_GAP,
  };
}

/** Courbe de la sortie droite de la source vers l'entrée gauche de la cible ; coude à gauche dans une même colonne. */
function edgePath(source: PositionedNode, target: PositionedNode): string {
  const sy = source.y + NODE_HEIGHT / 2;
  const ty = target.y + NODE_HEIGHT / 2;
  if (source.x === target.x) {
    const x = source.x;
    return `M ${x} ${sy} H ${x - 10} V ${ty} H ${x}`;
  }
  const sx = source.x + NODE_WIDTH;
  const tx = target.x;
  const middle = (sx + tx) / 2;
  return `M ${sx} ${sy} C ${middle} ${sy}, ${middle} ${ty}, ${tx} ${ty}`;
}
