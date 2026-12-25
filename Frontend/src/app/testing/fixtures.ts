import { TokenResponse, UserResponse, ProfileResponse } from '../core/auth/auth.models';
import { Project, Roadmap, Dashboard } from '../features/projects/data/projects.models';
export function testToken(version = 'one', roles = ['ENTREPRENEUR']): string {
  return (
    'mock.' +
    btoa(
      JSON.stringify({
        sub: 'user-1',
        name: 'Sarra Ben Ali',
        email: 'sarra@exemple.tn',
        exp: 9999999999,
        realm_access: { roles },
        version,
      }),
    ) +
    '.mock'
  );
}
export function testTokens(version = 'one'): TokenResponse {
  return {
    accessToken: testToken(version),
    refreshToken: 'refresh-' + version,
    expiresIn: 3600,
    refreshExpiresIn: 1800,
    tokenType: 'Bearer',
  };
}
export const TEST_USER: UserResponse = {
  id: 'user-1',
  fullName: 'Sarra Ben Ali',
  email: 'sarra@exemple.tn',
  roles: ['ENTREPRENEUR'],
  enabled: true,
  createdAt: null,
};
export const TEST_PROFILE: ProfileResponse = {
  userId: 'user-1',
  phone: null,
  company: null,
  region: null,
  bio: null,
  updatedAt: null,
};
export const TEST_PROJECT: Project = {
  id: 7,
  ownerId: 'user-1',
  name: 'Atelier de test',
  sector: 'Artisanat',
  activity: 'Céramique décorative vendue en boutique',
  region: 'Tunis',
  projectType: 'SOCIETE',
  legalForm: 'SARL',
  detectedSectors: ['Artisanat'],
  createdAt: '2026-12-21T12:00:00Z',
};
export const TEST_ROADMAP: Roadmap = {
  id: 7,
  projectId: 7,
  progress: 0,
  steps: [
    {
      id: 10,
      code: 'SO_CAPITAL',
      title: 'Déposer le capital à la banque',
      description: 'Le capital est bloqué jusqu’à l’immatriculation.',
      domain: 'FINANCE',
      phase: 'CREATION',
      status: 'TODO',
      position: 1,
      refId: null,
      details: ['Capital minimum : 1 000 DT, libéré à la constitution.'],
      authority: 'Banque tunisienne',
      estimatedDays: 2,
      infoUrl: null,
      prerequisites: [],
      toVerify: true,
    },
    {
      id: 11,
      code: 'L_CAMPAGNE',
      title: 'Lancer votre première campagne',
      description: 'Préparer la campagne.',
      domain: 'MARKETING',
      phase: 'LANCEMENT',
      status: 'TODO',
      position: 2,
      refId: null,
      details: [],
      authority: null,
      estimatedDays: null,
      infoUrl: null,
      prerequisites: ['SO_CAPITAL'],
      toVerify: false,
    },
  ],
};
export const TEST_DASHBOARD: Dashboard = {
  project: TEST_PROJECT,
  progress: 0,
  byDomain: {
    LEGAL: { total: 0, done: 0 },
    FINANCE: { total: 1, done: 0 },
    MARKETING: { total: 1, done: 0 },
  },
  finance: null,
  financeAvailable: false,
};
