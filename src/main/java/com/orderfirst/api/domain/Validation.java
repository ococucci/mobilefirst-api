package com.orderfirst.api.domain;

import com.orderfirst.api.model.Address;
import com.orderfirst.api.model.Identity;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.orderfirst.api.domain.Rules.isBlank;

/**
 * Messages d'erreur champ par champ, identiques à ceux du front (domain/validation.ts).
 * Les clés sont des chemins JSON (ex. {@code holder.nom}) pour que le front place chaque message sous son champ.
 */
public final class Validation {
    public static final String MSISDN_MESSAGE = "Numéro invalide : 10 chiffres commençant par 06 ou 07.";
    public static final String CONTACT_MOBILE_MESSAGE = "Numéro invalide : 06 ou 07 sur 10 chiffres, ou 12 chiffres commençant par 59 (ex. 590690123456).";

    private final Map<String, String> errors = new LinkedHashMap<>();

    public Validation check(final boolean invalid, final String field, final String message) {
        if (invalid) {
            errors.putIfAbsent(field, message);
        }
        return this;
    }

    public boolean has(final String field) {
        return errors.containsKey(field);
    }

    public Map<String, String> errors() {
        return errors;
    }

    public boolean isEmpty() {
        return errors.isEmpty();
    }

    /** Lève une erreur 400 listant tous les champs en erreur. */
    public void throwIfInvalid() {
        if (!errors.isEmpty()) {
            throw ApiException.invalidFields(errors);
        }
    }

    public Validation identity(final String prefix, final Identity i, final boolean full, final LocalDate today) {
        if (i == null) {
            return check(true, prefix, "L'identité du titulaire est obligatoire.");
        }
        check(isBlank(i.getNom()), prefix + ".nom", "Le nom est obligatoire.");
        check(isBlank(i.getPrenom()), prefix + ".prenom", "Le prénom est obligatoire.");
        if (isBlank(i.getDateNaissance())) {
            check(true, prefix + ".dateNaissance", "La date de naissance est obligatoire.");
        } else {
            final var birth = parseDate(i.getDateNaissance());
            check(birth == null || birth.isBefore(LocalDate.of(1900, 1, 1)), prefix + ".dateNaissance", "Date de naissance invalide.");
            check(birth != null && !birth.isBefore(today), prefix + ".dateNaissance", "La date de naissance doit être dans le passé.");
        }
        check(i.getPieceType() == null, prefix + ".pieceType", "Le type de pièce est obligatoire.");
        if (isBlank(i.getPieceNumero())) {
            check(true, prefix + ".pieceNumero", "Le n° de la pièce est obligatoire.");
        } else {
            check(!Rules.isValidPieceNumber(i.getPieceNumero()), prefix + ".pieceNumero", "N° invalide : 9 ou 12 lettres et chiffres.");
        }
        if (full) {
            // Département de naissance (saisie libre) et nationalité (voir country) : facultatifs.
            if (isBlank(i.getMobileContact())) {
                check(true, prefix + ".mobileContact", "Le mobile de contact est obligatoire.");
            } else {
                check(!Rules.isValidContactMobile(i.getMobileContact()), prefix + ".mobileContact", CONTACT_MOBILE_MESSAGE);
            }
            if (isBlank(i.getEmail())) {
                check(true, prefix + ".email", "L'email est obligatoire.");
            } else {
                check(!Rules.isValidEmail(i.getEmail()), prefix + ".email", "Email invalide (exemple : nom@domaine.fr).");
            }
        }
        return this;
    }

    public Validation address(final String prefix, final Address a) {
        // Le numéro de voie est facultatif (voie ou lieu-dit sans numéro).
        return check(a == null || isBlank(a.getNomVoie()) || isBlank(a.getCodePostal()) || isBlank(a.getCommune()),
                prefix, "L'adresse de facturation est obligatoire.");
    }

    public static LocalDate parseDate(final String iso) {
        try {
            return LocalDate.parse(iso);
        } catch (final RuntimeException e) {
            return null;
        }
    }

    /** Nationalité facultative ; si elle est renseignée, ce doit être l'identifiant d'un pays de la liste. */
    public Validation country(final String field, final String countryId, final java.util.function.Predicate<String> known) {
        check(!isBlank(countryId) && !known.test(countryId), field, "Choisissez un pays dans la liste.");
        return this;
    }
}
