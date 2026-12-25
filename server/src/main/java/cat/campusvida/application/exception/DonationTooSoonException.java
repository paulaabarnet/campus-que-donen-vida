package cat.campusvida.application.exception;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class DonationTooSoonException extends RuntimeException {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public DonationTooSoonException(LocalDate lastDonation, LocalDate nextAllowed) {
        super("Entre donació i donació han de passar almenys 2 mesos. La darrera és del "
                + FORMAT.format(lastDonation) + "; podràs tornar a donar a partir del " + FORMAT.format(nextAllowed) + ".");
    }
}
