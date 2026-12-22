package com.orderfirst.api.port;

import com.orderfirst.api.model.OfferOption;
import com.orderfirst.api.model.Segmentation;

import java.util.List;

/**
 * Service eligibleOptions : options qu'une ligne peut ajouter, garder ou retirer avec son offre actuelle (modification
 * d'options). C'est la référence des options proposées : l'offre de la ligne peut ne plus être au catalogue.
 */
public interface EligibleOptionsPort {

    /**
     * @param offerId      offre actuelle de la ligne
     * @param territoire   territoire du catalogue (GUADELOUPE, MARTINIQUE, GUYANE, STMARTIN, STBARTHELEMY) ; null pour tous
     * @param segmentation segmentation du client (GP ou BUSINESS) ; null pour tous les segments
     * @return options compatibles avec cette offre (libellé, prix, option incluse, incompatibilités), sans les services
     *         techniques ; vide si l'offre est inconnue
     */
    List<OfferOption> eligibleOptions(String offerId, String territoire, Segmentation segmentation);
}
