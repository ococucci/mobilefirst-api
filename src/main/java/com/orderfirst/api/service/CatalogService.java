package com.orderfirst.api.service;

import com.orderfirst.api.domain.Rules;
import com.orderfirst.api.model.Offer;
import com.orderfirst.api.model.OfferOption;
import com.orderfirst.api.port.CataloguePort;
import com.orderfirst.api.port.EligibleOffersPort;
import com.orderfirst.api.port.EligibleOptionsPort;
import com.orderfirst.api.port.PromoAdvicePort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.Optional;

/** Offres complètes : catalogue Castor (offres et options) et remise api-promo advice. */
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

    /** Offres vendables sur le territoire de l'adresse du client (toutes si le territoire n'est pas précisé). */
    public List<Offer> offers(final String territoire) {
        return catalogue.offers(Rules.isBlank(territoire) ? null : territoire.trim()).stream().map(this::withPromo).toList();
    }

    /**
     * Offres compatibles avec l'offre actuelle d'une ligne (service eligibleOffers), vendables sur le territoire, avec
     * leurs remises, dans l'ordre du catalogue.
     */
    public List<Offer> eligibleOffers(final String currentOfferId, final String territoire) {
        final var ids = Set.copyOf(eligibleOffers.eligibleOfferIds(currentOfferId));
        return offers(territoire).stream().filter(o -> ids.contains(o.getId()) && !o.getId().equals(currentOfferId)).toList();
    }

    /**
     * Options proposées en modification d'options pour une ligne de cette offre (service eligibleOptions), dans l'ordre
     * du catalogue. Les options incluses dans l'offre sont toujours gardées (elles sont toujours actives).
     */
    public List<OfferOption> eligibleOptions(final String offerId) {
        return offerWithEligibleOptions(offerId).map(Offer::getOptions).orElse(List.of());
    }

    /** L'offre avec, comme options, seulement celles proposées en modification d'options ; vide si l'offre est inconnue. */
    public Optional<Offer> offerWithEligibleOptions(final String offerId) {
        return offer(offerId).map(o -> {
            final var ids = Set.copyOf(eligibleOptions.eligibleOptionIds(offerId));
            return o.withOptions(o.getOptions().stream().filter(opt -> opt.isIncluded() || ids.contains(opt.getId())).toList());
        });
    }

    /** L'offre est proposée en changement de forfait depuis l'offre actuelle. */
    public boolean isEligible(final String currentOfferId, final String offerId) {
        return eligibleOffers.eligibleOfferIds(currentOfferId).contains(offerId) && !offerId.equals(currentOfferId);
    }

    /** Offre par identifiant, quel que soit le territoire. */
    public Optional<Offer> offer(final String id) {
        return catalogue.offers(null).stream().filter(o -> o.getId().equals(id)).findFirst()
                .map(this::withPromo);
    }

    private Offer withPromo(final Offer offer) {
        return offer.withPromo(promos.promoFor(offer.getId()).orElse(null));
    }
}
