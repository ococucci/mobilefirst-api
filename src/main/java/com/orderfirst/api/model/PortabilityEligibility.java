package com.orderfirst.api.model;

import java.util.List;

/**
 * Éligibilité d'un couple numéro / RIO à la portabilité entrante (API PNM, POST /eligibility/in) : en cas de refus,
 * les raisons renvoyées par PNM (code et libellé).
 */
public record PortabilityEligibility(boolean eligible, List<Reason> reasons) {

    public PortabilityEligibility {
        reasons = reasons == null ? List.of() : List.copyOf(reasons);
    }

    public static PortabilityEligibility ok() {
        return new PortabilityEligibility(true, List.of());
    }

    /** Raison d'inéligibilité renvoyée par PNM. */
    public record Reason(String code, String label) {
    }
}
