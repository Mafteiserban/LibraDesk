package ro.unitbv.libradesk.model;

/**
 * Exceptie verificata aruncata la incercarea de a imprumuta o publicatie care nu este DISPONIBIL.
 */
public class ExemplarIndisponibilException extends Exception {

    private final transient Publicatie publicatie;

    public ExemplarIndisponibilException(Publicatie publicatie) {
        super("Publicația \"" + publicatie.getTitlu() + "\" (" + publicatie.getCodCota()
                + ") nu poate fi împrumutată: status " + publicatie.getStatus().getEticheta() + ".");
        this.publicatie = publicatie;
    }

    public Publicatie getPublicatie() {
        return publicatie;
    }
}
