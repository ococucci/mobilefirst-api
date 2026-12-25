package com.orderfirst.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.List;
import java.util.Objects;

/**
 * Commande saisie dans le tunnel, corps de POST /contracts et POST /orders. Les champs utiles dépendent
 * de la demande ({@code flow}) :
 * <ul>
 *   <li>acquisition : holder, billingAddress, number, offer, options, openMlSponsor, openMlConditionsAccepted,
 *       sim, terminal, ibanToken ;</li>
 *   <li>forfait : lineMsisdn, offer, options, openMlSponsor, openMlConditionsAccepted ;</li>
 *   <li>options : lineMsisdn, options (liste complète souhaitée), changeService (ajouts et retraits, recalculés par le serveur) ;</li>
 *   <li>sim : lineMsisdn, simReason, sim.</li>
 * </ul>
 * Contrat (sauf options) : contractRef issu de POST /contracts et contractSigned.
 * <p>
 * offer et options sont des références au catalogue ({@link ProductRef} : id, bscsId, libelle) ; seul l'id est
 * obligatoire, le serveur reprend l'identifiant BSCS et le libellé du catalogue à la validation.
 * promo est la remise api-promo advice de l'offre (pas la remise Open ML), aussi en {@link ProductRef} : le serveur la
 * fixe d'après le catalogue (null si l'offre n'a pas de remise ou pour une modification d'options).
 * <p>
 * Remise Open ML : openMlSponsor, le sponsor renvoyé par POST /open-ml/sponsor-checks (msisdn, lastName, firstName,
 * tokenId), et openMlConditionsAccepted (le client accepte les 3 conditions ou est titulaire de la ligne du sponsor).
 * À la validation, le serveur revérifie le sponsor auprès d'api RHOC : le N° (format national), le nom et le prénom
 * sont ceux de RHOC ; le jeton est celui de la recherche faite à l'écran.
 */
public class OrderRequest {
    private Flow flow;
    private String customerId;
    private String lineMsisdn;
    /**
     * Numéro saisi à l'écran Nouvelle demande pour rechercher le client (chiffres seuls), repris tel quel pour la
     * traçabilité ; peut différer de lineMsisdn (ligne choisie) et est absent si le client a été trouvé autrement.
     */
    private String searchMsisdn;
    private Identity holder;
    private Address billingAddress;
    private NumberChoice number;
    private ProductRef offer;
    private ProductRef promo;
    /** Remise Open ML de l'offre, si le client active un sponsor (fixée par le serveur d'après le catalogue). */
    private OpenMl openMl;
    private List<ProductRef> options;
    /** Modification d'options : ajouts et retraits (préparés par le front, recalculés par le serveur). */
    private ChangeServiceDto changeService;
    private Sponsor openMlSponsor;
    private Boolean openMlConditionsAccepted;
    private SimChoice sim;
    private TerminalChoice terminal;
    /** Information bancaire tokenisée du mandat SEPA, renvoyée par POST /sepa-mandates. */
    private IbanToken ibanToken;
    /**
     * Titulaire du compte bancaire, tel que saisi avec l'IBAN (peut différer du titulaire de la ligne, holder) ;
     * obligatoire avec le mandat SEPA.
     */
    private String ibanHolder;
    private String simReason;
    private String contractRef;
    private Boolean contractSigned;
    private Boolean cgvAccepted;
    private Boolean privacyAccepted;

    public OrderRequest() {
    }

