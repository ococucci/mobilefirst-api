package com.orderfirst.api.stub;

import com.orderfirst.api.model.Country;
import com.orderfirst.api.model.Address;
import com.orderfirst.api.model.AddressSuggestion;
import com.orderfirst.api.model.Company;
import com.orderfirst.api.model.Customer;
import com.orderfirst.api.model.CustomerType;
import com.orderfirst.api.model.FamilyId;
import com.orderfirst.api.model.Identity;
import com.orderfirst.api.model.Line;
import com.orderfirst.api.model.Offer;
import com.orderfirst.api.model.OfferLevel;
import com.orderfirst.api.model.OfferOption;
import com.orderfirst.api.model.OptionParameter;
import com.orderfirst.api.model.OpenMl;
import com.orderfirst.api.model.PieceType;
import com.orderfirst.api.model.Promo;
import com.orderfirst.api.model.Score;
import com.orderfirst.api.model.SimType;
import com.orderfirst.api.model.Terminal;
import com.orderfirst.api.model.TerminalColor;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Jeu de démonstration, identique à celui du front (api/mock-data.ts). Montants et libellés d'exemple. */
final class StubData {
    private StubData() {
    }

    static List<Customer> customers() {
        return List.of(
                new Customer("CL-000101", CustomerType.GP,
                        new Identity("Mme", "Dupont", "Marie", "1988-03-14", "971 · Guadeloupe", "FR",
                                PieceType.CNI, "12AB34567", "0690123456", "marie.dupont@exemple.fr"),
                        null,
                        new Address("12", "rue des Flamboyants", "97100", "Basse-Terre", "GUADELOUPE", "Résidence Les Palmiers, bât. B"),
                        Score.vert,
                        List.of(
                                new Line("0690123456", "bl-60", "Forfait bloqué 60 Go", 22.99, false, SimType.physique, List.of("europe", "multisim"), "2199201", "8933010000000000100"),
                                new Line("0690550123", "nb-100", "Forfait 100 Go", 24.99, false, SimType.esim, List.of(), "2199202", "8933010000000000118"),
                                new Line("0690550124", "pp-classique", "Card prépayée", null, true, SimType.physique, List.of(), "2199203", "8933010000000000126"),
                                new Line("0690550125", "nb-10", "Forfait 10 Go", 9.99, false, SimType.physique, List.of(), "2199204", "8933010000000000134"))),
                new Customer("CL-000102", CustomerType.GP,
                        new Identity("M.", "Martin", "Jean", "1975-07-02", "972 · Martinique", "FR",
                                PieceType.PASSEPORT, "19FR55120", "0696778899", "jean.martin@exemple.fr"),
                        null,
                        new Address("4", "avenue des Caraïbes", "97200", "Fort-de-France", "MARTINIQUE", ""),
                        Score.orange,
                        List.of(new Line("0696778899", "pp-classique", "Card prépayée", null, true, SimType.physique, List.of(), "2199205", "8933010000000000142"))),
                new Customer("CL-000103", CustomerType.GP,
                        new Identity("M.", "Bernard", "Luc", "1990-11-21", "973 · Guyane", "",
                                PieceType.CNI, "88CD12345", "0694999000", "luc.bernard@exemple.fr"),
                        null,
                        new Address("8", "rue Lallouette", "97300", "Cayenne", "GUYANE FRANCAISE", ""),
                        Score.rouge,
                        List.of(new Line("0694999000", "nb-10", "Forfait 10 Go", 9.99, false, SimType.physique, List.of(), "2199206", "8933010000000000159"))),
                new Customer("CL-000201", CustomerType.PRO,
                        new Identity("Mme", "Lebon", "Sophie", "1982-05-09", "971 · Guadeloupe", "FR",
                                PieceType.CNI, "45GH78901", "0690400500", "contact@boulangerie-des-iles.fr"),
                        new Company("Boulangerie des Îles", "812345678", "81234567800015"),
                        new Address("25", "boulevard Légitimus", "97110", "Pointe-à-Pitre", "GUADELOUPE", ""),
                        Score.vert,
                        List.of(
                                new Line("0690400500", "nb-200", "Forfait 200 Go 5G", 34.99, false, SimType.physique, List.of("international"), "2199207", "8933010000000000167"),
                                new Line("0690400501", "nb-10", "Forfait 10 Go", 9.99, false, SimType.esim, List.of(), "2199208", "8933010000000000175"),
                                // Multi-SIM active avec 2 cartes (paramètre renseigné sur la ligne).
                                lineWithParameters(new Line("0690400503", "nb-100", "Forfait 100 Go", 24.99, false, SimType.physique,
                                        List.of("multisim", "securite"), "2199210", "8933010000000000191"),
                                        Map.of("multisim", Map.of("FUOP_NbCartes", "VF_2"))),
                                // Appels internationaux actifs, pays favori renseigné sur la ligne (paramètre en saisie libre).
                                lineWithParameters(new Line("0690400504", "nb-100", "Forfait 100 Go", 24.99, false, SimType.physique,
                                        List.of("international"), "2199211", "8933010000000000209"),
                                        Map.of("international", Map.of("FUOP_PaysFavori", "HAITI"))),
                                // Ancienne offre retirée du catalogue ; la ligne porte aussi des services techniques.
                                new Line("0690400502", LEGACY_OFFER, "Forfait Pro 50 Go (ancienne offre)", 27.99, false, SimType.physique,
                                        List.of("tv-gratuite", "multisim", "service-voix", "messagerie-vocale", "engagement-initial"), "2199209", "8933010000000000183"))));
    }

