package com.orderfirst.api.model;

import java.util.Objects;

/**
 * Référence à une offre, une option ou une remise du catalogue dans la commande : identifiant catalogue, identifiant BSCS et
 * libellé. Le serveur reprend l'identifiant BSCS et le libellé du catalogue à la validation de la commande.
 */
public class ProductRef {
    private String id;
    private String bscsId;
    private String libelle;
    /** Valeurs des paramètres d'une option (null pour une offre, une remise ou une option sans paramètre). */
    private java.util.List<ParameterValue> parameters;

    public ProductRef() {
    }

    public ProductRef(final String id, final String bscsId, final String libelle) {
        this.id = id;
        this.bscsId = bscsId;
        this.libelle = libelle;
    }

    public static ProductRef of(final Offer offer) {
        return new ProductRef(offer.getId(), offer.getBscsId(), offer.getLabel());
    }

    public static ProductRef of(final OfferOption option) {
        return new ProductRef(option.getId(), option.getBscsId(), option.getLabel());
    }

    public static ProductRef of(final Promo promo) {
        return new ProductRef(promo.getId(), promo.getBscsId(), promo.getLabel());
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
        return this == o || o instanceof final ProductRef that
                && Objects.equals(id, that.id) && Objects.equals(bscsId, that.bscsId) && Objects.equals(libelle, that.libelle)
                && Objects.equals(parameters, that.parameters);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, bscsId, libelle, parameters);
    }

    @Override
    public String toString() {
        return "ProductRef[id=" + id + ", bscsId=" + bscsId + ", libelle=" + libelle + (parameters == null ? "" : ", parameters=" + parameters) + "]";
    }
}
