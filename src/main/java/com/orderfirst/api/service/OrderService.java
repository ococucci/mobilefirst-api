package com.orderfirst.api.service;

import com.orderfirst.api.model.NumberChoice;
import com.orderfirst.api.model.OfferOption;
import com.orderfirst.api.model.OfferSnapshot;
import com.orderfirst.api.model.OpenMlApplied;
import com.orderfirst.api.model.ChangeServiceDto;
import java.util.ArrayList;
import com.orderfirst.api.model.ParameterValue;
import com.orderfirst.api.model.ChangeServiceOption;
import com.orderfirst.api.model.OptionsChange;
import com.orderfirst.api.model.CreatedOrder;
import com.orderfirst.api.model.Customer;
import com.orderfirst.api.model.CustomerType;
import com.orderfirst.api.model.FamilyId;
import com.orderfirst.api.model.Flow;
import com.orderfirst.api.model.Line;
import com.orderfirst.api.model.NumberMode;
import com.orderfirst.api.model.Offer;
import com.orderfirst.api.model.OrderRequest;
import com.orderfirst.api.model.OrderValidated;
import com.orderfirst.api.model.Address;
import com.orderfirst.api.model.PortabilityEligibility;
import com.orderfirst.api.model.ProductRef;
import com.orderfirst.api.model.Promo;
import com.orderfirst.api.model.Score;
import com.orderfirst.api.model.Sponsor;
import com.orderfirst.api.model.TerminalSnapshot;
import com.orderfirst.api.domain.ReferenceData;
import com.orderfirst.api.domain.ApiException;
import com.orderfirst.api.domain.Rules;
import com.orderfirst.api.domain.Validation;
import com.orderfirst.api.port.CountryPort;
import com.orderfirst.api.port.PnmPort;
import com.orderfirst.api.port.DocumentPort;
import com.orderfirst.api.port.ImlPort;
import com.orderfirst.api.port.ManagePaymentPort;
import com.orderfirst.api.port.OrderEventPublisher;
import com.orderfirst.api.port.OrderPort;
import com.orderfirst.api.port.RessourcePort;
import com.orderfirst.api.port.RhocPort;
import com.orderfirst.api.port.ScoringPort;
import com.orderfirst.api.port.SiFinancierPort;
import com.orderfirst.api.port.SiFinancierPort.IccidCheck;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static com.orderfirst.api.domain.Rules.isBlank;

/**
 * Validation et création de la commande (écran « Vérifiez la commande »). Toutes les règles de gestion sont
 * revérifiées côté serveur : le front n'est pas une source de confiance. Les montants sont recalculés ici.
 */
@Service
public class OrderService {
    private final CustomerService customers;
    private final CatalogService catalog;
    private final RhocPort rhoc;
    private final RessourcePort ressource;
    private final ScoringPort scoring;
    private final SiFinancierPort siFinancier;
    private final ImlPort iml;
    private final DocumentPort documents;
    private final OrderPort orders;
    private final OrderEventPublisher bus;
    private final ManagePaymentPort payments;
    private final Clock clock;
    private final CountryPort countries;
    private final PnmPort pnm;
    /** Montant dû en caisse par commande, pour contrôler l'encaissement. */
    private final Map<String, Double> cashDueByOrder = new ConcurrentHashMap<>();

    public OrderService(final CustomerService customers, final CatalogService catalog, final RhocPort rhoc,
                        final RessourcePort ressource, final ScoringPort scoring, final SiFinancierPort siFinancier,
                        final ImlPort iml, final DocumentPort documents, final OrderPort orders,
                        final OrderEventPublisher bus, final ManagePaymentPort payments, final Clock clock,
                        final CountryPort countries, final PnmPort pnm) {
        this.customers = customers;
        this.catalog = catalog;
        this.rhoc = rhoc;
        this.ressource = ressource;
        this.scoring = scoring;
        this.siFinancier = siFinancier;
        this.iml = iml;
        this.documents = documents;
        this.orders = orders;
        this.bus = bus;
        this.payments = payments;
        this.clock = clock;
        this.countries = countries;
        this.pnm = pnm;
    }






