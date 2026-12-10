package com.orderfirst.api.web;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.orderfirst.api.domain.ApiException;
import com.orderfirst.api.domain.Rules;
import com.orderfirst.api.model.DonorOperator;
import com.orderfirst.api.model.PortabilityEligibility;
import com.orderfirst.api.port.PnmPort;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Portabilité", description = "API PNM : opérateurs donneurs, éligibilité entrante puis jours de portage")
@RestController
@RequestMapping("/api/v1")
public class PortabilityController {
    private final PnmPort pnm;

    public PortabilityController(final PnmPort pnm) {
        this.pnm = pnm;
    }

    @Operation(summary = "Opérateurs donneurs pour la portabilité (code sur 2 chiffres et libellé)")
    @GetMapping("/catalog/donor-operators")
    public List<DonorOperator> donorOperators() {
        return pnm.operators();
    }

    /** Numéro à porter, RIO, code de l'opérateur donneur et code postal du client (facultatif). */
    public record PortabilityCheck(String msisdn, String rio, String operator, String postalCode) {
    }

    /**
     * Résultat du contrôle : éligibilité PNM, raisons d'un refus et, seulement si le numéro est portable, les dates de
     * portage proposées (jours ouvrés, à partir du délai minimal de portage, sur 60 jours).
     */
    public record PortabilityCheckResult(boolean eligible, List<PortabilityEligibility.Reason> reasons, List<LocalDate> portingDays) {
    }

    @Operation(summary = "Éligibilité d'un numéro et de son RIO à la portabilité entrante (API PNM) puis, s'il est portable, dates de portage "
            + "possibles ; revérifié à la validation de la commande")
    @PostMapping("/portability/eligibility-checks")
    public PortabilityCheckResult checkEligibility(@RequestBody final PortabilityCheck request) {
        final var errors = new LinkedHashMap<String, String>();
        if (!Rules.isValidRio(request.rio())) {
            errors.put("rio", "Code RIO invalide : 12 caractères (ex. 01P123456ABC).");
        }
        if (!Rules.isValidMsisdn(request.msisdn())) {
            errors.put("msisdn", "Numéro de mobile invalide.");
        }
        if (!pnm.isOperator(request.operator())) {
            errors.put("operator", "L'opérateur donneur est obligatoire.");
        }
        if (!errors.isEmpty()) {
            throw ApiException.invalidFields(errors);
        }
        // Appels séquencés : les dates de portage ne sont demandées à PNM qu'une fois le numéro reconnu portable.
        final var eligibility = pnm.eligibilityIn(Rules.digits(request.msisdn()), Rules.compact(request.rio()), request.operator(), request.postalCode());
        return new PortabilityCheckResult(eligibility.eligible(), eligibility.reasons(),
                eligibility.eligible() ? pnm.businessDays() : List.of());
    }
}
