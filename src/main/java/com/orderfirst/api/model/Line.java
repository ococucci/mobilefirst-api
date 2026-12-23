package com.orderfirst.api.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

/** Ligne mobile d'un client. */
public class Line {
    private String msisdn;
    private String offerId;
    private String offerLabel;
    /** Mensualité ; null pour une ligne Card prépayée (sans mensualité). */
    private Double monthlyPrice;
    /** Ligne Card prépayée. Exposée en JSON sous le nom « isCard ». */
    private boolean card;
    private SimType simType;
    /** Identifiants des options actives. */
    private List<String> options;
    /** Identifiant BSCS du contrat de la ligne (CO_ID). */
    private String contractId;
    /** Numéro (ICCID) de la carte SIM actuelle de la ligne. */
    private String iccid;
    /** Valeurs actuelles des paramètres des options de la ligne : identifiant d'option → (paramètre → valeur). */
    private java.util.Map<String, java.util.Map<String, String>> optionParameters = java.util.Map.of();

    public Line() {
    }

    public Line(final String msisdn, final String offerId, final String offerLabel, final Double monthlyPrice, final boolean card, final SimType simType, final List<String> options) {
        this.msisdn = msisdn;
        this.offerId = offerId;
        this.offerLabel = offerLabel;
        this.monthlyPrice = monthlyPrice;
        this.card = card;
        this.simType = simType;
        this.options = options;
    }

    public Line(final String msisdn, final String offerId, final String offerLabel, final Double monthlyPrice, final boolean card,
                final SimType simType, final List<String> options, final String contractId, final String iccid) {
        this(msisdn, offerId, offerLabel, monthlyPrice, card, simType, options);
        this.contractId = contractId;
        this.iccid = iccid;
    }

    public String getMsisdn() {
        return msisdn;
    }

    public void setMsisdn(final String msisdn) {
        this.msisdn = msisdn;
    }

    public String getOfferId() {
        return offerId;
    }

    public void setOfferId(final String offerId) {
        this.offerId = offerId;
    }

    public String getOfferLabel() {
        return offerLabel;
    }

    public void setOfferLabel(final String offerLabel) {
        this.offerLabel = offerLabel;
    }

    public Double getMonthlyPrice() {
        return monthlyPrice;
    }

    public void setMonthlyPrice(final Double monthlyPrice) {
        this.monthlyPrice = monthlyPrice;
    }

    @JsonProperty("isCard")
    public boolean isCard() {
        return card;
    }

    @JsonProperty("isCard")
    public void setCard(final boolean card) {
        this.card = card;
    }

    public SimType getSimType() {
        return simType;
    }

    public void setSimType(final SimType simType) {
        this.simType = simType;
    }

    public List<String> getOptions() {
        return options;
    }

    public void setOptions(final List<String> options) {
        this.options = options;
    }

    public String getContractId() {
        return contractId;
    }

    public void setContractId(final String contractId) {
        this.contractId = contractId;
    }

    public String getIccid() {
        return iccid;
    }

    public void setIccid(final String iccid) {
        this.iccid = iccid;
    }

    public java.util.Map<String, java.util.Map<String, String>> getOptionParameters() {
        return optionParameters;
    }

    public void setOptionParameters(final java.util.Map<String, java.util.Map<String, String>> optionParameters) {
        this.optionParameters = optionParameters == null ? java.util.Map.of() : optionParameters;
    }

    @Override
    public boolean equals(final Object o) {
        return this == o || o instanceof final Line that
                && Objects.equals(msisdn, that.msisdn) && Objects.equals(offerId, that.offerId) && Objects.equals(offerLabel, that.offerLabel) && Objects.equals(monthlyPrice, that.monthlyPrice) && card == that.card && Objects.equals(simType, that.simType) && Objects.equals(options, that.options)
                && Objects.equals(contractId, that.contractId) && Objects.equals(iccid, that.iccid)
                && Objects.equals(optionParameters, that.optionParameters);
    }

    @Override
    public int hashCode() {
        return Objects.hash(msisdn, offerId, offerLabel, monthlyPrice, card, simType, options, contractId, iccid, optionParameters);
    }

    @Override
    public String toString() {
        return "Line[" + "msisdn=" + msisdn + ", " + "offerId=" + offerId + ", " + "offerLabel=" + offerLabel + ", " + "monthlyPrice=" + monthlyPrice + ", " + "card=" + card + ", " + "simType=" + simType + ", " + "options=" + options + ", " + "contractId=" + contractId + ", " + "iccid=" + iccid + "]";
    }
}
