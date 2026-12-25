package com.entrepreneurtn.user.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** DTO de l'API (le contrat est Backend/user-service/openapi.yaml). */
public final class Dtos {

    private Dtos() {
    }

    /** Le role n'est jamais choisi par l'utilisateur : tout nouveau compte est ENTREPRENEUR. */
    public record RegisterRequest(
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(min = 8, max = 72, message = "le mot de passe doit contenir de 8 à 72 caractères") String password,
            @NotBlank @Size(max = 150)
            @Pattern(regexp = "\\S+\\s+\\S.*", message = "fullName doit contenir un prénom et un nom") String fullName) {
    }

    /** email : l'e-mail du compte (le nom d'utilisateur Keycloak est aussi accepté). */
    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record TokenResponse(String accessToken, String refreshToken, long expiresIn, long refreshExpiresIn,
                                String tokenType) {
    }

    /** createdAt n'est connu que pour les comptes lus via l'administration, pas depuis le JWT (/me). */
    public record UserResponse(String id, String email, String fullName, List<String> roles, boolean enabled,
                               Instant createdAt) {
    }

    /** PUT remplace les champs du profil ; null ou chaine vide permet d'effacer une valeur. */
    public record ProfileRequest(
            @Pattern(regexp = "(?:(?=.*[0-9])[+0-9 ]{6,20})?",
                    message = "le téléphone doit contenir de 6 à 20 caractères (chiffres, espaces, +)") String phone,
            @Size(max = 150) String company,
            @Size(max = 100) String region,
            @Size(max = 500) String bio) {
    }

    public record ProfileResponse(String userId, String phone, String company, String region, String bio,
                                  Instant updatedAt) {
    }
}
