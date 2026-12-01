package com.orderfirst.api.port;

import java.util.List;

/** Service eligibleOffers : offres vers lesquelles une ligne peut passer depuis son offre actuelle (changement de forfait). */
public interface EligibleOffersPort {

    /**
     * @param currentOfferId offre actuelle de la ligne
     * @return identifiants des offres compatibles (l'offre actuelle n'en fait pas partie)
     */
    List<String> eligibleOfferIds(String currentOfferId);
}
