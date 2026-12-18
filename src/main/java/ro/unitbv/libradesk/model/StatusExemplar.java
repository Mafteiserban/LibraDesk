package ro.unitbv.libradesk.model;

/**
 * Starea fizica / de circulatie a unui exemplar din catalog.
 */
public enum StatusExemplar {
    DISPONIBIL("Disponibil"),
    IMPRUMUTAT("Împrumutat"),
    DETERIORAT("Deteriorat");

    private final String eticheta;

    StatusExemplar(String eticheta) {
        this.eticheta = eticheta;
    }

    public String getEticheta() {
        return eticheta;
    }

    @Override
    public String toString() {
        return eticheta;
    }
}
