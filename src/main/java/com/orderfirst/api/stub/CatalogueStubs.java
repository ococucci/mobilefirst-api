package com.orderfirst.api.stub;

import com.orderfirst.api.model.FamilyId;
import com.orderfirst.api.model.Offer;
import com.orderfirst.api.model.OfferOption;
import com.orderfirst.api.model.Promo;
import com.orderfirst.api.model.Scoring;
import com.orderfirst.api.model.Segmentation;
import com.orderfirst.api.model.Sponsor;
import com.orderfirst.api.domain.Rules;
import com.orderfirst.api.port.CataloguePort;
import com.orderfirst.api.port.EligibleOffersPort;
import com.orderfirst.api.port.EligibleOptionsPort;
import com.orderfirst.api.port.PromoAdvicePort;
import com.orderfirst.api.port.RessourcePort;
import com.orderfirst.api.port.RhocPort;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Bouchons du catalogue : Castor, promo advice, RHOC (Open ML) et ressource (numéros). */
final class CatalogueStubs {
    private CatalogueStubs() {
    }

    @Stub
    static class Castor implements CataloguePort {
        /** Le bouchon renvoie les mêmes offres quel que soit le territoire. */
        @Override
        public List<Offer> offers(final String territoire, final Segmentation segmentation, final Scoring scoring) {
            return StubData.OFFERS;
        }
    }

    /**
     * Bouchon du service eligibleOffers : depuis une offre mobile (bloquée, non bloquée, Carte Prépayée), toutes les
     * autres offres mobiles ; depuis une offre Internet, les autres offres Internet.
     */
    @Stub
    static class EligibleOffers implements EligibleOffersPort {
        @Override
        public List<String> eligibleOfferIds(final String currentOfferId) {
            final var current = StubData.OFFERS.stream().filter(o -> o.getId().equals(currentOfferId)).findFirst().orElse(null);
            if (current == null) {
                return List.of();
            }
            final boolean internet = current.getFamily() == FamilyId.internet;
            return StubData.OFFERS.stream()
                    .filter(o -> !o.getId().equals(currentOfferId) && (o.getFamily() == FamilyId.internet) == internet)
                    .map(Offer::getId).toList();
        }
    }

    /**
     * Bouchon du service eligibleOptions : pour une offre du catalogue, ses options sauf la montre (vendue seulement avec
     * la montre) ; pour une ancienne offre retirée du catalogue, les options de {@link StubData#LEGACY_OPTIONS}.
     */
    @Stub
    static class EligibleOptions implements EligibleOptionsPort {
        @Override
        public List<OfferOption> eligibleOptions(final String offerId, final String territoire, final Segmentation segmentation) {
            return StubData.OFFERS.stream().filter(o -> o.getId().equals(offerId)).findFirst()
                    .map(o -> o.getOptions().stream().filter(opt -> !"montre".equals(opt.getId())).toList())
                    .orElseGet(() -> StubData.LEGACY_OPTIONS.getOrDefault(offerId, List.of()));
        }
    }

    @Stub
    static class PromoAdvice implements PromoAdvicePort {
        @Override
        public List<Promo> promosFor(final String offerId) {
            return StubData.PROMOS.getOrDefault(offerId, List.of());
        }
    }

    @Stub
    static class Rhoc implements RhocPort {
        /** Un nouveau jeton à chaque vérification, comme api RHOC. */
        @Override
        public Optional<Sponsor> sponsor(final String msisdn) {
            final var national = Rules.nationalNumber(msisdn);
            final var names = StubData.SPONSORS.get(national);
            return names == null ? Optional.empty()
                    : Optional.of(new Sponsor(national, names.get(0), names.get(1), "RHOC-" + UUID.randomUUID()));
        }
    }

    @Stub
    static class Ressource implements RessourcePort {
        private final Set<String> reserved = ConcurrentHashMap.newKeySet();

        @Override
        public List<String> availableNumbers() {
            return StubData.AVAILABLE_NUMBERS.stream().filter(n -> !reserved.contains(n)).toList();
        }

        @Override
        public boolean reserve(final String msisdn) {
            final var n = Rules.digits(msisdn);
            return StubData.AVAILABLE_NUMBERS.contains(n) && reserved.add(n);
        }
    }
}
