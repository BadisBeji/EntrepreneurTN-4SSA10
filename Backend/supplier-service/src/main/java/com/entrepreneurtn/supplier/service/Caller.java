package com.entrepreneurtn.supplier.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

/** Utilisateur qui appelle : identifiant Keycloak (sub) et role ADMIN eventuel. Jamais lu dans le corps de la requete. */
public record Caller(String id, boolean admin) {

    public static Caller from(Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return new Caller(jwt.getSubject(), admin);
    }
}