    /** Valeurs possibles dans l'ordre donné (identifiant, libellé, identifiant, libellé…). */
    private static Map<String, String> ordered(final String... idsAndLabels) {
        final var values = new java.util.LinkedHashMap<String, String>();
        for (int i = 0; i < idsAndLabels.length; i += 2) {
            values.put(idsAndLabels[i], idsAndLabels[i + 1]);
        }
        return values;
    }

    private static Line lineWithParameters(final Line line, final Map<String, Map<String, String>> parameters) {
        line.setOptionParameters(parameters);
        return line;
    }

    /** Lignes ayant une commande en cours (information portée par api-order). */
    static final List<String> PENDING_ORDER_LINES = List.of("0690550125");

    /** Résultat du re-scoring Préventel pour les clients en base (ligne Card qui change de forfait). */
    static final Map<String, Score> RESCORE = Map.of("CL-000101", Score.vert, "CL-000102", Score.orange);

    /**
     * Options incompatibles. Chaque incompatibilité n'est déclarée que d'un côté, comme le catalogue peut le faire :
     * elle s'applique quand même dans les deux sens.
     */
    private static final Map<String, List<String>> INCOMPATIBLE = Map.of(
            "europe-plus", List.of("europe"),
            "montre", List.of("multisim"));

    private static OfferOption option(final String id, final double price) {
        final var label = switch (id) {
            case "europe" -> "Option Europe 10 Go";
            case "europe-plus" -> "Option Europe 25 Go";
            case "multisim" -> "Multi-SIM";
            case "montre" -> "eSIM montre connectée";
            case "securite" -> "Sécurité mobile";
            case "international" -> "Appels internationaux";
            case "tv-gratuite" -> "TV Everywhere";
            default -> id;
        };
        final var option = new OfferOption(id, label, price, false, INCOMPATIBLE.getOrDefault(id, List.of()));
        option.setBscsId(OPTION_BSCS_IDS.get(id));
        option.setParameters(PARAMETERS.getOrDefault(id, List.of()));
        return option;
    }

    private static OfferOption included(final String id) {
        final var o = option(id, 0);
        final var option = new OfferOption(o.getId(), o.getLabel(), 0, true, o.getIncompatibleOptions());
        option.setBscsId(o.getBscsId());
        return option;
    }

    /**
     * Paramètres des options : nombre de cartes de la Multi-SIM (liste, 1 carte par défaut) et numéro de série de la
     * montre (saisie libre, à renseigner), pays favori des appels internationaux (saisie libre, FRANCE par défaut).
     */
    private static final Map<String, List<OptionParameter>> PARAMETERS = Map.of(
            "multisim", List.of(new OptionParameter("FUOP_NbCartes", "Nombre de cartes SIM", "VF_1",
                    ordered("VF_1", "1 carte", "VF_2", "2 cartes"))),
            "montre", List.of(new OptionParameter("FUOP_SerieMontre", "N° de série de la montre", null, Map.of())),
            "international", List.of(new OptionParameter("FUOP_PaysFavori", "Pays favori", "FRANCE", Map.of())));

    /** Identifiants BSCS des offres et des options (bouchon). */
    private static final Map<String, String> OFFER_BSCS_IDS = Map.of(
            "bl-20", "1090", "bl-60", "1092", "bl-120", "1094", "nb-10", "1098", "nb-100", "1104",
            "nb-200", "1112", "ie-4g", "1134", "home-5g", "1140", "pp-classique", "1010");
    private static final Map<String, String> OPTION_BSCS_IDS = Map.of(
            "europe", "301", "europe-plus", "302", "multisim", "303", "montre", "304", "securite", "305", "international", "306",
            "tv-gratuite", "307");