    public CreatedOrder create(final OrderRequest request) {
        final var checked = validate(request);
        final var offer = request.getFlow() == Flow.acquisition || request.getFlow() == Flow.forfait ? snapshot(request, checked) : null;
        final var optionsChange = request.getFlow() == Flow.options ? optionsChange(request, checked) : null;
        if (optionsChange != null) {
            // Ajouts, retraits et modifications de paramètres tels que calculés par le serveur (ceux préparés par le
            // front ne font pas foi) ; les options ajoutées portent les valeurs de leurs paramètres.
            final var add = optionsChange.getAdded().stream().map(option -> {
                final var added = ChangeServiceOption.of(option);
                added.setParameters(option.getParameters().isEmpty() ? null : request.getOptions().stream()
                        .filter(ref -> option.getId().equals(ref.getId())).findFirst().map(ProductRef::getParameters).orElse(null));
                return added;
            }).toList();
            final var remove = optionsChange.getRemoved().stream().map(ChangeServiceOption::of).toList();
            request.setChangeService(new ChangeServiceDto(add, remove, modifiedOptions(request, checked.offer(), checked.line())));
        }
        final var created = orders.create(checked.msisdn(), payload(request, checked, offer, optionsChange));
        if (request.getFlow() == Flow.acquisition && request.getNumber().getMode() == NumberMode.nouveau) {
            ressource.reserve(request.getNumber().getMsisdn());
        }
        if (request.getSim() != null) {
            siFinancier.consumeIccid(request.getSim().getIccid());
        }
        cashDueByOrder.put(created.getOrderNumber(), checked.cashDue());
        bus.publish(new OrderValidated(OrderEventPublisher.TOPIC, created.getOrderNumber(), created.getCreatedAt(), request.getFlow(),
                request.getCustomerId(), checked.msisdn(), checked.cashDue(), offer, optionsChange, checked.terminal(), request));
        return new CreatedOrder(created.getOrderNumber(), created.getCreatedAt(), checked.cashDue());
    }

    /** Enregistre le paiement effectué en caisse (enabler managePayment). */
    public String recordCashPayment(final String orderNumber, final Double amount) {
        final var due = cashDueByOrder.get(orderNumber);
        if (due == null) {
            throw ApiException.notFound("Commande " + orderNumber + " introuvable.");
        }
        if (due == 0) {
            throw ApiException.rule("Aucun montant n'est à régler en caisse pour cette commande.");
        }
        new Validation().check(amount == null || Math.abs(due - amount) > 0.001, "amount",
                String.format(java.util.Locale.FRANCE, "Le montant encaissé doit être de %.2f €.", due)).throwIfInvalid();
        return payments.recordCashPayment(orderNumber, amount);
    }

    /**
     * Résultat des contrôles : numéro de la ligne concernée, montant à régler en caisse, remise choisie parmi celles de
     * l'offre et, pour une acquisition avec terminal, le terminal vendu au prix du niveau de l'offre.
     */
    public record Checked(String msisdn, double cashDue, Customer customer, Offer offer, Promo promo, Line line, TerminalSnapshot terminal) {
    }

    public Checked validate(final OrderRequest r) {
        return validate(r, true);
    }

    /**
     * @param withConfirmation false pour générer le contrat : la signature et les acceptations
     *                         ne sont contrôlées qu'à la validation.
     */
    public Checked validate(final OrderRequest r, final boolean withConfirmation) {
        if (r == null || r.getFlow() == null) {
            new Validation().check(true, "flow", "La demande est obligatoire.").throwIfInvalid();
        }
        if (isBlank(r.getCustomerId())) {
            new Validation().check(true, "customerId", "Le client est obligatoire.").throwIfInvalid();
        }
        final var customer = customers.byId(r.getCustomerId());
        if (customer.getScore() == Score.rouge) {
            throw ApiException.rule("Score Préventel rouge : aucune vente possible.");
        }
        final var v = new Validation();
        final var checked = switch (r.getFlow()) {
            case acquisition -> acquisition(r, customer, v);
            case forfait -> forfait(r, customer, v);
            case options -> options(r, customer, v);
            case sim -> sim(r, customer, v);
        };
        if (withConfirmation) {
            confirmation(r, v);
        }
        v.throwIfInvalid();
        normalizeRefs(r, checked);
        return checked;
    }

