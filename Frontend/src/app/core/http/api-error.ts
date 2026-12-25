import { HttpErrorResponse } from '@angular/common/http';

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    message: string,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}
export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error;
  if (!(error instanceof HttpErrorResponse))
    return new ApiError(0, 'Une erreur est survenue. Réessayez.');
  const messages: Record<number, string> = {
    0: 'Le serveur est injoignable. Vérifiez votre connexion puis réessayez.',
    401: 'Votre session a expiré. Reconnectez-vous pour continuer.',
    403: 'Vous n’avez pas accès à cette ressource.',
    404: 'Cette ressource est introuvable.',
    503: 'Le service est temporairement indisponible. Réessayez dans quelques instants.',
  };
  const detail: unknown = error.error?.detail;
  const message =
    messages[error.status] ??
    (error.status >= 500
      ? 'Une erreur du serveur empêche cette action. Réessayez dans quelques instants.'
      : typeof detail === 'string' && detail !== 'Invalid request content.'
        ? detail
        : 'Vérifiez les informations saisies.');
  return new ApiError(error.status, message);
}
export function errorMessage(error: unknown): string {
  return toApiError(error).message;
}
