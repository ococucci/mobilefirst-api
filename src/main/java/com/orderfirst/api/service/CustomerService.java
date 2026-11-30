package com.orderfirst.api.service;

import com.orderfirst.api.model.Address;
import com.orderfirst.api.model.Customer;
import com.orderfirst.api.model.CustomerCreation;
import com.orderfirst.api.model.CustomerUpdate;
import com.orderfirst.api.model.Identity;
import com.orderfirst.api.model.Line;
import com.orderfirst.api.model.Score;
import com.orderfirst.api.domain.ApiException;
import com.orderfirst.api.domain.Rules;
import com.orderfirst.api.domain.Validation;
import com.orderfirst.api.port.CountryPort;
import com.orderfirst.api.port.OrderPort;
import com.orderfirst.api.port.PartyPort;
import com.orderfirst.api.port.ScoringPort;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Identification du client (écrans 1 à 1f) et mise à jour de ses informations (écran Client). */
@Service
public class CustomerService {
    private final PartyPort party;
    private final ScoringPort scoring;
    private final OrderPort orders;
    private final Clock clock;
    private final CountryPort countries;

    public CustomerService(final PartyPort party, final ScoringPort scoring, final OrderPort orders, final Clock clock,
                           final CountryPort countries) {
        this.party = party;
        this.scoring = scoring;
        this.orders = orders;
        this.clock = clock;
        this.countries = countries;
    }

    /** Recherche par MSISDN ; vide si le numéro est inconnu (le front passe alors à la saisie de l'identité). */
    public Optional<Customer> findByMsisdn(final String msisdn) {
        if (!Rules.isValidMsisdn(msisdn)) {
            new Validation().check(true, "msisdn", Validation.MSISDN_MESSAGE).throwIfInvalid();
        }
        return party.findByMsisdn(msisdn);
    }

    public Optional<Customer> findById(final String id) {
        return party.findById(id);
    }

    public Customer byId(final String id) {
        return party.findById(id).orElseThrow(() -> ApiException.notFound("Client " + id + " introuvable."));
    }

    /** Recherche d'existence avant la création d'un client sans numéro. */
    public Optional<Customer> findExisting(final Identity identity) {
        new Validation().identity("identity", identity, false, today()).throwIfInvalid();
        return party.findExisting(identity);
    }


    /** Contrôle Préventel puis création du client ; pas de création si le score est rouge. */
    public CustomerCreation create(final Identity identity, final Address address) {
        new Validation().identity("identity", identity, false, today())
                .country("identity.nationalite", identity == null ? null : identity.getNationalite(), countries::exists).throwIfInvalid();
        final var score = scoring.preventel(identity);
        if (score == Score.rouge) {
            return new CustomerCreation(score, null);
        }
        return new CustomerCreation(score, party.create(identity, address == null ? new Address("", "", "", "", "", "") : Rules.withTerritoire(address), score));
    }


    /**
     * Mise à jour à l'étape Client. Le nom, le prénom ou la date de naissance modifiés relancent Préventel ;
     * avec un score rouge, rien n'est enregistré.
     */
    public CustomerUpdate update(final String id, final Identity identity, final Address address) {
        final var current = byId(id);
        new Validation().identity("identity", identity, true, today()).address("address", address)
                .country("identity.nationalite", identity == null ? null : identity.getNationalite(), countries::exists).throwIfInvalid();
        final boolean rescore = Rules.identityChangeRequiresRescore(current.getIdentity(), identity);
        final var score = rescore ? scoring.preventel(identity) : current.getScore();
        if (score == Score.rouge) {
            return new CustomerUpdate(score, rescore, current);
        }
        return new CustomerUpdate(score, rescore, party.update(id, identity, Rules.withTerritoire(address), score));
    }

    /** Lignes mobiles du client (changement de forfait, d'options ou de SIM). */
    public List<Line> lines(final String id) {
        return byId(id).getLines();
    }

    /** Lignes du client ayant une commande en cours (api-order) : elles ne peuvent pas être modifiées. */
    public List<String> pendingLines(final String id) {
        return orders.linesWithPendingOrder(byId(id).getLines().stream().map(Line::getMsisdn).toList());
    }

    /** Re-scoring Préventel d'une ligne Card avant un changement de forfait. */
    public Score rescoreCardLine(final String id, final String msisdn) {
        final var customer = byId(id);
        final var line = line(customer, msisdn);
        if (!line.isCard()) {
            throw ApiException.rule("Seule une ligne Card prépayée est re-scorée avant un changement de forfait.");
        }
        return scoring.rescore(customer);
    }

    /** Détail d'une ligne du client (offre, options, SIM...), demandé quand le vendeur choisit la ligne. */
    public Line lineDetail(final String customerId, final String msisdn) {
        final var customer = byId(customerId);
        final var n = Rules.digits(msisdn);
        return party.line(customer.getId(), n)
                .orElseThrow(() -> ApiException.notFound("La ligne " + n + " n'appartient pas au client " + customer.getId() + "."));
    }

    public static Line line(final Customer customer, final String msisdn) {
        final var n = Rules.digits(msisdn);
        return customer.getLines().stream().filter(l -> l.getMsisdn().equals(n)).findFirst()
                .orElseThrow(() -> ApiException.notFound("La ligne " + n + " n'appartient pas au client " + customer.getId() + "."));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