    /** Ancienne offre, retirée du catalogue mais encore portée par des lignes. */
    static final String LEGACY_OFFER = "pro-50-ancien";

    /**
     * Options proposées par eligibleOptions pour les anciennes offres (absentes du catalogue). Les services techniques
     * de la ligne (service-voix, messagerie-vocale, engagement-initial) n'y figurent pas.
     */
    static final Map<String, List<OfferOption>> LEGACY_OPTIONS = Map.of(LEGACY_OFFER, List.of(
            included("europe"), option("tv-gratuite", 0), option("multisim", 4), option("securite", 2)));

    /** Remise Open ML décrite comme une promo : code et libellé. */
    private static OpenMl openMl(final int monthlyDiscount) {
        return OpenMl.of("OPENML_" + monthlyDiscount + "E", "Open ML −" + monthlyDiscount + " €/mois", monthlyDiscount,
                monthlyDiscount == 5 ? "2305" : "2310");
    }

    private static Offer offer(final String id, final FamilyId family, final OfferLevel level, final String label, final String detail,
                               final double price, final OpenMl openMl, final OfferOption... options) {
        final var offer = new Offer(id, family, level, label, detail, price, openMl, List.of(options), null);
        offer.setBscsId(OFFER_BSCS_IDS.get(id));
        return offer;
    }

    /** Offres Castor et options proposées avec chacune (prix propres à l'offre, options incluses). */
    static final List<Offer> OFFERS = List.of(
            offer("bl-20", FamilyId.bloque, OfferLevel.nonsub, "Forfait bloqué 20 Go", "Appels 2 h, SMS illimités", 15.99, openMl(5),
                    option("europe", 5), option("multisim", 3), option("securite", 2)),
            offer("bl-60", FamilyId.bloque, OfferLevel.silver, "Forfait bloqué 60 Go", "Appels et SMS illimités", 22.99, openMl(10),
                    option("europe", 5), option("europe-plus", 9), option("multisim", 3), option("montre", 5), option("securite", 2)),
            offer("bl-120", FamilyId.bloque, OfferLevel.gold, "Forfait bloqué 120 Go", "Appels et SMS illimités, 5G", 29.99, openMl(10),
                    included("europe"), option("europe-plus", 7), option("multisim", 3), option("montre", 5), option("international", 10)),
            offer("nb-10", FamilyId.nonBloque, OfferLevel.nonsub, "Forfait 10 Go", "Appels et SMS illimités", 9.99, openMl(5),
                    option("europe", 5), option("securite", 2)),
            offer("nb-100", FamilyId.nonBloque, OfferLevel.elite, "Forfait 100 Go", "Appels et SMS illimités, 5G", 24.99, openMl(10),
                    option("europe", 5), option("europe-plus", 9), option("multisim", 3), option("montre", 5), option("securite", 2),
                    option("international", 10)),
            offer("nb-200", FamilyId.nonBloque, OfferLevel.platine, "Forfait 200 Go 5G", "Appels illimités, 35 Go en Europe", 34.99, openMl(10),
                    included("europe"), option("multisim", 3), option("securite", 2), option("international", 8)),
            offer("ie-4g", FamilyId.internet, OfferLevel.nonsub, "Internet Everywhere 4G", "100 Go, routeur nomade", 19.99, openMl(5),
                    option("securite", 2)),
            offer("home-5g", FamilyId.internet, OfferLevel.silver, "4G/5G Home", "Internet illimité à domicile", 34.99, openMl(10)),
            offer("pp-classique", FamilyId.prepaye, OfferLevel.card, "Carte Prépayée", "Sans engagement, rechargeable", 10, OpenMl.none()));

    private static final Promo PROMO_10E_6M = new Promo("promo-10e-6m", "2201", "−10 € / 6 mois", 10, 6);
    private static final Promo PROMO_5E_12M = new Promo("promo-5e-12m", "2205", "−5 € / 12 mois", 5, 12);
    private static final Promo PROMO_20E_3M = new Promo("promo-20e-3m", "2210", "−20 € / 3 mois", 20, 3);

