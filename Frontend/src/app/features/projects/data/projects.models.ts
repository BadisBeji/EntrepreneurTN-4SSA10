export type ProjectType = 'INDIVIDUEL' | 'SOCIETE' | 'STARTUP';
export type LegalForm = 'AUTO_ENTREPRENEUR' | 'ENTREPRISE_INDIVIDUELLE' | 'SUARL' | 'SARL';
export type StepStatus = 'TODO' | 'IN_PROGRESS' | 'DONE';
export type Domain = 'LEGAL' | 'FINANCE' | 'MARKETING';
export type Phase = 'CADRAGE' | 'CREATION' | 'OBLIGATIONS' | 'LANCEMENT' | 'CROISSANCE';

export interface ProjectRequest {
  name: string;
  sector: string;
  activity: string;
  region: string;
  projectType: ProjectType;
  /** null : forme par défaut du type (entreprise individuelle ou SARL). */
  legalForm: LegalForm | null;
}

export interface Project {
  id: number;
  ownerId: string;
  name: string;
  sector: string;
  activity: string | null;
  region: string | null;
  projectType: ProjectType;
  legalForm: LegalForm;
  /** Familles d'activité reconnues dans le secteur et l'activité. */
  detectedSectors: string[];
  createdAt: string;
}

export interface Step {
  id: number;
  /** Clé stable dans le plan (ex. SO_RNE) ; null pour une ancienne feuille de route. */
  code: string | null;
  title: string;
  description: string;
  domain: Domain;
  phase: Phase | null;
  position: number;
  status: StepStatus;
  refId: number | null;
  details: string[];
  authority: string | null;
  estimatedDays: number | null;
  infoUrl: string | null;
  prerequisites: string[];
  toVerify: boolean;
}

export interface Roadmap {
  id: number;
  projectId: number;
  progress: number;
  steps: Step[];
}

export interface RegenerateResult {
  roadmap: Roadmap;
  added: number;
  removed: number;
  kept: number;
}

export interface FinancialSummary {
  totalIncome: number;
  totalExpense: number;
  balance: number;
}

export interface Dashboard {
  project: Project;
  progress: number;
  byDomain: Record<Domain, { total: number; done: number }>;
  finance: FinancialSummary | null;
  financeAvailable: boolean;
}

export interface ProjectWithProgress {
  project: Project;
  progress: number | null;
}

export const PROJECT_TYPES: { value: ProjectType; label: string; help: string }[] = [
  {
    value: 'INDIVIDUEL',
    label: 'Activité individuelle',
    help: 'Vous exercez en votre nom : auto-entrepreneur ou entreprise individuelle.',
  },
  {
    value: 'SOCIETE',
    label: 'Société',
    help: 'Une structure à part entière, seul (SUARL) ou à plusieurs (SARL).',
  },
  {
    value: 'STARTUP',
    label: 'Startup',
    help: 'Une société innovante qui vise le label Startup Act.',
  },
];

/** Formes juridiques proposées pour chaque type (le serveur refuse les autres combinaisons). */
export const LEGAL_FORMS: Record<ProjectType, { value: LegalForm; label: string; help: string }[]> =
  {
    INDIVIDUEL: [
      {
        value: 'AUTO_ENTREPRENEUR',
        label: 'Auto-entrepreneur',
        help: 'Inscription en ligne, chiffre d’affaires annuel jusqu’à 75 000 DT, déclarations trimestrielles.',
      },
      {
        value: 'ENTREPRISE_INDIVIDUELLE',
        label: 'Entreprise individuelle',
        help: 'Patente et immatriculation au RNE en votre nom, sans plafond de chiffre d’affaires.',
      },
    ],
    SOCIETE: [
      {
        value: 'SUARL',
        label: 'SUARL',
        help: 'Un seul associé. Capital minimum de 1 000 DT, responsabilité limitée aux apports.',
      },
      {
        value: 'SARL',
        label: 'SARL',
        help: 'Plusieurs associés. Capital minimum de 1 000 DT, responsabilité limitée aux apports.',
      },
    ],
    STARTUP: [
      {
        value: 'SUARL',
        label: 'SUARL',
        help: 'Un fondateur. La feuille de route ajoute le label Startup Act.',
      },
      {
        value: 'SARL',
        label: 'SARL',
        help: 'Plusieurs fondateurs. La feuille de route ajoute le label Startup Act.',
      },
    ],
  };

export const LEGAL_FORM_LABELS: Record<LegalForm, string> = {
  AUTO_ENTREPRENEUR: 'Auto-entrepreneur',
  ENTREPRISE_INDIVIDUELLE: 'Entreprise individuelle',
  SUARL: 'SUARL',
  SARL: 'SARL',
};

/** Suggestions seulement : le secteur reste un champ libre. */
export const SECTOR_SUGGESTIONS = [
  'Restauration',
  'Commerce',
  'Artisanat',
  'Développement web',
  'Agriculture',
  'Tourisme',
  'Beauté et bien-être',
  'Transport et livraison',
  'Formation',
  'Bâtiment',
  'Import-export',
];

export const DOMAIN_LABELS: Record<Domain, string> = {
  LEGAL: 'Juridique',
  FINANCE: 'Finance',
  MARKETING: 'Marketing',
};

export const PHASE_LABELS: Record<Phase, string> = {
  CADRAGE: 'Cadrage',
  CREATION: 'Création',
  OBLIGATIONS: 'Obligations',
  LANCEMENT: 'Lancement',
  CROISSANCE: 'Croissance',
};

export const PHASES: Phase[] = ['CADRAGE', 'CREATION', 'OBLIGATIONS', 'LANCEMENT', 'CROISSANCE'];

export const STATUS_LABELS: Record<StepStatus, string> = {
  TODO: 'À faire',
  IN_PROGRESS: 'En cours',
  DONE: 'Terminée',
};