    /**
     * Références de la commande telles que dans le catalogue : identifiant BSCS et libellé de l'offre, de sa remise et des options
     * (ceux envoyés par le front ne font pas foi).
     */
    private static void normalizeRefs(final OrderRequest r, final Checked checked) {
        if (r.getFlow() == Flow.sim && checked.customer() != null) {
            // Changement de SIM : titulaire et adresse du client tels que connus du SI (le front ne les envoie pas).
            r.setHolder(checked.customer().getIdentity());
            r.setBillingAddress(checked.customer().getAddress());
        }
        final var offer = checked.offer();
        // Remise Open ML : celle de l'offre (avec son bscsId), seulement si un sponsor est activé et la remise possible.
        r.setOpenMl(offer != null && !isBlank(r.getOpenMlSponsorMsisdn()) && Rules.isOpenMlAvailable(offer, checked.line())
                ? offer.getOpenMl() : null);
        if (offer == null) {
            return;
        }
        if (r.getOffer() != null && offer.getId().equals(r.getOfferId())) {
            r.setOffer(ProductRef.of(offer));
        }
        // Remise api-promo advice choisie (pas Open ML), telle que dans le catalogue ; null si l'offre n'en a pas.
        r.setPromo(checked.promo() == null ? null : ProductRef.of(checked.promo()));
        if (r.getOptions() != null) {
            // Options telles que dans le catalogue, avec les valeurs retenues de leurs paramètres.
            r.setOptions(r.getOptions().stream().map(sent -> offer.option(sent.getId()).map(option -> {
                final var ref = ProductRef.of(option);
                ref.setParameters(parameterValues(option, sent, checked.line()));
                return ref;
            }).orElse(new ProductRef(sent.getId(), null, null))).toList());
        }
    }

    private Checked acquisition(final OrderRequest r, final Customer customer, final Validation v) {
        if (customer.getType() == CustomerType.PRO) {
            throw ApiException.rule("Client entreprise : seuls les actes de gestion sur un client existant sont autorisés.");
        }
        Rules.withTerritoire(r.getBillingAddress());
        v.identity("holder", r.getHolder(), true, today()).address("billingAddress", r.getBillingAddress())
                .country("holder.nationalite", r.getHolder() == null ? null : r.getHolder().getNationalite(), countries::exists);
        number(r.getNumber(), r.getBillingAddress(), v);
        final var offer = offer(r.getOfferId(), customer.getScore(), v);
        checkOptions(r, offer, null, v);
        final var promo = selectedPromo(r, offer, v);
        openMl(r, offer, null, v);
        checkSim(r, v);
        final var isCard = offer != null && offer.getFamily() == FamilyId.prepaye;
        final var terminal = isCard ? null : terminal(r, offer, v);
        if (!isCard) {
            final var token = r.getIbanToken();
            if (token == null || isBlank(token.getUid())) {
                v.check(true, "ibanToken", "Enregistrez le mandat SEPA avant de continuer.");
            } else {
                // Le jeton de la commande doit être celui enregistré par IML, et le mandat enregistré (TOKENIZED).
                final var stored = iml.token(token.getUid()).orElse(null);
                if (stored == null || !stored.sameToken(token)) {
                    v.check(true, "ibanToken", "Les coordonnées bancaires ne correspondent pas au mandat SEPA : enregistrez à nouveau le mandat.");
                } else if (stored.getStatus() != null && !"TOKENIZED".equals(stored.getStatus())) {
                    v.check(true, "ibanToken", "Le mandat SEPA n'est pas enregistré : enregistrez-le à nouveau.");
                } else {
                    // Banque, agence, BIC et état tels qu'IML les connaît (ceux envoyés par le front ne font pas foi).
                    r.setIbanToken(stored);
                }
            }
            // Titulaire du compte saisi avec l'IBAN (peut différer du titulaire de la ligne).
            v.check(isBlank(r.getIbanHolder()), "ibanHolder", "Le titulaire du compte est obligatoire.");
            if (!isBlank(r.getIbanHolder())) {
                r.setIbanHolder(r.getIbanHolder().trim());
            }
        }
        final var msisdn = r.getNumber() == null ? "" : Rules.digits(
                r.getNumber().getMode() == NumberMode.portabilite ? r.getNumber().getPortedMsisdn() : r.getNumber().getMsisdn());
        return new Checked(msisdn, Rules.acquisitionCashDue(offer, terminal == null ? 0 : terminal.getPrice()), customer, offer, promo, null, terminal);
    }

