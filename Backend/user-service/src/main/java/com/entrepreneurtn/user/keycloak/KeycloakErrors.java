package com.entrepreneurtn.user.keycloak;

/** Erreurs de la conversation avec Keycloak, traduites en codes HTTP par UserService. */
public final class KeycloakErrors {

    private KeycloakErrors() {
    }

    /** Login ou mot de passe refuse (ou refresh token invalide) : 401. */
    public static class InvalidCredentialsException extends RuntimeException {
        public InvalidCredentialsException() {
            super("Identifiants invalides");
        }
    }

    /** Un compte existe deja avec cet e-mail : 409. */
    public static class UserAlreadyExistsException extends RuntimeException {
        public UserAlreadyExistsException() {
            super("Un compte existe déjà pour cet e-mail");
        }
    }

    /** Keycloak a refuse les donnees (ex. mot de passe non conforme a la politique du realm) : 400. */
    public static class RejectedException extends RuntimeException {
        public RejectedException(String message) {
            super(message);
        }
    }

    /** Keycloak injoignable, ou identifiants d'administration refuses : 503. */
    public static class UnavailableException extends RuntimeException {
        public UnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
