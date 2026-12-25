package com.orderfirst.api.domain;

import com.orderfirst.api.model.Flow;
import com.orderfirst.api.model.Promo;
import com.orderfirst.api.model.FamilyId;
import com.orderfirst.api.model.Identity;
import com.orderfirst.api.model.Line;
import com.orderfirst.api.model.Offer;
import com.orderfirst.api.model.OfferLevel;
import com.orderfirst.api.model.OfferOption;
import com.orderfirst.api.model.OpenMl;
import com.orderfirst.api.model.PieceType;
import com.orderfirst.api.model.Score;
import com.orderfirst.api.model.SimType;
import com.orderfirst.api.model.Terminal;
import com.orderfirst.api.model.TerminalColor;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RulesTest {
    private static final Identity MARIE = new Identity("Mme", "Dupont", "Marie", "1988-03-14", "971", "",
            PieceType.CNI, "12AB34567", "0690123456", "a@b.fr");

    private static Offer offer(final FamilyId family, final double price, final boolean entryLevel) {
        return new Offer("o", family, OfferLevel.silver, "Offre", "", price,
                family == FamilyId.prepaye ? OpenMl.none() : OpenMl.of("OPENML", "Open ML", entryLevel ? 5 : 10),
                List.of(new OfferOption("a", "A", 5, false), new OfferOption("inc", "Incluse", 0, true)), null);
    }

    private static Line line(final boolean card) {
        return new Line("0690123456", "o", "Offre", card ? null : 10., card, SimType.physique, List.of());
    }

    @Test
    void nationalNumber() {
        assertEquals("0690654321", Rules.nationalNumber("590690654321"));
        assertEquals("0590240254", Rules.nationalNumber("+590 590 24 02 54"));
        assertEquals("0696112233", Rules.nationalNumber("596696112233"));
        assertEquals("0612345678", Rules.nationalNumber("33612345678"));
        assertEquals("0690654321", Rules.nationalNumber("06 90 65 43 21"));
        assertEquals("", Rules.nationalNumber(null));
    }

    @Test
    void incompatibleOptionsExcludeEachOtherBothWays() {
        // c est incompatible avec a (déclaré sur c seulement) ; d est incompatible avec l'option incluse.
        final var offer = new Offer("o", FamilyId.bloque, OfferLevel.silver, "Offre", "", 20, OpenMl.of("OPENML", "Open ML", 10), List.of(
                new OfferOption("a", "A", 5, false), new OfferOption("b", "B", 3, false),
                new OfferOption("c", "C", 9, false, List.of("a")), new OfferOption("d", "D", 2, false),
                new OfferOption("inc", "Incluse", 0, true, List.of("d"))), null);
        assertNull(Rules.incompatiblePair(offer, List.of("a", "b")));
        assertEquals(List.of("a", "c"), Rules.incompatiblePair(offer, List.of("c", "a")).stream().map(OfferOption::getId).toList());
        assertEquals(List.of("d", "inc"), Rules.incompatiblePair(offer, List.of("d")).stream().map(OfferOption::getId).toList());
    }

    @Test
    void terminalPriceDependsOnOfferLevel() {
        final var terminal = new Terminal("ip16", "APPLE", "iPhone 16", Map.of(OfferLevel.nonsub, 969., OfferLevel.silver, 829., OfferLevel.platine, 549.),
                List.of(new TerminalColor("ip16-bleu", "bleu")));
        final var offer = offer(FamilyId.bloque, 20, false);
        assertEquals(829, Rules.terminalPrice(terminal, offer));
        offer.setLevel(OfferLevel.platine);
        assertEquals(549, Rules.terminalPrice(terminal, offer));
        offer.setLevel(OfferLevel.gold);
        assertThrows(IllegalStateException.class, () -> Rules.terminalPrice(terminal, offer));
    }

    @Test
    void territoryFromPostalCode() {
        assertEquals("ST-MARTIN", Rules.territoire("97150"));
        assertEquals("ST-BARTHELEMY", Rules.territoire("97133"));
        assertEquals("GUADELOUPE", Rules.territoire("97100"));
        assertEquals("MARTINIQUE", Rules.territoire("97200"));
        assertEquals("GUYANE FRANCAISE", Rules.territoire("97300"));
        assertEquals("FRANCE", Rules.territoire("75001"));
        assertEquals("", Rules.territoire(null));
    }

    @Test
    void preventelScoreLimitsFamilies() {
        assertEquals(4, Rules.allowedFamilies(Score.vert).size());
        assertEquals(List.of(FamilyId.prepaye), Rules.allowedFamilies(Score.orange));
        assertTrue(Rules.allowedFamilies(Score.rouge).isEmpty());
    }

    @Test
    void onlyNameFirstNameAndBirthDateTriggerRescore() {
        assertTrue(Rules.identityChangeRequiresRescore(MARIE, new Identity("Mme", "Durand", "Marie", "1988-03-14", "971", "", PieceType.CNI, "12AB34567", "", "")));
        assertTrue(Rules.identityChangeRequiresRescore(MARIE, new Identity("Mme", "Dupont", "Marie", "1990-01-01", "971", "", PieceType.CNI, "12AB34567", "", "")));
        assertFalse(Rules.identityChangeRequiresRescore(MARIE, new Identity("Mme", " dupont ", "Marie", "1988-03-14", "972", "", PieceType.PASSEPORT, "ZZ", "", "x@y.fr")));
    }

    @Test
    void openMl() {
        assertEquals(5, Rules.openMlDiscount(offer(FamilyId.bloque, 20, true)));
        assertEquals(10, Rules.openMlDiscount(offer(FamilyId.bloque, 20, false)));
        assertFalse(Rules.isOpenMlAvailable(offer(FamilyId.prepaye, 0, true), null));
        assertFalse(Rules.isOpenMlAvailable(offer(FamilyId.bloque, 20, false), line(true)));
        assertTrue(Rules.isOpenMlAvailable(offer(FamilyId.bloque, 20, false), line(false)));
    }

    @Test
    void monthlyPrice() {
        final var offer = offer(FamilyId.bloque, 22.99, false);
        assertEquals(17.99, Rules.monthly(offer, List.of("a"), true));
        assertEquals(0, Rules.monthly(offer(FamilyId.bloque, 5, true), List.of(), true));
        // L'option incluse est toujours active et gratuite ; une option non proposée est ignorée.
        assertEquals(List.of("a", "inc"), Rules.selectedOptions(offer, List.of("a", "x")).stream().map(OfferOption::getId).toList());
        assertEquals(22.99, Rules.monthly(offer, List.of("inc"), false));
    }

    @Test
    void catalogAreaFromTheAddressTerritory() {
        assertEquals("GUADELOUPE", Rules.catalogArea("GUADELOUPE"));
        assertEquals("GUYANE", Rules.catalogArea("GUYANE FRANCAISE"));
        assertEquals("MARTINIQUE", Rules.catalogArea("Martinique"));
        assertEquals("STBARTHELEMY", Rules.catalogArea("ST-BARTHÉLEMY"));
        assertEquals("STMARTIN", Rules.catalogArea("ST-MARTIN"));
        assertEquals("GUADELOUPE", Rules.catalogArea(null));
    }

    @Test
    void monthlyDuringTheChosenPromo() {
        assertNull(Rules.monthlyDuringPromo(null, 17.99));
        final var promo = new Promo("p", "−10 € / 6 mois", 10, 6);
        assertEquals(7.99, Rules.monthlyDuringPromo(promo, 17.99));
        assertEquals(0, Rules.monthlyDuringPromo(promo, 4));
    }

    @Test
    void cashAmounts() {
        assertEquals(10, Rules.simChangeFee("perte-vol"));
        assertEquals(0, Rules.simChangeFee("mobile"));
        // Carte Prépayée : son prix est un tarif unique, réglé en caisse, hors mensualité.
        assertEquals(15, Rules.acquisitionCashDue(offer(FamilyId.prepaye, 15, true), 0));
        assertEquals(15, Rules.oneOffPrice(offer(FamilyId.prepaye, 15, true)));
        assertEquals(0, Rules.monthly(offer(FamilyId.prepaye, 15, true), List.of(), false));
        assertEquals(0, Rules.oneOffPrice(offer(FamilyId.bloque, 20, false)));
        assertEquals(149, Rules.acquisitionCashDue(offer(FamilyId.bloque, 20, false), 149));
        assertFalse(Rules.requiresContract(Flow.options));
        assertTrue(Rules.requiresContract(Flow.sim));
    }

    @Test
    void inputChecks() {
        assertTrue(Rules.isValidMsisdn("06 90 12 34 56"));
        assertFalse(Rules.isValidMsisdn("0590123456"));
        assertFalse(Rules.isValidMsisdn("06901234AB"));
        for (final var ok : List.of("0690585163", "06 90 58 51 63", "590690585163", "+590 690 58 51 63", "00590690585163", "596696123456",
                "590590882164", "594594123456",
                "33612345678", "+33 7 12 34 56 78")) {
            assertTrue(Rules.isValidContactMobile(ok), ok);
        }
        for (final var ko : List.of("0590123456", "5906905851", "5906905851634", "59069058516A", "44612345678", "+590-690585163x",
                "610690585163")) {
            assertFalse(Rules.isValidContactMobile(ko), ko);
        }
        assertTrue(Rules.isValidRio("01P123456ABC"));
        assertFalse(Rules.isValidRio("01X123456ABC"));
        assertTrue(Rules.isValidIban("FR76 3000 6000 0112 3456 7890 189"));
        assertFalse(Rules.isValidIban("FR76 3000 6000 0112 3456 7890 188"));
        assertTrue(Rules.isValidIccid("8933 0100 0000 0000 001"));
        assertFalse(Rules.isValidIccid("1234"));
        assertTrue(Rules.isValidImei("490154203237518"));
        assertFalse(Rules.isValidImei("490154203237519"));
        assertTrue(Rules.isValidPieceNumber("12AB34567"));
        assertTrue(Rules.isValidPieceNumber("880692310285"));
        assertFalse(Rules.isValidPieceNumber("X1"));
    }

    @Test
    void identityValidation() {
        final var today = LocalDate.of(2026, 10, 29);
        assertTrue(new Validation().identity("holder", MARIE, true, today).isEmpty());
        final var errors = new Validation().identity("holder",
                new Identity("Mme", " ", "", "2030-01-01", "", "", PieceType.CNI, "X1", "12", "x"), true, today).errors();
        // Le département de naissance (vide ici) est facultatif.
        assertEquals(List.of("holder.nom", "holder.prenom", "holder.dateNaissance", "holder.pieceNumero",
                "holder.mobileContact", "holder.email"), List.copyOf(errors.keySet()));
        assertEquals("La date de naissance doit être dans le passé.", errors.get("holder.dateNaissance"));
    }

    @Test
    void scoringForTheCatalogue() {
        assertEquals(com.orderfirst.api.model.Scoring.GREEN, Rules.scoring(com.orderfirst.api.model.Score.vert));
        assertEquals(com.orderfirst.api.model.Scoring.ORANGE, Rules.scoring(com.orderfirst.api.model.Score.orange));
        assertEquals(com.orderfirst.api.model.Scoring.RED, Rules.scoring(com.orderfirst.api.model.Score.rouge));
        assertEquals(null, Rules.scoring(null));
    }
}