    private Checked forfait(final OrderRequest r, final Customer customer, final Validation v) {
        final var line = modifiableLine(r, customer, v);
        var score = customer.getScore();
        if (line != null && line.isCard()) {
            score = scoring.rescore(customer);
            if (score != Score.vert) {
                throw ApiException.rule("Re-scoring Préventel " + score + " : aucun forfait ne peut être pris pour cette ligne Card.");
            }
        }
        final var offer = offer(r.getOfferId(), score, v);
        v.check(offer != null && line != null && offer.getId().equals(line.getOfferId()), "offer", "Choisissez une offre différente de l'offre actuelle.");
        v.check(offer != null && line != null && !offer.getId().equals(line.getOfferId()) && !catalog.isEligible(line.getOfferId(), offer.getId()),
                "offer", "Cette offre n'est pas proposée depuis l'offre actuelle de la ligne.");
        checkOptions(r, offer, line, v);
        final var promo = selectedPromo(r, offer, v);
        openMl(r, offer, line, v);
        // Passage à une Carte Prépayée : son tarif unique est à régler en caisse.
        return new Checked(line == null ? "" : line.getMsisdn(), Rules.oneOffPrice(offer), customer, offer, promo, line, null);
    }

    private Checked options(final OrderRequest r, final Customer customer, final Validation v) {
        final var line = modifiableLine(r, customer, v);
        // Options proposées : celles du service eligibleOptions pour l'offre de la ligne, même si elle n'est plus au catalogue.
        // Les options de la ligne absentes de cette liste (services techniques…) ne sont ni affichées ni retirées.
        final var offer = line == null ? null : lineOffer(line, customer);
        v.check(offer != null && offer.getOptions().isEmpty(), "options", "Aucune option n'est proposée pour l'offre de cette ligne.");
        checkOptions(r, offer, line, v);
        if (offer != null && !v.has("options")) {
            v.check(Objects.equals(paidOptions(offer, line.getOptions()), paidOptions(offer, r.getOptionsOrEmpty()))
                    && modifiedOptions(r, offer, line).isEmpty(), "options", "Ajoutez, retirez ou modifiez au moins une option.");
        }
        return new Checked(line == null ? "" : line.getMsisdn(), 0, customer, offer, null, line, null);
    }

    /** Offre actuelle de la ligne, avec pour options celles du service eligibleOptions (hors catalogue si besoin). */
    private Offer lineOffer(final Line line, final Customer customer) {
        final var offer = new Offer();
        offer.setId(line.getOfferId());
        offer.setLabel(line.getOfferLabel());
        // Territoire de l'adresse du client et segmentation, comme les demande le front.
        final var address = Rules.withTerritoire(customer.getAddress());
        offer.setOptions(catalog.eligibleOptions(line.getOfferId(),
                Rules.catalogArea(address == null ? null : address.getTerritoire()), Rules.segmentation(customer)));
        return offer;
    }

