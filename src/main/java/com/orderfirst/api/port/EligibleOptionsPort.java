package com.orderfirst.api.port;

import java.util.List;

/** Service eligibleOptions : options qu'une ligne peut ajouter ou garder avec son offre actuelle (modification d'options). */
public interface EligibleOptionsPort {

    /**
     * @param offerId offre actuelle de la ligne
     * @return identifiants des options proposées en modification d'options
     */
    List<String> eligibleOptionIds(String offerId);
}
