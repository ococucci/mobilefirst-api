package com.orderfirst.api.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Paramètre d'une option, à renseigner par le conseiller : avec des valeurs possibles (liste déroulante : clé envoyée,
 * libellé affiché) ou en saisie libre. Une valeur par défaut (value) peut être gardée telle quelle.
 */
public class OptionParameter {
    private String id;
    private String description;
    /** Valeur par défaut ; null si le conseiller doit la renseigner. */
    private String value;
    /** Valeurs possibles : identifiant envoyé → libellé affiché ; vide pour une saisie libre. */
    private Map<String, String> possibleValues = new LinkedHashMap<>();

    public OptionParameter() {
    }

    public OptionParameter(final String id, final String description, final String value, final Map<String, String> possibleValues) {
        this.id = id;
        this.description = description;
        this.value = value;
        setPossibleValues(possibleValues);
    }

    public String getId() {
        return id;
    }

    public void setId(final String id) {
        this.id = id;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(final String description) {
        this.description = description;
    }

    public String getValue() {
        return value;
    }

    public void setValue(final String value) {
        this.value = value;
    }

    public Map<String, String> getPossibleValues() {
        return possibleValues;
    }

    public void setPossibleValues(final Map<String, String> possibleValues) {
        this.possibleValues = possibleValues == null ? new LinkedHashMap<>() : new LinkedHashMap<>(possibleValues);
    }

    @Override
    public boolean equals(final Object o) {
        return this == o || o instanceof final OptionParameter that && Objects.equals(id, that.id) && Objects.equals(description, that.description)
                && Objects.equals(value, that.value) && Objects.equals(possibleValues, that.possibleValues);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, description, value, possibleValues);
    }

    @Override
    public String toString() {
        return "OptionParameter[id=" + id + ", description=" + description + ", value=" + value + ", possibleValues=" + possibleValues + "]";
    }
}