    /** Options payantes choisies : une option incluse ne compte pas comme un ajout ou un retrait. */
    private static Set<String> paidOptions(final Offer offer, final List<String> ids) {
        return Rules.selectedOptions(offer, ids).stream().filter(o -> !o.isIncluded()).map(OfferOption::getId)
                .collect(java.util.stream.Collectors.toSet());
    }

    private Checked sim(final OrderRequest r, final Customer customer, final Validation v) {
        final var line = modifiableLine(r, customer, v);
        v.check(ReferenceData.simReasons().stream().noneMatch(reason -> reason.getId().equals(r.getSimReason())), "simReason",
                "Choisissez la raison du changement.");
        checkSim(r, v);
        return new Checked(line == null ? "" : line.getMsisdn(), Rules.simChangeFee(r.getSimReason()), customer, null, null, line, null);
    }

    // ----- Contrôles communs

    private Line modifiableLine(final OrderRequest r, final Customer customer, final Validation v) {
        if (isBlank(r.getLineMsisdn())) {
            v.check(true, "lineMsisdn", "Choisissez la ligne concernée.");
            return null;
        }
        // Détail de la ligne (offre, options...) : la liste des lignes du client peut n'en donner qu'un résumé.
        final var line = customers.lineDetail(customer.getId(), r.getLineMsisdn());
        if (!orders.linesWithPendingOrder(List.of(line.getMsisdn())).isEmpty()) {
            throw ApiException.rule("La ligne " + line.getMsisdn() + " a une commande en cours : elle ne peut pas être modifiée.");
        }
        return line;
    }

    private void number(final NumberChoice n, final Address billingAddress, final Validation v) {
        if (n == null || n.getMode() == null) {
            v.check(true, "number.mode", "Choisissez le numéro d'appel.");
            return;
        }
        if (n.getMode() == NumberMode.nouveau) {
            if (isBlank(n.getMsisdn())) {
                v.check(true, "number.msisdn", "Choisissez un numéro dans la liste.");
            } else {
                v.check(!ressource.availableNumbers().contains(Rules.digits(n.getMsisdn())), "number.msisdn", "Ce numéro n'est plus disponible.");
            }
            return;
        }
        if (isBlank(n.getRio())) {
            v.check(true, "number.rio", "Le code RIO est obligatoire.");
        } else {
            v.check(!Rules.isValidRio(n.getRio()), "number.rio", "Code RIO invalide : 12 caractères (ex. 01P123456ABC).");
        }
        if (isBlank(n.getPortedMsisdn())) {
            v.check(true, "number.portedMsisdn", "Le numéro à conserver est obligatoire.");
        } else {
            v.check(!Rules.isValidMsisdn(n.getPortedMsisdn()), "number.portedMsisdn", Validation.MSISDN_MESSAGE);
        }
        v.check(!pnm.isOperator(n.getOperator()), "number.operator", "L'opérateur donneur est obligatoire.");
        if (isBlank(n.getPortingDate())) {
            v.check(true, "number.portingDate", "La date d'exécution du portage est obligatoire.");
        } else {
            final var date = Validation.parseDate(n.getPortingDate());
            if (date == null || date.isBefore(today())) {
                v.check(true, "number.portingDate", "La date ne peut pas être dans le passé.");
            } else {
                // Jours de bascule possibles selon PNM (jours ouvrés, délai minimal de portage, 60 jours au plus).
                v.check(!pnm.businessDays().contains(date), "number.portingDate", "Le portage n'est pas possible à cette date : choisissez un jour proposé.");
            }
        }
        // Éligibilité PNM du couple numéro / RIO, une fois les champs au bon format.
        if (!v.has("number.rio") && !v.has("number.portedMsisdn") && !v.has("number.operator")) {
            final var eligibility = pnm.eligibilityIn(Rules.digits(n.getPortedMsisdn()), Rules.compact(n.getRio()), n.getOperator(),
                    billingAddress == null ? null : billingAddress.getCodePostal());
            v.check(!eligibility.eligible(), "number.rio", portabilityRefusal(eligibility));
        }
    }

