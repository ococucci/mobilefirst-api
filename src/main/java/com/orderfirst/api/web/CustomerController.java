package com.orderfirst.api.web;

import com.orderfirst.api.model.Address;
import com.orderfirst.api.model.Customer;
import com.orderfirst.api.model.CustomerCreation;
import com.orderfirst.api.model.CustomerUpdate;
import com.orderfirst.api.model.Identity;
import com.orderfirst.api.model.Line;
import com.orderfirst.api.model.Score;
import com.orderfirst.api.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Client", description = "Identification (Party, Préventel) et informations du client")
@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {
    private final CustomerService customers;

    public CustomerController(final CustomerService customers) {
        this.customers = customers;
    }

    @Operation(summary = "Recherche du client par MSISDN (204 si le numéro est inconnu)")
    @GetMapping
    public ResponseEntity<Customer> byMsisdn(@RequestParam final String msisdn) {
        return Responses.okOrNoContent(customers.findByMsisdn(msisdn));
    }

    @Operation(summary = "Client par identifiant (204 si inconnu)")
    @GetMapping("/{id}")
    public ResponseEntity<Customer> byId(@PathVariable final String id) {
        return Responses.okOrNoContent(customers.findById(id));
    }

    public record IdentityRequest(Identity identity) {
    }

    @Operation(summary = "Recherche d'existence (nom, prénom, date de naissance, pièce) avant création d'un client sans numéro : "
            + "le client existant, ou 204 si aucun ne correspond")
    @PostMapping("/existence-checks")
    public ResponseEntity<Customer> existence(@RequestBody final IdentityRequest request) {
        return Responses.okOrNoContent(customers.findExisting(request.identity()));
    }

    public record CreateRequest(Identity identity, Address address) {
    }

    @Operation(summary = "Contrôle Préventel puis création du client (pas de création si le score est rouge)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerCreation create(@RequestBody final CreateRequest request) {
        return customers.create(request.identity(), request.address());
    }

    @Operation(summary = "Mise à jour à l'étape Client (relance Préventel si nom, prénom ou date de naissance changent)")
    @PutMapping("/{id}")
    public CustomerUpdate update(@PathVariable final String id, @RequestBody final CreateRequest request) {
        return customers.update(id, request.identity(), request.address());
    }

    @Operation(summary = "Lignes mobiles du client, demandées seulement pour un changement de forfait, d'options ou de SIM")
    @GetMapping("/{id}/lines")
    public List<Line> lines(@PathVariable final String id) {
        return customers.lines(id);
    }

    @Operation(summary = "Détail d'une ligne du client (offre, mensualité, type de SIM, options), demandé au choix de la ligne")
    @GetMapping("/{id}/lines/{msisdn}")
    public Line line(@PathVariable final String id, @PathVariable final String msisdn) {
        return customers.lineDetail(id, msisdn);
    }

    @Operation(summary = "Lignes du client ayant une commande en cours (api-order)")
    @GetMapping("/{id}/pending-lines")
    public List<String> pendingLines(@PathVariable final String id) {
        return customers.pendingLines(id);
    }

    public record ScoreResponse(Score score) {
    }

    @Operation(summary = "Re-scoring Préventel d'une ligne Card avant changement de forfait")
    @PostMapping("/{id}/lines/{msisdn}/rescoring")
    public ScoreResponse rescore(@PathVariable final String id, @PathVariable final String msisdn) {
        return new ScoreResponse(customers.rescoreCardLine(id, msisdn));
    }
}
