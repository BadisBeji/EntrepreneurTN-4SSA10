export interface LoginRequest {
  email: string;
  password: string;
}
export interface RegisterRequest extends LoginRequest {
  fullName: string;
}
export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
  refreshExpiresIn: number;
  tokenType: string;
}
export type Role = 'ENTREPRENEUR' | 'ADMIN';
export interface UserResponse {
  id: string;
  email: string | null;
  fullName: string | null;
  roles: Role[];
  enabled: boolean;
  createdAt: string | null;
}
export interface ProfileRequest {
  phone: string | null;
  company: string | null;
  region: string | null;
  bio: string | null;
}
export interface ProfileResponse extends ProfileRequest {
  userId: string;
  updatedAt: string | null;
}
export interface TokenClaims {
  sub?: string;
  name?: string;
  preferred_username?: string;
  email?: string;
  exp?: number;
  realm_access?: { roles?: string[] };
}
