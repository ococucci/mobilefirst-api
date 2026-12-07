package com.orderfirst.api.stub;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.orderfirst.api.domain.Rules;
import com.orderfirst.api.model.DonorOperator;
import com.orderfirst.api.model.PortabilityEligibility;
import com.orderfirst.api.model.PortabilityEligibility.Reason;
import com.orderfirst.api.port.PnmPort;

/**
 * Bouchon de l'API PNM. Le RIO commence par le code de l'opérateur actuel du numéro : il doit être celui de
 * l'opérateur donneur choisi. Les numéros de {@link #NOT_PORTABLE} ne sont pas portables.
 */
@Stub
class PnmStub implements PnmPort {
    /** Codes opérateur du bouchon (les vrais viennent de PNM). */
    static final List<DonorOperator> OPERATORS = List.of(
            new DonorOperator("02", "SFR Caraïbe"), new DonorOperator("03", "Free Caraïbe"), new DonorOperator("04", "Dauphin Telecom"),
            new DonorOperator("05", "UTS Caraïbe"), new DonorOperator("06", "Digicel"));
    /** Numéros inconnus chez l'opérateur donneur. */
    static final Set<String> NOT_PORTABLE = Set.of("0690000666");
    /** Délai de portage : la date de bascule est au plus tôt le 2e jour ouvré suivant, au plus tard à 60 jours. */
    private static final int OFFSET = 2;
    private static final int DAYS = 60;

    private final Clock clock;

    PnmStub(final Clock clock) {
        this.clock = clock;
    }

    @Override
    public List<DonorOperator> operators() {
        return OPERATORS;
    }

    @Override
    public PortabilityEligibility eligibilityIn(final String msisdn, final String rio, final String operatorId, final String postalCode) {
        final var reasons = new ArrayList<Reason>();
        final var compactRio = Rules.compact(rio);
        if (compactRio.length() >= 2 && !compactRio.substring(0, 2).equals(operatorId)) {
            reasons.add(new Reason("RIO_OPD", "Le RIO ne correspond pas à l'opérateur donneur."));
        }
        if (compactRio.length() >= 3 && compactRio.charAt(2) != 'P') {
            reasons.add(new Reason("RIO_TYPE_CLIENT", "Le RIO est celui d'une ligne entreprise."));
        }
        if (NOT_PORTABLE.contains(Rules.digits(msisdn))) {
            reasons.add(new Reason("MSISDN_INCONNU", "Le numéro est inconnu chez l'opérateur donneur."));
        }
        return new PortabilityEligibility(reasons.isEmpty(), reasons);
    }

    @Override
    public List<LocalDate> businessDays() {
        final var today = LocalDate.now(clock);
        final var days = new ArrayList<LocalDate>();
        var skipped = 0;
        for (var d = today.plusDays(1); !d.isAfter(today.plusDays(DAYS)); d = d.plusDays(1)) {
            if (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            if (skipped++ >= OFFSET - 1) {
                days.add(d);
            }
        }
        return days;
    }
}