    /** Message d'erreur d'une portabilité refusée par PNM, avec ses raisons. */
    static String portabilityRefusal(final PortabilityEligibility eligibility) {
        final var reasons = eligibility.reasons().stream().map(PortabilityEligibility.Reason::label).toList();
        return "Portabilité refusée" + (reasons.isEmpty() ? "." : " : " + String.join(" ", reasons));
    }

    private Offer offer(final String offerId, final Score score, final Validation v) {
        final var offer = offerId == null ? null : catalog.offer(offerId).orElse(null);
        if (offer == null) {
            v.check(true, "offer", "Choisissez un forfait.");
            return null;
        }
        v.check(!Rules.allowedFamilies(score).contains(offer.getFamily()), "offer",
                "Score " + score + " : seule l'offre Carte Prépayée est vendable.");
        return offer;
    }

    /**
     * Remise api-promo advice choisie : celle envoyée si elle est proposée avec l'offre, la première de l'offre si
     * aucune n'est envoyée ; null si l'offre n'a pas de remise.
     */
    private static Promo selectedPromo(final OrderRequest r, final Offer offer, final Validation v) {
        if (offer == null) {
            return null;
        }
        final var sent = r.getPromo() == null ? null : r.getPromo().getId();
        if (isBlank(sent)) {
            return offer.getPromos().isEmpty() ? null : offer.getPromos().get(0);
        }
        final var promo = offer.promo(sent).orElse(null);
        v.check(promo == null, "promo", "Remise non proposée avec cette offre.");
        return promo;
    }

    private void checkOptions(final OrderRequest r, final Offer offer, final Line line, final Validation v) {
        if (offer == null) {
            return;
        }
        v.check(offer.getOptions().isEmpty() && !r.getOptionsOrEmpty().isEmpty(), "options", "Aucune option n'est proposée avec cette offre.");
        v.check(r.getOptionsOrEmpty().stream().anyMatch(o -> o == null || offer.option(o).isEmpty()), "options",
                "Option non proposée avec cette offre.");
        if (!v.has("options")) {
            final var pair = Rules.incompatiblePair(offer, r.getOptionsOrEmpty());
            v.check(pair != null, "options", pair == null ? "" : "Options incompatibles : " + pair.get(0).getLabel() + " et " + pair.get(1).getLabel() + ".");
        }
        // Paramètres des options choisies : chacun renseigné (valeur envoyée, de la ligne ou par défaut) et proposé.
        if (!v.has("options")) {
            for (final ProductRef ref : r.getOptions() == null ? List.<ProductRef>of() : r.getOptions()) {
                final var option = offer.option(ref.getId()).orElseThrow();
                final var error = Rules.optionParameterError(option, ref.getParameters(),
                        Rules.optionParameterValues(option, ref.getParameters(), lineValues(line, option.getId())));
                v.check(error != null, "options", error);
                if (error != null) {
                    break;
                }
            }
        }
    }

    /** Valeurs actuelles des paramètres de cette option sur la ligne ; null sans ligne. */
    private static Map<String, String> lineValues(final Line line, final String optionId) {
        return line == null || line.getOptionParameters() == null ? null : line.getOptionParameters().get(optionId);
    }

    /** Valeurs retenues des paramètres d'une option choisie, au format de la commande ; null si elle n'en a pas. */
    private static List<ParameterValue> parameterValues(final OfferOption option, final ProductRef ref, final Line line) {
        if (option.getParameters().isEmpty()) {
            return null;
        }
        return Rules.optionParameterValues(option, ref == null ? null : ref.getParameters(), lineValues(line, option.getId()))
                .entrySet().stream().map(e -> new ParameterValue(e.getKey(), e.getValue())).toList();
    }

