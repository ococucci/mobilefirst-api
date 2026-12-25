package com.orderfirst.api.port;

import com.orderfirst.api.model.Scoring;
import com.orderfirst.api.model.Segmentation;

import com.orderfirst.api.model.Offer;

import java.util.List;

/** Catalogue Castor : forfaits (arbre), avec pour chacun ses options et son éligibilité Open ML. */
public interface CataloguePort {
    /**
     * Offres sans leurs remises, ajoutées par api-promo advice.
     *
     * @param territoire territoire du catalogue, déduit par le front du territoire de l'adresse du client (GUADELOUPE,
     *                   MARTINIQUE, GUYANE, STMARTIN, STBARTHELEMY) pour ne proposer que les offres vendables sur ce territoire ;
     *                   null pour toutes les offres
     * @param segmentation segmentation du client (GP ou BUSINESS) pour ne proposer que les offres de son segment ;
     *                     null pour tous les segments
     * @param scoring scoring du client (WHITE, GREEN, ORANGE, RED, BLACK) pour ne proposer que les offres qu'il peut
     *                prendre ; null pour toutes
     */
    List<Offer> offers(String territoire, Segmentation segmentation, Scoring scoring);
}