    /** Remises api-promo advice proposées avec chaque offre, dans l'ordre du service (la première par défaut). */
    static final Map<String, List<Promo>> PROMOS = Map.of(
            "bl-60", List.of(PROMO_10E_6M, PROMO_5E_12M),
            "bl-120", List.of(PROMO_10E_6M),
            "nb-100", List.of(PROMO_10E_6M, PROMO_20E_3M, PROMO_5E_12M),
            "home-5g", List.of(PROMO_5E_12M));

    /** Pays du référentiel (identifiant ISO 3166-1 alpha-2, libellé). */
    static final List<Country> COUNTRIES = List.of(
            new Country("FR", "France"), new Country("DZ", "Algérie"), new Country("DE", "Allemagne"),
            new Country("AG", "Antigua-et-Barbuda"), new Country("AR", "Argentine"), new Country("BS", "Bahamas"),
            new Country("BB", "Barbade"), new Country("BE", "Belgique"), new Country("BJ", "Bénin"),
            new Country("BR", "Brésil"), new Country("CM", "Cameroun"), new Country("CA", "Canada"),
            new Country("CN", "Chine"), new Country("CO", "Colombie"), new Country("CG", "Congo"),
            new Country("CD", "Congo (Rép. dém.)"), new Country("CI", "Côte d'Ivoire"), new Country("CU", "Cuba"),
            new Country("DM", "Dominique"), new Country("EG", "Égypte"), new Country("ES", "Espagne"),
            new Country("US", "États-Unis"), new Country("GA", "Gabon"), new Country("GB", "Royaume-Uni"),
            new Country("GD", "Grenade"), new Country("GN", "Guinée"), new Country("GY", "Guyana"),
            new Country("HT", "Haïti"), new Country("IN", "Inde"), new Country("IT", "Italie"),
            new Country("JM", "Jamaïque"), new Country("LB", "Liban"), new Country("LU", "Luxembourg"),
            new Country("MG", "Madagascar"), new Country("ML", "Mali"), new Country("MA", "Maroc"),
            new Country("MU", "Maurice"), new Country("MX", "Mexique"), new Country("NL", "Pays-Bas"),
            new Country("PE", "Pérou"), new Country("PL", "Pologne"), new Country("PT", "Portugal"),
            new Country("DO", "République dominicaine"), new Country("RO", "Roumanie"), new Country("KN", "Saint-Christophe-et-Niévès"),
            new Country("LC", "Sainte-Lucie"), new Country("VC", "Saint-Vincent-et-les-Grenadines"), new Country("SN", "Sénégal"),
            new Country("CH", "Suisse"), new Country("SR", "Suriname"), new Country("SY", "Syrie"),
            new Country("TT", "Trinité-et-Tobago"), new Country("TN", "Tunisie"), new Country("TR", "Turquie"),
            new Country("UA", "Ukraine"), new Country("VE", "Venezuela"), new Country("VN", "Viêt Nam"));

    /** Sponsors Open ML reconnus par api RHOC (N° de mobile ou ND -> nom, prénom). */
    static final Map<String, List<String>> SPONSORS = Map.of(
            "0690654321", List.of("MARTIN", "JULIEN"),
            "0696112233", List.of("LOUISON", "CHANTAL"),
            "0590240254", List.of("ROSEMOND", "PATRICE"));

    static final List<String> AVAILABLE_NUMBERS = List.of("0690123480", "0690123481", "0690123482", "0690123499", "0691245566");

    /** Absence de tarif pour un niveau : le terminal n'est pas proposé avec les offres de cette gamme. */
    private static final double NONE = Double.NaN;

    /** Prix d'un terminal pour chaque niveau d'offre, dans l'ordre : nonsub, card, silver, gold, elite, platine. */
    private static Map<OfferLevel, Double> prices(final double... byLevel) {
        final var levels = OfferLevel.values();
        final var prices = new EnumMap<OfferLevel, Double>(OfferLevel.class);
        for (int i = 0; i < levels.length; i++) {
            if (!Double.isNaN(byLevel[i])) {
                prices.put(levels[i], byLevel[i]);
            }
        }
        return Collections.unmodifiableMap(prices);
    }

    private static Terminal terminal(final String id, final String brand, final String model, final Map<OfferLevel, Double> prices,
                                     final List<String> colors) {
        return new Terminal(id, brand, model, prices, colors.stream().map(c -> new TerminalColor(id + "-" + c, c)).toList());
    }

    private static final List<String> APPLE_COLORS = List.of("blanc", "bleu", "noir", "rose", "vert");

