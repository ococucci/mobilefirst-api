package com.orderfirst.api.service;

import com.orderfirst.api.domain.Rules;
import com.orderfirst.api.model.Offer;
import com.orderfirst.api.model.OfferOption;
import com.orderfirst.api.model.Scoring;
import com.orderfirst.api.model.Segmentation;
import com.orderfirst.api.port.CataloguePort;
import com.orderfirst.api.port.EligibleOffersPort;
import com.orderfirst.api.port.EligibleOptionsPort;
import com.orderfirst.api.port.PromoAdvicePort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.Optional;

/** Offres complètes : catalogue Castor (offres et options) et remises api-promo advice. */
@Service
public class CatalogService {
    private final CataloguePort catalogue;
    private final PromoAdvicePort promos;
    private final EligibleOffersPort eligibleOffers;
    private final EligibleOptionsPort eligibleOptions;

    public CatalogService(final CataloguePort catalogue, final PromoAdvicePort promos, final EligibleOffersPort eligibleOffers,
                          final EligibleOptionsPort eligibleOptions) {
        this.eligibleOffers = eligibleOffers;
        this.eligibleOptions = eligibleOptions;
        this.catalogue = catalogue;
        this.promos = promos;
    }

    /**
     * Offres vendables sur le territoire de l'adresse du client et pour sa segmentation (GP ou BUSINESS) et son scoring ; tous les
     * territoires ou segments si la valeur n'est pas précisée.
     */
    public List<Offer> offers(final String territoire, final Segmentation segmentation, final Scoring scoring) {
        return catalogue.offers(Rules.isBlank(territoire) ? null : territoire.trim(), segmentation, scoring).stream().map(this::withPromo).toList();
    }

    /**
     * Offres compatibles avec l'offre actuelle d'une ligne (service eligibleOffers), vendables sur le territoire, avec
     * leurs remises, dans l'ordre du catalogue.
     */
    public List<Offer> eligibleOffers(final String currentOfferId, final String territoire, final Segmentation segmentation, final Scoring scoring) {
        final var ids = Set.copyOf(eligibleOffers.eligibleOfferIds(currentOfferId));
        return offers(territoire, segmentation, scoring).stream().filter(o -> ids.contains(o.getId()) && !o.getId().equals(currentOfferId)).toList();
    }

    /**
     * Options proposées en modification d'options pour une ligne de cette offre : celles du service eligibleOptions, tel
     * quel. L'offre n'a pas à être au catalogue (une ancienne offre peut ne plus y figurer).
     */
    public List<OfferOption> eligibleOptions(final String offerId, final String territoire, final Segmentation segmentation) {
        return eligibleOptions.eligibleOptions(offerId, Rules.isBlank(territoire) ? null : territoire.trim(), segmentation);
    }

    /** L'offre est proposée en changement de forfait depuis l'offre actuelle. */
    public boolean isEligible(final String currentOfferId, final String offerId) {
        return eligibleOffers.eligibleOfferIds(currentOfferId).contains(offerId) && !offerId.equals(currentOfferId);
    }

    /** Offre par identifiant, quel que soit le territoire. */
    public Optional<Offer> offer(final String id) {
        return catalogue.offers(null, null, null).stream().filter(o -> o.getId().equals(id)).findFirst()
                .map(this::withPromo);
    }

    private Offer withPromo(final Offer offer) {
        return offer.withPromos(promos.promosFor(offer.getId()));
    }
}
