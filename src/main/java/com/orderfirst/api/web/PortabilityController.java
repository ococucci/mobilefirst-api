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

@Tag(name = "Portabilité", description = "API PNM : opérateurs donneurs, jours de portage et éligibilité entrante")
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

    @Operation(summary = "Dates de portage possibles (jours ouvrés, à partir du délai minimal de portage, sur 60 jours)")
    @GetMapping("/portability/business-days")
    public List<LocalDate> businessDays() {
        return pnm.businessDays();
    }

    /** Numéro à porter, RIO, code de l'opérateur donneur et code postal du client (facultatif). */
    public record PortabilityCheck(String msisdn, String rio, String operator, String postalCode) {
    }

    @Operation(summary = "Éligibilité d'un numéro et de son RIO à la portabilité entrante (API PNM) ; revérifiée à la validation de la commande")
    @PostMapping("/portability/eligibility-checks")
    public PortabilityEligibility checkEligibility(@RequestBody final PortabilityCheck request) {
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
        return pnm.eligibilityIn(Rules.digits(request.msisdn()), Rules.compact(request.rio()), request.operator(), request.postalCode());
    }
}
