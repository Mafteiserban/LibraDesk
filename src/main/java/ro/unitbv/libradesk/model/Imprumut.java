package ro.unitbv.libradesk.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Relatia dintre un Cititor si o Publicatie. Data scadentei se calculeaza automat
 * din termenul maxim al publicatiei (polimorfism: 21 zile Carte, 7 zile Revista).
 */
public class Imprumut {

    private int id;
    private final Cititor cititor;
    private final Publicatie publicatie;
    private final LocalDate dataImprumut;
    private final LocalDate dataScadenta;
    private boolean restituit;

    /** Imprumut nou, inregistrat la data indicata. */
    public Imprumut(Cititor cititor, Publicatie publicatie, LocalDate dataImprumut) {
        this(0, cititor, publicatie, dataImprumut,
                dataImprumut.plusDays(publicatie.getTermenMaximZile()), false);
    }

    /** Constructor folosit la reconstituirea din baza de date. */
    public Imprumut(int id, Cititor cititor, Publicatie publicatie,
                    LocalDate dataImprumut, LocalDate dataScadenta, boolean restituit) {
        this.id = id;
        this.cititor = Objects.requireNonNull(cititor, "Cititorul este obligatoriu.");
        this.publicatie = Objects.requireNonNull(publicatie, "Publicația este obligatorie.");
        this.dataImprumut = Objects.requireNonNull(dataImprumut, "Data împrumutului este obligatorie.");
        this.dataScadenta = Objects.requireNonNull(dataScadenta, "Data scadenței este obligatorie.");
        this.restituit = restituit;
    }

    public boolean esteActiv() {
        return !restituit;
    }

    /** Un imprumut este intarziat daca nu a fost restituit si scadenta este inainte de data data. */
    public boolean esteIntarziat(LocalDate laData) {
        return !restituit && dataScadenta.isBefore(laData);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Cititor getCititor() {
        return cititor;
    }

    public Publicatie getPublicatie() {
        return publicatie;
    }

    public LocalDate getDataImprumut() {
        return dataImprumut;
    }

    public LocalDate getDataScadenta() {
        return dataScadenta;
    }

    public boolean isRestituit() {
        return restituit;
    }

    public void setRestituit(boolean restituit) {
        this.restituit = restituit;
    }

    @Override
    public String toString() {
        return publicatie.getTitlu() + " → " + cititor.numeComplet() + " (scadent " + dataScadenta + ")";
    }
}
