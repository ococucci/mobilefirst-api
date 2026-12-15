package com.orderfirst.api.port;

import com.orderfirst.api.model.Promo;

import java.util.List;

/**
 * api-promo advice : remises proposées avec une offre. Une seule est appliquée à la commande : celle choisie par le
 * conseiller, la première de la liste par défaut.
 */
public interface PromoAdvicePort {
    /** Remises de l'offre, dans l'ordre du service ; vide si elle n'en a pas. */
    List<Promo> promosFor(String offerId);
}