    /** Options gardées dont au moins un paramètre change par rapport à la ligne (ChangeServiceDto.modify). */
    private static List<ChangeServiceOption> modifiedOptions(final OrderRequest r, final Offer offer, final Line line) {
        final var current = line.getOptions() == null ? List.<String>of() : line.getOptions();
        final var modified = new ArrayList<ChangeServiceOption>();
        for (final ProductRef ref : r.getOptions() == null ? List.<ProductRef>of() : r.getOptions()) {
            final var option = offer.option(ref.getId()).orElse(null);
            if (option == null || option.getParameters().isEmpty() || !current.contains(option.getId())) {
                continue;
            }
            final var wanted = Rules.optionParameterValues(option, ref.getParameters(), lineValues(line, option.getId()));
            final var before = lineValues(line, option.getId());
            // Sans valeur enregistrée sur la ligne, la référence est la valeur par défaut du catalogue.
            if (!wanted.equals(Rules.optionParameterValues(option, null, before))) {
                final var changed = ChangeServiceOption.of(option);
                changed.setParameters(parameterValues(option, ref, line));
                modified.add(changed);
            }
        }
        return modified;
    }

    /** Terminal choisi (modèle, couleur, IMEI), au prix du niveau de l'offre ; null sans terminal ou s'il est invalide. */
    private TerminalSnapshot terminal(final OrderRequest r, final Offer offer, final Validation v) {
        final var choice = r.getTerminal();
        if (choice == null) {
            return null;
        }
        final var terminal = isBlank(choice.getId()) ? null
                : siFinancier.terminals().stream().filter(t -> t.getId().equals(choice.getId())).findFirst().orElse(null);
        v.check(terminal == null, "terminal.id", "Choisissez un modèle de terminal.");
        v.check(terminal != null && offer != null && !Rules.hasPriceFor(terminal, offer.getLevel()), "terminal.id",
                "Ce terminal n'est pas proposé avec la gamme de l'offre choisie.");
        final var color = terminal == null ? null : terminal.color(choice.getColorId()).orElse(null);
        v.check(terminal != null && color == null, "terminal.colorId", "Choisissez une couleur proposée pour ce modèle.");
        if (isBlank(choice.getImei())) {
            v.check(true, "terminal.imei", "L'IMEI est obligatoire.");
        } else {
            v.check(!Rules.isValidImei(choice.getImei()), "terminal.imei", "IMEI invalide : 15 chiffres.");
        }
        if (terminal == null || color == null || offer == null || !Rules.hasPriceFor(terminal, offer.getLevel())) {
            return null;
        }
        return new TerminalSnapshot(terminal.getId(), terminal.getBrand(), terminal.getModel(), color, offer.getLevel(),
                Rules.terminalPrice(terminal, offer), Rules.compact(choice.getImei()));
    }

    private void openMl(final OrderRequest r, final Offer offer, final Line line, final Validation v) {
        if (isBlank(r.getOpenMlSponsorMsisdn())) {
            return;
        }
        if (!Rules.isOpenMlAvailable(offer, line)) {
            v.check(offer != null, "openMlSponsor", "Remise Open ML indisponible pour la Carte Prépayée et pour une ligne Card.");
            return;
        }
        final var sponsor = rhoc.sponsor(r.getOpenMlSponsorMsisdn()).orElse(null);
        if (sponsor == null) {
            v.check(true, "openMlSponsor", "Sponsor non reconnu.");
            return;
        }
        final var tokenId = r.getOpenMlSponsor().tokenId();
        v.check(isBlank(tokenId), "openMlSponsor", "Recherchez le sponsor avant de continuer.");
        // Le sponsor de la commande est celui de RHOC (N° national, nom, prénom), avec le jeton de la recherche.
        r.setOpenMlSponsor(new Sponsor(sponsor.msisdn(), sponsor.lastName(), sponsor.firstName(), tokenId));
        v.check(!Boolean.TRUE.equals(r.getOpenMlConditionsAccepted()), "openMlConditionsAccepted",
                "Le client doit accepter les 3 conditions (ou être titulaire de la ligne du sponsor).");
    }

