package com.orderfirst.api.model;

/** Valeur d'un paramètre d'option dans la commande : identifiant du paramètre et valeur (identifiant si liste). */
public record ParameterValue(String id, String value) {
}
