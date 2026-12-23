package com.orderfirst.api.model;

import java.util.Objects;

/** Option d'une modification d'options (ChangeServiceDto) : identifiant catalogue, identifiant BSCS et libellé. */
public class ChangeServiceOption {
    private String id;
    private String bscsId;
    private String libelle;
    /** Valeurs des paramètres de l'option (ajout ou modification) ; null sinon. */
    private java.util.List<ParameterValue> parameters;

    public ChangeServiceOption() {
    }

    public ChangeServiceOption(final String id, final String bscsId, final String libelle) {
        this.id = id;
        this.bscsId = bscsId;
        this.libelle = libelle;
    }

    public static ChangeServiceOption of(final OfferOption option) {
        return new ChangeServiceOption(option.getId(), option.getBscsId(), option.getLabel());
    }

    public String getId() {
        return id;
    }

    public void setId(final String id) {
        this.id = id;
    }

    public String getBscsId() {
        return bscsId;
    }

    public void setBscsId(final String bscsId) {
        this.bscsId = bscsId;
    }

    public String getLibelle() {
        return libelle;
    }

    public void setLibelle(final String libelle) {
        this.libelle = libelle;
    }

    public java.util.List<ParameterValue> getParameters() {
        return parameters;
    }

    public void setParameters(final java.util.List<ParameterValue> parameters) {
        this.parameters = parameters;
    }

    @Override
    public boolean equals(final Object o) {
        return this == o || o instanceof final ChangeServiceOption that
                && Objects.equals(id, that.id) && Objects.equals(bscsId, that.bscsId) && Objects.equals(libelle, that.libelle)
                && Objects.equals(parameters, that.parameters);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, bscsId, libelle, parameters);
    }

    @Override
    public String toString() {
        return "ChangeServiceOption[id=" + id + ", bscsId=" + bscsId + ", libelle=" + libelle + (parameters == null ? "" : ", parameters=" + parameters) + "]";
    }
}
