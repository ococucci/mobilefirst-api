package com.orderfirst.api.port;

import java.time.LocalDate;
import java.util.List;

import com.orderfirst.api.model.DonorOperator;
import com.orderfirst.api.model.PortabilityEligibility;

/** API PNM (portabilité des numéros mobiles) : opérateurs, éligibilité entrante et jours de portage possibles. */
public interface PnmPort {

    /** Opérateurs donneurs (GET /operator). */
    List<DonorOperator> operators();

    /**
     * Éligibilité à la portabilité entrante (POST /eligibility/in), pour un client particulier (GP).
     *
     * @param msisdn     numéro à porter, au format national (0690…)
     * @param rio        code RIO du numéro
     * @param operatorId code de l'opérateur donneur (2 chiffres)
     * @param postalCode code postal du client (contrôle de cohérence géographique), peut être null
     */
    PortabilityEligibility eligibilityIn(String msisdn, String rio, String operatorId, String postalCode);

    /** Jours ouvrés proposés pour la date de portage (GET /businessDays, valeurs par défaut : à partir de J+2, sur 60 jours). */
    List<LocalDate> businessDays();

    default boolean isOperator(final String id) {
        return id != null && operators().stream().anyMatch(o -> o.id().equals(id));
    }
}