    /** Terminaux (enabler si-financier) : prix selon le niveau de l'offre et couleurs proposées. */
    static final List<Terminal> TERMINALS = List.of(
            terminal("again-a1", "AGAIN", "Again A1 4G", prices(49, 49, 29, 9, 5, 1), List.of("noir")),
            terminal("alcatel-1b", "ALCATEL", "Alcatel 1B 32Go", prices(79, 79, 59, 29, 19, 9), List.of("bleu", "noir")),
            terminal("alcatel-3l", "ALCATEL", "Alcatel 3L 64Go", prices(129, 129, 99, 59, 44, 29), List.of("noir")),
            terminal("ip15-128", "APPLE", "iPhone 15 128Go", prices(769, 769, 649, 529, 464, 399), APPLE_COLORS),
            terminal("ip15-256", "APPLE", "iPhone 15 256Go", prices(899, 899, 779, 659, 594, 529), APPLE_COLORS),
            terminal("ip15plus-256", "APPLE", "iPhone 15 PLUS 256Go", prices(999, 999, 879, 759, 694, 629), APPLE_COLORS),
            terminal("ip15pro-128", "APPLE", "iPhone 15 PRO 128Go", prices(NONE, NONE, NONE, 869, 804, 739), List.of("blanc", "bleu", "noir")),
            terminal("ip15pro-256", "APPLE", "iPhone 15 PRO 256Go", prices(NONE, NONE, NONE, 999, 934, 869), List.of("blanc", "bleu", "noir")),
            terminal("ip15promax-256", "APPLE", "iPhone 15 PRO MAX 256Go", prices(NONE, NONE, NONE, 1119, 1054, 989), List.of("blanc", "bleu", "noir")),
            terminal("ip15promax-512", "APPLE", "iPhone 15 PRO MAX 512Go", prices(NONE, NONE, NONE, 1369, 1304, 1239), List.of("blanc", "bleu", "noir")),
            terminal("ip16-128", "APPLE", "iPhone 16 5G 128Go", prices(969, 969, 829, 689, 619, 549), APPLE_COLORS),
            terminal("ip16-256", "APPLE", "iPhone 16 5G 256Go", prices(1099, 1099, 959, 819, 749, 679), APPLE_COLORS),
            terminal("ip16plus-128", "APPLE", "iPhone 16 PLUS 5G 128Go", prices(1119, 1119, 979, 839, 769, 699), APPLE_COLORS),
            terminal("ip16plus-256", "APPLE", "iPhone 16 PLUS 5G 256Go", prices(1249, 1249, 1109, 969, 899, 829), APPLE_COLORS),
            terminal("bb-key2", "BLACK BERRY", "BlackBerry KEY2 64Go", prices(349, 349, 299, 249, 224, 199), List.of("noir")),
            terminal("cadaoz-c3", "CADAOZ", "Cadaoz C3 4G", prices(59, 59, 39, 19, 10, 1), List.of("blanc", "noir")),
            terminal("sam-a15", "SAMSUNG", "Galaxy A15 128Go", prices(149, 149, 99, 49, 25, 1), List.of("blanc", "bleu", "noir")),
            terminal("sam-s24", "SAMSUNG", "Galaxy S24 5G 256Go", prices(NONE, NONE, 749, 599, 524, 449), List.of("bleu", "noir", "vert")),
            terminal("xiaomi-rn13", "XIAOMI", "Redmi Note 13 128Go", prices(199, 199, 149, 99, 74, 49), List.of("bleu", "noir", "vert")));

    /** ICCID en stock boutique (enabler si-financier). */
    static final List<String> ICCID_STOCK = List.of(
            "8933010000000000001", "8933010000000000019", "8933010000000000027",
            "8933010000000000035", "8933010000000000043");

    static final List<AddressSuggestion> ADDRESSES = List.of(
            new AddressSuggestion("12", "rue des Flamboyants", "97100", "Basse-Terre"),
            new AddressSuggestion("25", "boulevard Légitimus", "97110", "Pointe-à-Pitre"),
            new AddressSuggestion("3", "rue Frébault", "97110", "Pointe-à-Pitre"),
            new AddressSuggestion("14", "rue Schoelcher", "97100", "Basse-Terre"),
            new AddressSuggestion("4", "avenue des Caraïbes", "97200", "Fort-de-France"),
            new AddressSuggestion("8", "rue Lallouette", "97300", "Cayenne"),
            new AddressSuggestion("1", "place de la Victoire", "97110", "Pointe-à-Pitre"),
            new AddressSuggestion("17", "route de Gosier", "97190", "Le Gosier"));
}