    public OrderRequest(final Flow flow, final String customerId, final String lineMsisdn, final Identity holder, final Address billingAddress, final NumberChoice number, final ProductRef offer, final List<ProductRef> options, final Sponsor openMlSponsor, final SimChoice sim, final TerminalChoice terminal, final IbanToken ibanToken, final String simReason, final String contractRef, final Boolean contractSigned, final Boolean cgvAccepted, final Boolean privacyAccepted) {
        this.flow = flow;
        this.customerId = customerId;
        this.lineMsisdn = lineMsisdn;
        this.holder = holder;
        this.billingAddress = billingAddress;
        this.number = number;
        this.offer = offer;
        this.options = options;
        this.openMlSponsor = openMlSponsor;
        this.sim = sim;
        this.terminal = terminal;
        this.ibanToken = ibanToken;
        this.simReason = simReason;
        this.contractRef = contractRef;
        this.contractSigned = contractSigned;
        this.cgvAccepted = cgvAccepted;
        this.privacyAccepted = privacyAccepted;
    }

    public Flow getFlow() {
        return flow;
    }

    public void setFlow(final Flow flow) {
        this.flow = flow;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(final String customerId) {
        this.customerId = customerId;
    }

    public String getLineMsisdn() {
        return lineMsisdn;
    }

    public void setLineMsisdn(final String lineMsisdn) {
        this.lineMsisdn = lineMsisdn;
    }

    public String getSearchMsisdn() {
        return searchMsisdn;
    }

    public void setSearchMsisdn(final String searchMsisdn) {
        this.searchMsisdn = searchMsisdn;
    }

    public Identity getHolder() {
        return holder;
    }

    public void setHolder(final Identity holder) {
        this.holder = holder;
    }

    public Address getBillingAddress() {
        return billingAddress;
    }

    public void setBillingAddress(final Address billingAddress) {
        this.billingAddress = billingAddress;
    }

    public NumberChoice getNumber() {
        return number;
    }

    public void setNumber(final NumberChoice number) {
        this.number = number;
    }

    public ProductRef getOffer() {
        return offer;
    }

    public void setOffer(final ProductRef offer) {
        this.offer = offer;
    }

    public ChangeServiceDto getChangeService() {
        return changeService;
    }

    public void setChangeService(final ChangeServiceDto changeService) {
        this.changeService = changeService;
    }

    public OpenMl getOpenMl() {
        return openMl;
    }

    public void setOpenMl(final OpenMl openMl) {
        this.openMl = openMl;
    }

    public ProductRef getPromo() {
        return promo;
    }

    public void setPromo(final ProductRef promo) {
        this.promo = promo;
    }

    public List<ProductRef> getOptions() {
        return options;
    }

    public void setOptions(final List<ProductRef> options) {
        this.options = options;
    }

    /** Identifiant catalogue de l'offre choisie ; null sans offre. */
    @JsonIgnore
    public String getOfferId() {
        return offer == null ? null : offer.getId();
    }

    public Sponsor getOpenMlSponsor() {
        return openMlSponsor;
    }

    public void setOpenMlSponsor(final Sponsor openMlSponsor) {
        this.openMlSponsor = openMlSponsor;
    }

    /** N° du sponsor Open ML ; null sans remise Open ML. */
    @JsonIgnore
    public String getOpenMlSponsorMsisdn() {
        return openMlSponsor == null ? null : openMlSponsor.msisdn();
    }

    public Boolean getOpenMlConditionsAccepted() {
        return openMlConditionsAccepted;
    }

    public void setOpenMlConditionsAccepted(final Boolean openMlConditionsAccepted) {
        this.openMlConditionsAccepted = openMlConditionsAccepted;
    }

    public SimChoice getSim() {
        return sim;
    }

    public void setSim(final SimChoice sim) {
        this.sim = sim;
    }

    public TerminalChoice getTerminal() {
        return terminal;
    }

    public void setTerminal(final TerminalChoice terminal) {
        this.terminal = terminal;
    }

    public IbanToken getIbanToken() {
        return ibanToken;
    }

    public void setIbanToken(final IbanToken ibanToken) {
        this.ibanToken = ibanToken;
    }

    public String getIbanHolder() {
        return ibanHolder;
    }

    public void setIbanHolder(final String ibanHolder) {
        this.ibanHolder = ibanHolder;
    }

    public String getSimReason() {
        return simReason;
    }

    public void setSimReason(final String simReason) {
        this.simReason = simReason;
    }

    public String getContractRef() {
        return contractRef;
    }

    public void setContractRef(final String contractRef) {
        this.contractRef = contractRef;
    }

    public Boolean getContractSigned() {
        return contractSigned;
    }

    public void setContractSigned(final Boolean contractSigned) {
        this.contractSigned = contractSigned;
    }

    public Boolean getCgvAccepted() {
        return cgvAccepted;
    }

    public void setCgvAccepted(final Boolean cgvAccepted) {
        this.cgvAccepted = cgvAccepted;
    }

    public Boolean getPrivacyAccepted() {
        return privacyAccepted;
    }

    public void setPrivacyAccepted(final Boolean privacyAccepted) {
        this.privacyAccepted = privacyAccepted;
    }

    /** Identifiants catalogue des options choisies, liste vide si absentes (une référence sans id donne null). */
    @JsonIgnore
    public List<String> getOptionsOrEmpty() {
        return options == null ? List.of() : options.stream().map(o -> o == null ? null : o.getId()).toList();
    }

    @Override
    public boolean equals(final Object o) {
        return this == o || o instanceof final OrderRequest that
                && Objects.equals(flow, that.flow) && Objects.equals(customerId, that.customerId) && Objects.equals(lineMsisdn, that.lineMsisdn) && Objects.equals(searchMsisdn, that.searchMsisdn) && Objects.equals(holder, that.holder) && Objects.equals(billingAddress, that.billingAddress) && Objects.equals(number, that.number) && Objects.equals(offer, that.offer) && Objects.equals(promo, that.promo) && Objects.equals(openMl, that.openMl) && Objects.equals(options, that.options) && Objects.equals(changeService, that.changeService) && Objects.equals(openMlSponsor, that.openMlSponsor) && Objects.equals(openMlConditionsAccepted, that.openMlConditionsAccepted) && Objects.equals(sim, that.sim) && Objects.equals(terminal, that.terminal) && Objects.equals(ibanToken, that.ibanToken) && Objects.equals(ibanHolder, that.ibanHolder) && Objects.equals(simReason, that.simReason) && Objects.equals(contractRef, that.contractRef) && Objects.equals(contractSigned, that.contractSigned) && Objects.equals(cgvAccepted, that.cgvAccepted) && Objects.equals(privacyAccepted, that.privacyAccepted);
    }

    @Override
    public int hashCode() {
        return Objects.hash(flow, customerId, lineMsisdn, searchMsisdn, holder, billingAddress, number, offer, promo, openMl, options, changeService, openMlSponsor, openMlConditionsAccepted, sim, terminal, ibanToken, ibanHolder, simReason, contractRef, contractSigned, cgvAccepted, privacyAccepted);
    }

    @Override
    public String toString() {
        return "OrderRequest[" + "flow=" + flow + ", " + "customerId=" + customerId + ", " + "lineMsisdn=" + lineMsisdn + ", " + "searchMsisdn=" + searchMsisdn + ", " + "holder=" + holder + ", " + "billingAddress=" + billingAddress + ", " + "number=" + number + ", " + "offer=" + offer + ", " + "promo=" + promo + ", " + "openMl=" + openMl + ", " + "options=" + options + ", " + "changeService=" + changeService + ", " + "openMlSponsor=" + openMlSponsor + ", " + "openMlConditionsAccepted=" + openMlConditionsAccepted + ", " + "sim=" + sim + ", " + "terminal=" + terminal + ", " + "ibanToken=" + ibanToken + ", " + "ibanHolder=" + ibanHolder + ", " + "simReason=" + simReason + ", " + "contractRef=" + contractRef + ", " + "contractSigned=" + contractSigned + ", " + "cgvAccepted=" + cgvAccepted + ", " + "privacyAccepted=" + privacyAccepted + "]";
    }
}
