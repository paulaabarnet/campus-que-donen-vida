package cat.campusvida.application.outputDTO;

/** Public catalogue entry for a donation point. Deliberately has no secret or code field. */
public record DonationPointInformation(Long id, String nom, String tipus, String adreca, String horari) {
}
