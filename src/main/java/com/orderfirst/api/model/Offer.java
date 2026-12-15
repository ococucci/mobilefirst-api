package com.orderfirst.api.model;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Offre du catalogue avec ce qui en dépend : éligibilité Open ML, options proposées (prix propres à
 * l'offre, éventuellement incluses) et remises proposées (une seule est appliquée : celle choisie, la première par défaut). Le niveau de
 * l'offre fixe le tarif des terminaux vendus avec elle.
 */
public class Offer {
    private String id;
    /** Identifiant de l'offre dans BSCS. */
    private String bscsId;
    private FamilyId family;
    /** Niveau de l'offre : le terminal est vendu au tarif de ce niveau. */
    private OfferLevel level;
    private String label;
    private String detail;
    /** Prix mensuel en euros (0 pour la Carte Prépayée). */
    private double price;
    private OpenMl openMl;
    private List<OfferOption> options;
    /** Remises api-promo advice proposées avec l'offre, dans l'ordre du service (la première est appliquée par défaut). */
    private List<Promo> promos = List.of();

    public Offer() {
    }

    public Offer(final String id, final FamilyId family, final OfferLevel level, final String label, final String detail, final double price, final OpenMl openMl, final List<OfferOption> options, final List<Promo> promos) {
        this.id = id;
        this.family = family;
        this.level = level;
        this.label = label;
        this.detail = detail;
        this.price = price;
        this.openMl = openMl;
        this.options = options;
        this.promos = promos == null ? List.of() : promos;
    }

    public String getId() {
        return id;
    }

    public void setId(final String id) {
        this.id = id;
    }

    public FamilyId getFamily() {
        return family;
    }

    public void setFamily(final FamilyId family) {
        this.family = family;
    }

    public OfferLevel getLevel() {
        return level;
    }

    public void setLevel(final OfferLevel level) {
        this.level = level;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(final String label) {
        this.label = label;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(final String detail) {
        this.detail = detail;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(final double price) {
        this.price = price;
    }

    public OpenMl getOpenMl() {
        return openMl;
    }

    public void setOpenMl(final OpenMl openMl) {
        this.openMl = openMl;
    }

    public List<OfferOption> getOptions() {
        return options;
    }

    public void setOptions(final List<OfferOption> options) {
        this.options = options;
    }

    public List<Promo> getPromos() {
        return promos;
    }

    public void setPromos(final List<Promo> promos) {
        this.promos = promos == null ? List.of() : promos;
    }

    /** Remise proposée avec cette offre. */
    public Optional<Promo> promo(final String promoId) {
        return promos.stream().filter(p -> p.getId().equals(promoId)).findFirst();
    }

    /** Option proposée avec cette offre. */
    public Optional<OfferOption> option(final String optionId) {
        return options == null ? Optional.empty() : options.stream().filter(o -> o.getId().equals(optionId)).findFirst();
    }

    /** Copie de l'offre avec les remises données. */
    public Offer withPromos(final List<Promo> otherPromos) {
        return copy(options, otherPromos);
    }

    /** Copie de l'offre avec d'autres options (ex. seulement celles proposées en modification d'options). */
    public Offer withOptions(final List<OfferOption> otherOptions) {
        return copy(otherOptions, promos);
    }

    private Offer copy(final List<OfferOption> otherOptions, final List<Promo> otherPromos) {
        final var copy = new Offer(id, family, level, label, detail, price, openMl, otherOptions, otherPromos);
        copy.setBscsId(bscsId);
        return copy;
    }

    public String getBscsId() {
        return bscsId;
    }

    public void setBscsId(final String bscsId) {
        this.bscsId = bscsId;
    }

    @Override
    public boolean equals(final Object o) {
        return this == o || o instanceof final Offer that
                && Objects.equals(id, that.id) && Objects.equals(bscsId, that.bscsId) && Objects.equals(family, that.family) && level == that.level && Objects.equals(label, that.label) && Objects.equals(detail, that.detail) && Double.compare(price, that.price) == 0 && Objects.equals(openMl, that.openMl) && Objects.equals(options, that.options) && Objects.equals(promos, that.promos);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, family, level, label, detail, price, openMl, options, promos);
    }

    @Override
    public String toString() {
        return "Offer[" + "id=" + id + ", " + "family=" + family + ", " + "level=" + level + ", " + "label=" + label + ", " + "detail=" + detail + ", " + "price=" + price + ", " + "openMl=" + openMl + ", " + "options=" + options + ", " + "promos=" + promos + "]";
    }
}
