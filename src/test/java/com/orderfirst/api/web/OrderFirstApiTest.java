package com.orderfirst.api.web;

import com.orderfirst.api.model.OfferLevel;
import com.orderfirst.api.model.OfferOption;
import com.orderfirst.api.model.OpenMlApplied;
import com.orderfirst.api.model.OrderValidated;
import com.orderfirst.api.model.ChangeServiceDto;
import com.orderfirst.api.model.ChangeServiceOption;
import com.orderfirst.api.model.ParameterValue;
import com.orderfirst.api.model.ProductRef;
import com.orderfirst.api.model.Sponsor;
import com.orderfirst.api.port.OrderEventPublisher;
import com.orderfirst.api.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Parcours de bout en bout sur l'API, avec les API du SI bouchonnées. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class OrderFirstApiTest {
    private static final String MARIE = """
            {"civilite":"Mme","nom":"Dupont","prenom":"Marie","dateNaissance":"1988-03-14",
             "departementNaissance":"971 · Guadeloupe","nationalite":"FR","pieceType":"CNI",
             "pieceNumero":"12AB34567","mobileContact":"0690123456","email":"marie.dupont@exemple.fr"}""";
    private static final String ADDRESS = """
            {"numeroVoie":"12","nomVoie":"rue des Flamboyants","codePostal":"97100","commune":"Basse-Terre","territoire":"GUADELOUPE","complement":""}""";
    private static final String TODAY = LocalDate.now(ZoneId.of("America/Guadeloupe")).toString();

    /** Messages publiés dans le bus PubSub pendant le test. */
    private static final List<Object> PUBLISHED = new ArrayList<>();

    @TestConfiguration
    static class CaptureBus {
        @Bean
        @Primary
        OrderEventPublisher capture() {
            return PUBLISHED::add;
        }
    }

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void clearBus() {
        PUBLISHED.clear();
    }

    private static OrderValidated published() {
        return (OrderValidated) PUBLISHED.getLast();
    }

    private ResultActions send(final String url, final String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Enregistre le mandat SEPA et renvoie les champs de la commande : "ibanToken":{...},"ibanHolder":"…". */
    private String mandate() throws Exception {
        final var body = send("/api/v1/sepa-mandates", """
                {"holder":"Marie Dupont","iban":"FR76 3000 6000 0112 3456 7890 189"}""")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return "\"ibanToken\":" + body + ",\"ibanHolder\":\" Marie Dupont \"";
    }

    private String contract(final String order) throws Exception {
        final var body = send("/api/v1/contracts", order).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"documentId\":\"([^\"]+)\".*", "$1");
    }

    private static String confirmed(final String order, final String contractRef) {
        return order.substring(0, order.lastIndexOf('}'))
                + ",\"contractRef\":\"%s\",\"contractSigned\":true,\"cgvAccepted\":true,\"privacyAccepted\":true}".formatted(contractRef);
    }

    @Test
    void identificationByMsisdn() throws Exception {
        mvc.perform(get("/api/v1/customers").param("msisdn", "06 90 12 34 56"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("CL-000101"))
                .andExpect(jsonPath("$.lines").doesNotExist());
        // Les lignes sont demandées à part, pour les seules demandes qui portent sur une ligne existante.
        mvc.perform(get("/api/v1/customers/CL-000101/lines"))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[2].isCard").value(true))
                // Contrat BSCS et SIM actuelle de chaque ligne.
                .andExpect(jsonPath("$[0].contractId").value("2199201"))
                .andExpect(jsonPath("$[0].iccid").value("8933010000000000100"))
                .andExpect(jsonPath("$[2].monthlyPrice").isEmpty());
        mvc.perform(get("/api/v1/customers/CL-999999/lines")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/customers").param("msisdn", "0690000001"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mvc.perform(get("/api/v1/customers/CL-000101")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/customers/CL-999999")).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/contracts/DOC-inconnu")).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/customers").param("msisdn", "12"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("msisdn"));
        mvc.perform(get("/api/v1/customers/CL-000101/pending-lines")).andExpect(jsonPath("$[0]").value("0690550125"));
    }

    @Test
    void customerCreationRunsPreventel() throws Exception {
        send("/api/v1/customers", """
                {"identity":{"civilite":"M.","nom":"Rouge","prenom":"Test","dateNaissance":"1990-01-01","pieceType":"CNI","pieceNumero":"AB1234567"}}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.score").value("rouge"))
                .andExpect(jsonPath("$.customer").isEmpty());
        send("/api/v1/customers", """
                {"identity":{"civilite":"M.","nom":"Orange","prenom":"Test","dateNaissance":"1990-01-01","pieceType":"CNI","pieceNumero":"AB1234567"}}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.score").value("orange"))
                .andExpect(jsonPath("$.customer.id").value(startsWith("CL-9")));
        send("/api/v1/customers", "{\"identity\":{\"nom\":\"\",\"pieceNumero\":\"X1\"}}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder(
                        "identity.nom", "identity.prenom", "identity.dateNaissance", "identity.pieceType", "identity.pieceNumero")));
        send("/api/v1/customers/existence-checks", "{\"identity\":" + MARIE + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("CL-000101"));
        send("/api/v1/customers/existence-checks", "{\"identity\":" + MARIE.replace("Dupont", "Durand") + "}")
                .andExpect(status().isNoContent());
    }

    @Test
    void countriesForNationality() throws Exception {
        mvc.perform(get("/api/v1/catalog/countries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'FR')].label").value(hasItem("France")))
                .andExpect(jsonPath("$[0].label").value("Algérie"))   // triés par libellé
                .andExpect(jsonPath("$[*].id").value(hasItem("HT")));
        // La nationalité est l'identifiant d'un pays de la liste ; elle reste facultative.
        mvc.perform(put("/api/v1/customers/CL-000101").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identity\":" + MARIE.replace("\"FR\"", "\"Française\"") + ",\"address\":" + ADDRESS + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("identity.nationalite"))
                .andExpect(jsonPath("$.errors[0].message").value("Choisissez un pays dans la liste."));
        mvc.perform(put("/api/v1/customers/CL-000101").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identity\":" + MARIE.replace("\"FR\"", "\"\"") + ",\"address\":" + ADDRESS + "}"))
                .andExpect(status().isOk());
        send("/api/v1/customers", """
                {"identity":{"civilite":"M.","nom":"Nouveau","prenom":"Test","dateNaissance":"1990-01-01","nationalite":"XX","pieceType":"CNI","pieceNumero":"AB1234567"}}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("identity.nationalite"));
    }

    @Test
    void updateRescoresOnlyWhenNameChanges() throws Exception {
        mvc.perform(put("/api/v1/customers/CL-000101").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identity\":" + MARIE.replace("\"email\":\"marie.dupont@exemple.fr\"", "\"email\":\"m@exemple.fr\"") + ",\"address\":" + ADDRESS + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rescored").value(false))
                .andExpect(jsonPath("$.customer.identity.email").value("m@exemple.fr"));
        mvc.perform(put("/api/v1/customers/CL-000101").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identity\":" + MARIE.replace("Dupont", "Rouge") + ",\"address\":" + ADDRESS + "}"))
                .andExpect(jsonPath("$.rescored").value(true))
                .andExpect(jsonPath("$.score").value("rouge"))
                .andExpect(jsonPath("$.customer.identity.nom").value("Dupont"));
    }

    private String sponsorToken(final String sponsor) throws Exception {
        final var body = send("/api/v1/open-ml/sponsor-checks", "{\"sponsor\":\"" + sponsor + "\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true))
                .andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"tokenId\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void sponsorSearch() throws Exception {
        // N° international ou national : RHOC renvoie le nom, le prénom et un nouveau jeton à chaque recherche.
        send("/api/v1/open-ml/sponsor-checks", "{\"sponsor\":\"590690654321\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.msisdn").value("0690654321"))
                .andExpect(jsonPath("$.lastName").value("MARTIN"))
                .andExpect(jsonPath("$.firstName").value("JULIEN"))
                .andExpect(jsonPath("$.tokenId").value(startsWith("RHOC-")));
        send("/api/v1/open-ml/sponsor-checks", "{\"sponsor\":\"0590 24 02 54\"}")
                .andExpect(jsonPath("$.lastName").value("ROSEMOND"));
        send("/api/v1/open-ml/sponsor-checks", "{\"sponsor\":\"0690000000\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.tokenId").doesNotExist());
    }

    @Test
    void openMlRequiresTokenAndConditions() throws Exception {
        final var order = """
                {"flow":"forfait","customerId":"CL-000101","lineMsisdn":"0690550123","offer":{"id":"bl-120"},"openMlSponsor":{"msisdn":"0690654321"}}""";
        send("/api/v1/contracts", order).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("openMlSponsor", "openMlConditionsAccepted")));
        final var withToken = order.replace("{\"msisdn\":\"0690654321\"}", "{\"msisdn\":\"0690654321\",\"tokenId\":\"%s\"}".formatted(sponsorToken("0690654321")));
        send("/api/v1/contracts", withToken).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(contains("openMlConditionsAccepted")))
                .andExpect(jsonPath("$.errors[0].message").value("Le client doit accepter les 3 conditions (ou être titulaire de la ligne du sponsor)."));
        send("/api/v1/contracts", withToken.substring(0, withToken.lastIndexOf('}')) + ",\"openMlConditionsAccepted\":true}").andExpect(status().isCreated());
    }

    @Test
    void acquisitionWithTerminalAndOpenMl() throws Exception {
        final var token = sponsorToken("0690 65 43 21");
        final var order = """
                {"flow":"acquisition","customerId":"CL-000101","holder":%s,"billingAddress":%s,
                 "number":{"mode":"nouveau","msisdn":"0690123481"},"offer":{"id":"bl-60","bscsId":"999","libelle":"falsifié"},"promo":{"id":"promo-10e-6m","bscsId":"1","libelle":"faux"},"options":[{"id":"multisim"}],
                 "openMlSponsor":{"msisdn":"590690654321","lastName":"falsifié","tokenId":"%s"},"openMlConditionsAccepted":true,
                 "sim":{"type":"physique","iccid":"8933 0100 0000 0000 019"},
                 "terminal":{"id":"sam-a15","colorId":"sam-a15-noir","imei":"490154203237518"},%s}"""
                .formatted(MARIE, ADDRESS, token, mandate());
        final var contractRef = contract(order);
        mvc.perform(get("/api/v1/contracts/" + contractRef))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(content().string(startsWith("%PDF-1.4")));
        send("/api/v1/orders", order).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("contractRef", "contractSigned", "cgvAccepted", "privacyAccepted")));
        send("/api/v1/orders", confirmed(order, contractRef))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderNumber").value(startsWith("CMD-")))
                .andExpect(jsonPath("$.cashDue").value(99.0)); // Galaxy A15 au tarif silver de bl-60
        // L'offre vendue est recopiée dans le message : bl-60 22,99 + Multi-SIM 3 − Open ML 10, puis −10 € pendant 6 mois.
        final var offer = published().getOffer();
        assertEquals("bl-60", offer.getId());
        assertEquals(List.of("multisim"), offer.getOptions().stream().map(OfferOption::getId).toList());
        assertEquals("promo-10e-6m", offer.getPromo().getId());
        // Offre et options référencées avec l'identifiant BSCS et le libellé du catalogue (pas ceux envoyés par le front).
        assertEquals(new ProductRef("bl-60", "1092", "Forfait bloqué 60 Go"), published().getOrder().getOffer());
        assertEquals("303", published().getOrder().getOptions().get(0).getBscsId());
        // Remise choisie (api-promo advice) : bscsId et libellé du catalogue, pas ceux envoyés.
        assertEquals(new ProductRef("promo-10e-6m", "2201", "−10 € / 6 mois"), published().getOrder().getPromo());
        // Sponsor activé : remise Open ML de l'offre, avec son identifiant BSCS.
        assertEquals("OPENML_10E", published().getOrder().getOpenMl().getId());
        assertEquals("2310", published().getOrder().getOpenMl().getBscsId());
        assertEquals("multisim", published().getOrder().getOptions().get(0).getId());
        // Sponsor (nom et prénom selon RHOC) et jeton de la vérification conservés avec la commande.
        assertEquals(new OpenMlApplied("OPENML_10E", "Open ML −10 €/mois", "0690654321", "MARTIN", "JULIEN", token, 10), offer.getOpenMl());
        // La commande porte le sponsor de RHOC (N° national, nom, prénom) avec le jeton de la recherche.
        assertEquals(new Sponsor("0690654321", "MARTIN", "JULIEN", token), published().getOrder().getOpenMlSponsor());
        assertEquals(15.99, offer.getMonthlyPrice());
        assertEquals(5.99, offer.getMonthlyPriceDuringPromo());
        final var terminal = published().getTerminal();
        assertEquals("Galaxy A15 128Go", terminal.getModel());
        assertEquals("noir", terminal.getColor().getLabel());
        assertEquals(OfferLevel.silver, terminal.getLevel());
        assertEquals(99.0, terminal.getPrice());
        mvc.perform(get("/api/v1/numbers/available")).andExpect(jsonPath("$").value(not(hasItem("0690123481"))));
        send("/api/v1/hardware/iccid-checks", "{\"iccid\":\"8933010000000000019\"}").andExpect(jsonPath("$.result").value("inconnu"));
    }

    @Test
    void catalogOffersCarryTheirOptionsAndPromos() throws Exception {
        mvc.perform(get("/api/v1/catalog/offers"))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].promos[0].monthlyDiscount").value(hasItem(10.0)))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].promos[1].id").value(hasItem("promo-5e-12m")))
                .andExpect(jsonPath("$[?(@.id == 'bl-20')].promos").value(hasItem(empty())))
                .andExpect(jsonPath("$[?(@.id == 'bl-120')].options[?(@.id == 'europe')].included").value(hasItem(true)))
                .andExpect(jsonPath("$[?(@.id == 'nb-200')].options[?(@.id == 'international')].price").value(hasItem(8.0)))
                .andExpect(jsonPath("$[?(@.id == 'pp-classique')].openMl.eligible").value(hasItem(false)))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].openMl.id").value(hasItem("OPENML_10E")))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].openMl.bscsId").value(hasItem("2310")))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].bscsId").value(hasItem("1092")))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].promos[0].bscsId").value(hasItem("2201")))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].options[?(@.id == 'multisim')].bscsId").value(hasItem("303")))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].openMl.label").value(hasItem("Open ML −10 €/mois")))
                .andExpect(jsonPath("$[?(@.id == 'bl-20')].openMl.label").value(hasItem("Open ML −5 €/mois")))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].level").value(hasItem("silver")))
                .andExpect(jsonPath("$[?(@.id == 'pp-classique')].level").value(hasItem("card")))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].options[?(@.id == 'europe-plus')].incompatibleOptions[0]").value(hasItem("europe")))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].options[?(@.id == 'europe')].incompatibleOptions").value(hasItem(empty())));
        mvc.perform(get("/api/v1/catalog/options")).andExpect(status().isNotFound());
    }

    @Test
    void eligibleOffersForAPlanChange() throws Exception {
        // Depuis une offre mobile : les autres offres mobiles, pas les offres Internet ni l'offre actuelle.
        mvc.perform(get("/api/v1/eligibleOffers/bl-60"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem("bl-120")))
                .andExpect(jsonPath("$[*].id").value(hasItem("nb-10")))
                .andExpect(jsonPath("$[*].id").value(not(hasItem("bl-60"))))
                .andExpect(jsonPath("$[*].id").value(not(hasItem("ie-4g"))))
                .andExpect(jsonPath("$[?(@.id == 'bl-120')].options").isNotEmpty());
        mvc.perform(get("/api/v1/eligibleOffers/ie-4g")).andExpect(jsonPath("$[*].id").value(hasItem("home-5g")))
                .andExpect(jsonPath("$[*].id").value(not(hasItem("bl-60"))));
        mvc.perform(get("/api/v1/eligibleOffers/inconnue")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        // Changement de forfait vers une offre non compatible : refusé.
        send("/api/v1/contracts", """
                {"flow":"forfait","customerId":"CL-000101","lineMsisdn":"0690550123","offer":{"id":"ie-4g"}}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'offer')].message")
                        .value(hasItem("Cette offre n'est pas proposée depuis l'offre actuelle de la ligne.")));
    }

    @Test
    void eligibleOptionsForAnOptionsChange() throws Exception {
        // Bouchon : la montre n'est pas proposée en modification d'options ; l'option incluse reste dans la liste.
        mvc.perform(get("/api/v1/eligibleOptions/bl-60"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem("multisim")))
                .andExpect(jsonPath("$[*].id").value(not(hasItem("montre"))));
        mvc.perform(get("/api/v1/eligibleOptions/inconnue")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        // Ajouter une option non proposée : refusé.
        send("/api/v1/orders", """
                {"flow":"options","customerId":"CL-000101","lineMsisdn":"0690123456","options":[{"id":"europe"},{"id":"multisim"},{"id":"montre"}],
                 "cgvAccepted":true,"privacyAccepted":true}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'options')].message").value(hasItem("Option non proposée avec cette offre.")));
    }

    @Test
    void lineDetailByMsisdn() throws Exception {
        mvc.perform(get("/api/v1/customers/CL-000101/lines/06 90 55 01 23"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.msisdn").value("0690550123"))
                .andExpect(jsonPath("$.offerId").isNotEmpty())
                .andExpect(jsonPath("$.options").isArray());
        mvc.perform(get("/api/v1/customers/CL-000101/lines/0690000000")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/customers/CL-999999/lines/0690550123")).andExpect(status().isNotFound());
    }

    @Test
    void terminalsCarryPricesByLevelAndColors() throws Exception {
        mvc.perform(get("/api/v1/hardware/terminals"))
                .andExpect(jsonPath("$[?(@.id == 'ip16-128')].brand").value(hasItem("APPLE")))
                .andExpect(jsonPath("$[?(@.id == 'ip16-128')].model").value(hasItem("iPhone 16 5G 128Go")))
                .andExpect(jsonPath("$[?(@.id == 'ip16-128')].prices.silver").value(hasItem(829.0)))
                .andExpect(jsonPath("$[?(@.id == 'ip16-128')].prices.platine").value(hasItem(549.0)))
                .andExpect(jsonPath("$[?(@.id == 'ip16-128')].colors[*].id").value(hasItem("ip16-128-bleu")))
                .andExpect(jsonPath("$[0].colors[0].stock").doesNotExist());
    }

    @Test
    void terminalWithoutPriceForTheOfferLevelIsRefused() throws Exception {
        // Tous les terminaux sont renvoyés, avec leurs prix : l'iPhone 15 PRO n'a pas de tarif pour les gammes < gold.
        mvc.perform(get("/api/v1/hardware/terminals"))
                .andExpect(jsonPath("$[?(@.id == 'ip15pro-128')].prices.gold").value(hasItem(869.0)))
                .andExpect(jsonPath("$[?(@.id == 'ip15pro-128')].prices.silver").isEmpty());
        // Un terminal sans tarif pour la gamme est refusé dans la commande.
        send("/api/v1/contracts", """
                {"flow":"acquisition","customerId":"CL-000101","offer":{"id":"bl-60"},
                 "terminal":{"id":"ip15pro-128","colorId":"ip15pro-128-noir","imei":"490154203237518"}}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'terminal.id')].message")
                        .value(hasItem("Ce terminal n'est pas proposé avec la gamme de l'offre choisie.")));
    }

    @Test
    void terminalColorMustBelongToTheModel() throws Exception {
        send("/api/v1/contracts", """
                {"flow":"acquisition","customerId":"CL-000101","offer":{"id":"bl-60"},
                 "terminal":{"id":"sam-a15","colorId":"ip16-128-bleu","imei":"490154203237518"}}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("terminal.colorId")))
                .andExpect(jsonPath("$.errors[*].field").value(not(hasItem("terminal.id"))));
        send("/api/v1/contracts", """
                {"flow":"acquisition","customerId":"CL-000101","offer":{"id":"bl-60"},"terminal":{"id":"inconnu","imei":"490154203237518"}}""")
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("terminal.id")));
    }

    @Test
    void incompatibleOptionsAreRefused() throws Exception {
        // Europe 25 Go déclare l'incompatibilité avec Europe 10 Go : elle vaut aussi dans l'autre sens.
        send("/api/v1/contracts", """
                {"flow":"forfait","customerId":"CL-000101","lineMsisdn":"0690550123","offer":{"id":"bl-60"},"options":[{"id":"europe"},{"id":"europe-plus"}]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("options"))
                .andExpect(jsonPath("$.errors[0].message").value("Options incompatibles : Option Europe 10 Go et Option Europe 25 Go."));
        // Europe est incluse dans bl-120 : Europe 25 Go ne peut pas être ajoutée.
        send("/api/v1/contracts", """
                {"flow":"forfait","customerId":"CL-000101","lineMsisdn":"0690550123","offer":{"id":"bl-120"},"options":[{"id":"europe-plus"}]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Options incompatibles : Option Europe 10 Go et Option Europe 25 Go."));
    }

    @Test
    void addressSuggestionsAreDetailed() throws Exception {
        mvc.perform(get("/api/v1/addresses").param("q", "Flamboyants"))
                .andExpect(jsonPath("$[0].numeroVoie").value("12"))
                .andExpect(jsonPath("$[0].nomVoie").value("rue des Flamboyants"))
                .andExpect(jsonPath("$[0].codePostal").value("97100"))
                .andExpect(jsonPath("$[0].commune").value("Basse-Terre"))
                .andExpect(jsonPath("$[0].ligne").doesNotExist());
    }

    @Test
    void territoryIsStoredOrDeducedFromPostalCode() throws Exception {
        // Transmis par le front : conservé.
        mvc.perform(put("/api/v1/customers/CL-000101").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identity\":" + MARIE + ",\"address\":{\"numeroVoie\":\"1\",\"nomVoie\":\"rue de la République\","
                                + "\"codePostal\":\"97150\",\"commune\":\"Marigot\",\"territoire\":\"ST-MARTIN\"}}"))
                .andExpect(jsonPath("$.customer.address.territoire").value("ST-MARTIN"));
        // Absent : déduit du code postal.
        mvc.perform(put("/api/v1/customers/CL-000101").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identity\":" + MARIE + ",\"address\":{\"numeroVoie\":\"4\",\"nomVoie\":\"avenue des Caraïbes\","
                                + "\"codePostal\":\"97200\",\"commune\":\"Fort-de-France\"}}"))
                .andExpect(jsonPath("$.customer.address.territoire").value("MARTINIQUE"));
        mvc.perform(get("/api/v1/customers/CL-000102")).andExpect(jsonPath("$.address.territoire").value("MARTINIQUE"));
    }

    @Test
    void creationKeepsTheAddressEntered() throws Exception {
        send("/api/v1/customers", """
                {"identity":{"civilite":"Mme","nom":"Lamarre","prenom":"Julie","dateNaissance":"1992-06-01","pieceType":"CNI","pieceNumero":"CD9876543"},
                 "address":{"numeroVoie":"3","nomVoie":"rue Frébault","codePostal":"97110","commune":"Pointe-à-Pitre","complement":"2e étage"}}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customer.address.nomVoie").value("rue Frébault"))
                .andExpect(jsonPath("$.customer.address.complement").value("2e étage"))
                .andExpect(jsonPath("$.customer.address.territoire").value("GUADELOUPE"));
    }

    @Test
    void billingAddressNeedsStreetNameButNotNumber() throws Exception {
        final var order = """
                {"flow":"acquisition","customerId":"CL-000101","billingAddress":%s}""";
        send("/api/v1/contracts", order.formatted("""
                {"numeroVoie":"12","nomVoie":"","codePostal":"97100","commune":"Basse-Terre"}"""))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("billingAddress")));
        send("/api/v1/contracts", order.formatted("""
                {"numeroVoie":"","nomVoie":"Lieu-dit Morne Rouge","codePostal":"97100","commune":"Basse-Terre"}"""))
                .andExpect(jsonPath("$.errors[*].field").value(not(hasItem("billingAddress"))));
    }

    @Test
    void optionsMustBelongToTheOffer() throws Exception {
        send("/api/v1/contracts", """
                {"flow":"forfait","customerId":"CL-000101","lineMsisdn":"0690550123","offer":{"id":"bl-60"},"options":[{"id":"international"}]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Option non proposée avec cette offre."));
    }

    @Test
    void optionsChangeOnAnOfferNoLongerInTheCatalog() throws Exception {
        // Ancienne offre absente du catalogue : les options proposées sont celles d'eligibleOptions, sans services techniques.
        mvc.perform(get("/api/v1/eligibleOptions/pro-50-ancien"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem("tv-gratuite")))
                .andExpect(jsonPath("$[*].id").value(not(hasItem("service-voix"))))
                .andExpect(jsonPath("$[?(@.id == 'multisim')].price").value(hasItem(4.0)));
        // Un service technique de la ligne ne peut pas être envoyé comme option.
        send("/api/v1/orders", """
                {"flow":"options","customerId":"CL-000201","lineMsisdn":"0690400502","options":[{"id":"tv-gratuite"},{"id":"service-voix"}],
                 "cgvAccepted":true,"privacyAccepted":true}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Option non proposée avec cette offre."));
        // Multi-SIM retirée, Sécurité ajoutée ; TV Everywhere gardée ; les services techniques ne sont pas retirés.
        send("/api/v1/orders", """
                {"flow":"options","customerId":"CL-000201","lineMsisdn":"0690400502","options":[{"id":"tv-gratuite"},{"id":"securite"}],
                 "changeService":{"add":[{"id":"securite"},{"id":"international"}],"remove":[],"modify":[]},
                 "cgvAccepted":true,"privacyAccepted":true}""")
                .andExpect(status().isCreated());
        // ChangeServiceDto recalculé par le serveur (celui envoyé par le front ne fait pas foi), avec bscsId et libellés.
        assertEquals(new ChangeServiceDto(List.of(new ChangeServiceOption("securite", "305", "Sécurité mobile")),
                List.of(new ChangeServiceOption("multisim", "303", "Multi-SIM")), List.of()), published().getOrder().getChangeService());
        final var change = published().getOptionsChange();
        assertEquals(List.of("securite"), change.getAdded().stream().map(OfferOption::getId).toList());
        assertEquals(List.of("multisim"), change.getRemoved().stream().map(OfferOption::getId).toList());
        assertEquals(-2.0, change.getMonthlyDelta());
        assertEquals(new ProductRef("securite", "305", "Sécurité mobile"), published().getOrder().getOptions().get(1));
    }

    @Test
    void optionParametersAreFilledAndChecked() throws Exception {
        // Catalogue : Multi-SIM avec une liste (1 carte par défaut), montre avec une saisie libre.
        mvc.perform(get("/api/v1/catalog/offers"))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].options[?(@.id == 'multisim')].parameters[0].possibleValues.VF_2").value(hasItem("2 cartes")))
                .andExpect(jsonPath("$[?(@.id == 'bl-60')].options[?(@.id == 'montre')].parameters[0].description").value(hasItem("N° de série de la montre")));
        final var order = """
                {"flow":"forfait","customerId":"CL-000101","lineMsisdn":"0690550123","offer":{"id":"bl-60"},"options":[%s]}""";
        // Paramètre libre non renseigné : refusé ; valeur hors liste : refusée ; renseignés : acceptés.
        send("/api/v1/contracts", order.formatted("{\"id\":\"montre\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Renseignez « N° de série de la montre » pour l'option eSIM montre connectée."));
        send("/api/v1/contracts", order.formatted("{\"id\":\"multisim\",\"parameters\":[{\"id\":\"FUOP_NbCartes\",\"value\":\"VF_9\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Valeur non proposée pour « Nombre de cartes SIM » (option Multi-SIM)."));
        send("/api/v1/contracts", order.formatted("{\"id\":\"montre\",\"parameters\":[{\"id\":\"FUOP_SerieMontre\",\"value\":\"SN-123\"}]}"))
                .andExpect(status().isCreated());
        // Valeur par défaut gardée telle quelle : Multi-SIM sans paramètre envoyé.
        send("/api/v1/contracts", order.formatted("{\"id\":\"multisim\"}")).andExpect(status().isCreated());
    }

    @Test
    void searchMsisdnIsKeptInThePublishedOrder() throws Exception {
        send("/api/v1/orders", """
                {"flow":"options","customerId":"CL-000101","lineMsisdn":"0690123456","searchMsisdn":"0690123457",
                 "options":[{"id":"europe"},{"id":"securite"}],"cgvAccepted":true,"privacyAccepted":true}""")
                .andExpect(status().isCreated());
        assertEquals("0690123457", published().getOrder().getSearchMsisdn());
        assertEquals("0690123456", published().getOrder().getLineMsisdn());
    }

    @Test
    void changingAnOptionParameterIsAModification() throws Exception {
        // Ligne avec Multi-SIM à 2 cartes : sans changement, refusé ; passage à 1 carte : une modification (modify).
        final var order = """
                {"flow":"options","customerId":"CL-000201","lineMsisdn":"0690400503","options":[{"id":"securite"},%s],
                 "cgvAccepted":true,"privacyAccepted":true}""";
        send("/api/v1/orders", order.formatted("{\"id\":\"multisim\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Ajoutez, retirez ou modifiez au moins une option."));
        send("/api/v1/orders", order.formatted("{\"id\":\"multisim\",\"parameters\":[{\"id\":\"FUOP_NbCartes\",\"value\":\"VF_1\"}]}"))
                .andExpect(status().isCreated());
        final var change = published().getOrder().getChangeService();
        assertTrue(change.getAdd().isEmpty());
        assertTrue(change.getRemove().isEmpty());
        assertEquals(1, change.getModify().size());
        assertEquals("multisim", change.getModify().get(0).getId());
        assertEquals(List.of(new ParameterValue("FUOP_NbCartes", "VF_1")), change.getModify().get(0).getParameters());
        // La commande porte les valeurs retenues des paramètres de chaque option.
        assertEquals(List.of(new ParameterValue("FUOP_NbCartes", "VF_1")),
                published().getOrder().getOptions().stream().filter(o -> o.getId().equals("multisim")).findFirst().orElseThrow().getParameters());
    }

    @Test
    void includedOptionIsNeitherAddedNorRemoved() throws Exception {
        // Ligne pro en Forfait 200 Go : Europe incluse, Appels internationaux à 8 € déjà actifs.
        final var unchanged = """
                {"flow":"options","customerId":"CL-000201","lineMsisdn":"0690400500","options":[{"id":"international"},{"id":"europe"}],
                 "cgvAccepted":true,"privacyAccepted":true}""";
        send("/api/v1/orders", unchanged).andExpect(status().isBadRequest());
        send("/api/v1/orders", unchanged.replace("\"europe\"", "\"multisim\"")).andExpect(status().isCreated());
        final var change = published().getOptionsChange();
        assertEquals(List.of("multisim"), change.getAdded().stream().map(OfferOption::getId).toList());
        assertTrue(change.getRemoved().isEmpty());
        assertEquals(3.0, change.getMonthlyDelta());
        assertNull(published().getOffer());
    }

    @Test
    void sepaMandateReturnsTokenizedBankDetails() throws Exception {
        send("/api/v1/sepa-mandates", """
                {"holder":"Marie Dupont","iban":"FR76 3000 6000 0112 3456 7890 189"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reference").doesNotExist())
                .andExpect(jsonPath("$.uid").isNotEmpty())
                .andExpect(jsonPath("$.codeIban").value("FR76"))
                .andExpect(jsonPath("$.bankIdentifier").value("30006"))
                .andExpect(jsonPath("$.bankBranchIdentifier").value("00001"))
                .andExpect(jsonPath("$.accountNumber").value(org.hamcrest.Matchers.matchesPattern("[A-Z]{7}8901")))
                .andExpect(jsonPath("$.ribCheckDigits").value("89"));
    }

    @Test
    void orderBankDetailsMustMatchTheMandate() throws Exception {
        final var fields = mandate();
        final var order = """
                {"flow":"acquisition","customerId":"CL-000101","holder":%s,"billingAddress":%s,
                 "number":{"mode":"nouveau","msisdn":"0690123482"},"offer":{"id":"bl-60"},
                 "sim":{"type":"physique","iccid":"8933 0100 0000 0000 027"},%s}""";
        send("/api/v1/contracts", order.formatted(MARIE, ADDRESS, fields)).andExpect(status().isCreated());
        send("/api/v1/contracts", order.formatted(MARIE, ADDRESS, fields.replace("\"codeIban\":\"FR76\"", "\"codeIban\":\"FR00\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("ibanToken"));
        send("/api/v1/contracts", order.formatted(MARIE, ADDRESS, fields.replace("\"uid\":\"", "\"uid\":\"inconnu-")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("ibanToken"));
        send("/api/v1/contracts", order.formatted(MARIE, ADDRESS, "\"ibanToken\":null"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("ibanToken"));
        // Titulaire du compte obligatoire avec le mandat.
        send("/api/v1/contracts", order.formatted(MARIE, ADDRESS, fields.replace("\"ibanHolder\":\" Marie Dupont \"", "\"ibanHolder\":\"  \"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("ibanHolder"))
                .andExpect(jsonPath("$.errors[0].message").value("Le titulaire du compte est obligatoire."));
        // Le mandat renvoie aussi la banque, l'agence, le BIC et l'état.
        assertTrue(fields.contains("\"bankName\":\"CREDIT AGRICOLE S A\""));
        assertTrue(fields.contains("\"codeBic\":\"AGRIFRPPXXX\""));
        assertTrue(fields.contains("\"status\":\"TOKENIZED\""));
        // La commande créée porte l'information bancaire tokenisée, avec la banque telle qu'IML la connaît
        // (une banque falsifiée par le front est remplacée).
        final var created = order.formatted(MARIE, ADDRESS, fields.replace("CREDIT AGRICOLE S A", "BANQUE FALSIFIEE"));
        send("/api/v1/orders", confirmed(created, contract(created))).andExpect(status().isCreated());
        final var token = published().getOrder().getIbanToken();
        assertEquals("FR76", token.getCodeIban());
        assertEquals("30006", token.getBankIdentifier());
        assertEquals("CREDIT AGRICOLE S A", token.getBankName());
        assertEquals("FRANCE", token.getBankBranchName());
        assertEquals("AGRIFRPPXXX", token.getCodeBic());
        assertEquals("TOKENIZED", token.getStatus());
        // Titulaire du compte saisi avec l'IBAN, repris (sans espaces autour) dans la commande publiée.
        assertEquals("Marie Dupont", published().getOrder().getIbanHolder());
    }

    @Test
    void acquisitionReportsEveryInvalidField() throws Exception {
        send("/api/v1/orders", """
                {"flow":"acquisition","customerId":"CL-000101","holder":{"nom":"Dupont"},
                 "number":{"mode":"portabilite","rio":"01X","portingDate":"2020-01-01"},
                 "terminal":{"id":"","imei":"1"},"sim":{"type":"physique","iccid":"1234"}}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("holder.prenom")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("billingAddress")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("number.rio")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("number.portingDate")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("offer")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("sim.iccid")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("terminal.imei")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("ibanToken")));
    }

    @Test
    void prepaidCardForOrangeScore() throws Exception {
        final var created = send("/api/v1/customers", """
                {"identity":{"civilite":"M.","nom":"Orange","prenom":"Test","dateNaissance":"1990-01-01","pieceType":"CNI","pieceNumero":"AB1234567"}}""")
                .andReturn().getResponse().getContentAsString();
        final var id = created.replaceAll(".*\"customer\":\\{\"id\":\"([^\"]+)\".*", "$1");
        final var holder = MARIE.replace("Dupont", "Orange");
        final var order = """
                {"flow":"acquisition","customerId":"%s","holder":%s,"billingAddress":%s,
                 "number":{"mode":"portabilite","rio":"03P123456ABC","portedMsisdn":"0690112233","operator":"03","portingDate":"%s"},
                 "offer":{"id":"%s"},"sim":{"type":"physique","iccid":"8933010000000000027"}}""";
        final var portingDay = firstBusinessDay();
        send("/api/v1/orders", order.formatted(id, holder, ADDRESS, portingDay, "bl-60"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'offer')].message").value(hasItem("Score orange : seule l'offre Carte Prépayée est vendable.")));
        final var prepaid = order.formatted(id, holder, ADDRESS, portingDay, "pp-classique");
        send("/api/v1/orders", confirmed(prepaid, contract(prepaid)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cashDue").value(10.0));
    }

    /** Premier jour de portage proposé par PNM pour un numéro portable. */
    private String firstBusinessDay() throws Exception {
        return send("/api/v1/portability/eligibility-checks", """
                {"msisdn":"0690112233","rio":"03P123456ABC","operator":"03"}""").andReturn().getResponse().getContentAsString()
                .replaceAll(".*\"portingDays\":\\[\"([^\"]+)\".*", "$1");
    }

    @Test
    void portabilityIsCheckedWithPnm() throws Exception {
        mvc.perform(get("/api/v1/catalog/donor-operators")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '03')].label").value(hasItem("Free Caraïbe")));
        // Contrôle à la saisie, puis dates de portage (jours ouvrés, au plus tôt le 2e jour ouvré suivant).
        final var days = send("/api/v1/portability/eligibility-checks", """
                {"msisdn":"0690112233","rio":"03P123456ABC","operator":"03"}""")
                .andExpect(status().isOk()).andExpect(jsonPath("$.eligible").value(true))
                .andExpect(jsonPath("$.portingDays").isNotEmpty()).andReturn().getResponse().getContentAsString();
        assertFalse(days.contains("\"" + TODAY + "\""));
        // RIO d'un autre opérateur et numéro non portable : pas de dates proposées.
        send("/api/v1/portability/eligibility-checks", """
                {"msisdn":"0690000666","rio":"02P123456ABC","operator":"03"}""")
                .andExpect(jsonPath("$.eligible").value(false))
                .andExpect(jsonPath("$.portingDays").isEmpty())
                .andExpect(jsonPath("$.reasons[*].code").value(hasItem("RIO_OPD")))
                .andExpect(jsonPath("$.reasons[*].code").value(hasItem("MSISDN_INCONNU")));
        send("/api/v1/portability/eligibility-checks", """
                {"msisdn":"0690112233","rio":"03X","operator":"99"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("rio")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("operator")));
        // Revérifié à la commande : RIO refusé par PNM et date de portage hors des jours proposés.
        final var order = """
                {"flow":"acquisition","customerId":"CL-000101","holder":%s,"billingAddress":%s,
                 "number":{"mode":"portabilite","rio":"02P123456ABC","portedMsisdn":"0690112233","operator":"03","portingDate":"%s"},
                 "offer":{"id":"bl-60"},"sim":{"type":"physique","iccid":"8933010000000000027"}}""";
        send("/api/v1/contracts", order.formatted(MARIE, ADDRESS, TODAY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'number.rio')].message")
                        .value(hasItem("Portabilité refusée : Le RIO ne correspond pas à l'opérateur donneur.")))
                .andExpect(jsonPath("$.errors[?(@.field == 'number.portingDate')].message")
                        .value(hasItem("Le portage n'est pas possible à cette date : choisissez un jour proposé.")));
    }

    @Test
    void businessRulesRefuseTheOrder() throws Exception {
        send("/api/v1/orders", "{\"flow\":\"acquisition\",\"customerId\":\"CL-000201\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(startsWith("Client entreprise")));
        send("/api/v1/orders", "{\"flow\":\"sim\",\"customerId\":\"CL-000103\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Score Préventel rouge : aucune vente possible."));
        send("/api/v1/orders", "{\"flow\":\"forfait\",\"customerId\":\"CL-000101\",\"lineMsisdn\":\"0690550125\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(startsWith("La ligne 0690550125 a une commande en cours")));
        mvc.perform(post("/api/v1/customers/CL-000102/lines/0696778899/rescoring")).andExpect(jsonPath("$.score").value("orange"));
        send("/api/v1/orders", "{\"flow\":\"forfait\",\"customerId\":\"CL-000102\",\"lineMsisdn\":\"0696778899\",\"offer\":{\"id\":\"nb-10\"}}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(startsWith("Re-scoring Préventel orange")));
    }

    @Test
    void theChosenPromoIsApplied() throws Exception {
        final var order = """
                {"flow":"forfait","customerId":"CL-000101","lineMsisdn":"0690550123","offer":{"id":"bl-60"}%s}""";
        // Remise non proposée avec l'offre : refusée.
        send("/api/v1/contracts", order.formatted(",\"promo\":{\"id\":\"promo-20e-3m\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'promo')].message").value(hasItem("Remise non proposée avec cette offre.")));
        // Deuxième remise de l'offre choisie : c'est elle qui est appliquée (contrat, mensualité, commande).
        final var second = order.formatted(",\"promo\":{\"id\":\"promo-5e-12m\"}");
        send("/api/v1/orders", confirmed(second, contract(second))).andExpect(status().isCreated());
        assertEquals(new ProductRef("promo-5e-12m", "2205", "−5 € / 12 mois"), published().getOrder().getPromo());
        assertEquals("promo-5e-12m", published().getOffer().getPromo().getId());
        assertEquals(17.99, published().getOffer().getMonthlyPriceDuringPromo());
    }

    @Test
    void withoutAChosenPromoTheFirstOneApplies() throws Exception {
        final var order = """
                {"flow":"forfait","customerId":"CL-000201","lineMsisdn":"0690400501","offer":{"id":"nb-100"}}""";
        send("/api/v1/orders", confirmed(order, contract(order))).andExpect(status().isCreated());
        assertEquals(new ProductRef("promo-10e-6m", "2201", "−10 € / 6 mois"), published().getOrder().getPromo());
    }

    @Test
    void cardLineChangesPlanWithoutOpenMl() throws Exception {
        final var order = """
                {"flow":"forfait","customerId":"CL-000101","lineMsisdn":"0690550124","offer":{"id":"nb-10"},"openMlSponsor":{"msisdn":"0690654321"}}""";
        send("/api/v1/contracts", order).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("openMlSponsor"));
        final var withoutOpenMl = order.replace(",\"openMlSponsor\":{\"msisdn\":\"0690654321\"}", ",\"openMl\":{\"eligible\":true,\"id\":\"faux\"}");
        send("/api/v1/orders", confirmed(withoutOpenMl, contract(withoutOpenMl))).andExpect(status().isCreated());
        // Forfait 10 Go sans remise : pas de promo dans la commande.
        assertNull(published().getOrder().getPromo());
        // Sans sponsor : pas de remise Open ML, même si le front en envoie une.
        assertNull(published().getOrder().getOpenMl());
        mvc.perform(get("/api/v1/customers/CL-000101/pending-lines")).andExpect(jsonPath("$").value(hasItem("0690550124")));
    }

    @Test
    void optionsChangeNeedsNoContract() throws Exception {
        final var unchanged = """
                {"flow":"options","customerId":"CL-000101","lineMsisdn":"0690123456","options":[{"id":"multisim"},{"id":"europe"}],"cgvAccepted":true,"privacyAccepted":true}""";
        send("/api/v1/orders", unchanged).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Ajoutez, retirez ou modifiez au moins une option."));
        send("/api/v1/contracts", unchanged).andExpect(status().isUnprocessableContent());
        send("/api/v1/orders", unchanged.replace("{\"id\":\"multisim\"},{\"id\":\"europe\"}", "{\"id\":\"europe\"},{\"id\":\"securite\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cashDue").value(0.0));
    }

    @Test
    void lostSimFeeIsCollectedAtTheCounter() throws Exception {
        final var order = """
                {"flow":"sim","customerId":"CL-000101","lineMsisdn":"0690550123","simReason":"perte-vol",
                 "sim":{"type":"esim","iccid":"8933010000000000035"}}""";
        final var body = send("/api/v1/orders", confirmed(order, contract(order)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cashDue").value(10.0))
                .andReturn().getResponse().getContentAsString();
        // Titulaire et adresse repris du client (non envoyés par le front).
        assertEquals("Dupont", published().getOrder().getHolder().getNom());
        assertEquals("97100", published().getOrder().getBillingAddress().getCodePostal());
        final var number = body.replaceAll(".*\"orderNumber\":\"([^\"]+)\".*", "$1");
        send("/api/v1/orders/" + number + "/cash-payments", "{\"amount\":5}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Le montant encaissé doit être de 10,00 €."));
        send("/api/v1/orders/" + number + "/cash-payments", "{\"amount\":10}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reference").value(startsWith("PAY-")));
        // Une action sur une commande inconnue reste une erreur 404, pas un succès 204.
        send("/api/v1/orders/CMD-inconnue/cash-payments", "{\"amount\":10}").andExpect(status().isNotFound());
    }
}
