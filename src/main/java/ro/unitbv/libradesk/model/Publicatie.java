package ro.unitbv.libradesk.model;

import java.time.Year;
import java.util.Objects;

/**
 * Clasa de baza a ierarhiei de publicatii. Fiind sealed, singurele subclase permise
 * sunt Carte si Revista, ceea ce permite switch-uri exhaustive cu pattern matching.
 */
public abstract sealed class Publicatie permits Carte, Revista {

    private int id;                 // 0 pana la salvarea in baza de date
    private final String codCota;   // unic in catalog
    private String titlu;
    private int anAparitie;
    private StatusExemplar status;

    protected Publicatie(int id, String codCota, String titlu, int anAparitie, StatusExemplar status) {
        if (codCota == null || codCota.isBlank()) {
            throw new IllegalArgumentException("Codul de cotă este obligatoriu.");
        }
        this.id = id;
        this.codCota = codCota.strip();
        setTitlu(titlu);
        setAnAparitie(anAparitie);
        this.status = Objects.requireNonNullElse(status, StatusExemplar.DISPONIBIL);
    }

    /** Numarul maxim de zile pentru care publicatia poate fi imprumutata. */
    public abstract int getTermenMaximZile();

    /** Atributele specifice subclasei, formatate pentru afisare (autor / editie). */
    public abstract String getDetaliiSpecifice();

    /** Valoarea coloanei discriminator tip_publicatie din baza de date. */
    public final String getTipPublicatie() {
        return switch (this) {
            case Carte c -> "CARTE";
            case Revista r -> "REVISTA";
        };
    }

    public boolean esteDisponibila() {
        return status == StatusExemplar.DISPONIBIL;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getCodCota() {
        return codCota;
    }

    public String getTitlu() {
        return titlu;
    }

    public void setTitlu(String titlu) {
        if (titlu == null || titlu.isBlank()) {
            throw new IllegalArgumentException("Titlul este obligatoriu.");
        }
        this.titlu = titlu.strip();
    }

    public int getAnAparitie() {
        return anAparitie;
    }

    public void setAnAparitie(int anAparitie) {
        int anMaxim = Year.now().getValue() + 1;
        if (anAparitie < 1450 || anAparitie > anMaxim) {
            throw new IllegalArgumentException("Anul apariției trebuie să fie între 1450 și " + anMaxim + ".");
        }
        this.anAparitie = anAparitie;
    }

    public StatusExemplar getStatus() {
        return status;
    }

    public void setStatus(StatusExemplar status) {
        this.status = Objects.requireNonNull(status, "Statusul nu poate fi null.");
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Publicatie p && codCota.equals(p.codCota));
    }

    @Override
    public int hashCode() {
        return codCota.hashCode();
    }

    @Override
    public String toString() {
        return codCota + " - " + titlu + " (" + anAparitie + ")";
    }
}