    private void checkSim(final OrderRequest r, final Validation v) {
        if (r.getSim() == null || isBlank(r.getSim().getIccid())) {
            v.check(true, "sim.iccid", "La SIM est obligatoire : saisissez ou scannez l'ICCID.");
            return;
        }
        v.check(r.getSim().getType() == null, "sim.type", "Choisissez le type de SIM.");
        switch (siFinancier.checkIccid(r.getSim().getIccid())) {
            case format -> v.check(true, "sim.iccid", "ICCID invalide : 19 ou 20 chiffres commençant par 89.");
            case inconnu -> v.check(true, "sim.iccid", "ICCID inconnu du stock de la boutique.");
            case IccidCheck.ok -> {
            }
        }
    }

    private void confirmation(final OrderRequest r, final Validation v) {
        if (Rules.requiresContract(r.getFlow())) {
            v.check(!documents.exists(r.getContractRef()), "contractRef", "Le contrat doit être généré avant la validation.");
            v.check(!Boolean.TRUE.equals(r.getContractSigned()), "contractSigned", "Cochez « Le client a signé le contrat » pour valider.");
        }
        v.check(!Boolean.TRUE.equals(r.getCgvAccepted()), "cgvAccepted", "Les conditions générales de vente doivent être acceptées.");
        v.check(!Boolean.TRUE.equals(r.getPrivacyAccepted()), "privacyAccepted", "La politique de données personnelles doit être acceptée.");
    }

    private OfferSnapshot snapshot(final OrderRequest r, final Checked c) {
        final var offer = c.offer();
        final boolean openMl = !isBlank(r.getOpenMlSponsorMsisdn()) && Rules.isOpenMlAvailable(offer, c.line());
        final double monthly = Rules.monthly(offer, r.getOptionsOrEmpty(), openMl);
        return new OfferSnapshot(offer.getId(), offer.getLabel(), offer.getPrice(), Rules.selectedOptions(offer, r.getOptionsOrEmpty()),
                c.promo(), openMl ? openMlApplied(r, offer) : null, monthly, Rules.monthlyDuringPromo(c.promo(), monthly));
    }

    /** Remise Open ML de la commande : sponsor de la commande (revérifié auprès d'api RHOC à la validation). */
    private OpenMlApplied openMlApplied(final OrderRequest r, final Offer offer) {
        final var sponsor = r.getOpenMlSponsor();
        return new OpenMlApplied(offer.getOpenMl().getId(), offer.getOpenMl().getLabel(), sponsor.msisdn(),
                sponsor.lastName(), sponsor.firstName(), sponsor.tokenId(), Rules.openMlDiscount(offer));
    }

    private OptionsChange optionsChange(final OrderRequest r, final Checked c) {
        final var current = paidOptions(c.offer(), c.line().getOptions());
        final var wanted = paidOptions(c.offer(), r.getOptionsOrEmpty());
        final var added = c.offer().getOptions().stream().filter(o -> wanted.contains(o.getId()) && !current.contains(o.getId())).toList();
        final var removed = c.offer().getOptions().stream().filter(o -> current.contains(o.getId()) && !wanted.contains(o.getId())).toList();
        final double delta = added.stream().mapToDouble(OfferOption::getPrice).sum() - removed.stream().mapToDouble(OfferOption::getPrice).sum();
        return new OptionsChange(added, removed, Rules.round(delta));
    }

    private Map<String, Object> payload(final OrderRequest r, final Checked c, final OfferSnapshot offer, final OptionsChange optionsChange) {
        final var payload = new LinkedHashMap<String, Object>();
        payload.put("flow", r.getFlow());
        payload.put("customerId", r.getCustomerId());
        payload.put("msisdn", c.msisdn());
        payload.put("cashDue", c.cashDue());
        if (offer != null) {
            payload.put("offer", offer);
        }
        if (optionsChange != null) {
            payload.put("optionsChange", optionsChange);
        }
        if (c.terminal() != null) {
            payload.put("terminal", c.terminal());
        }
        payload.put("request", r);
        return payload;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
