package ro.unitbv.libradesk.model;

public final class Revista extends Publicatie {

    public static final int TERMEN_MAXIM_ZILE = 7;

    private int numarEditie;
    private String periodicitate;

    public Revista(String codCota, String titlu, int anAparitie, int numarEditie, String periodicitate) {
        this(0, codCota, titlu, anAparitie, StatusExemplar.DISPONIBIL, numarEditie, periodicitate);
    }

    public Revista(int id, String codCota, String titlu, int anAparitie, StatusExemplar status,
                   int numarEditie, String periodicitate) {
        super(id, codCota, titlu, anAparitie, status);
        setNumarEditie(numarEditie);
        setPeriodicitate(periodicitate);
    }

    @Override
    public int getTermenMaximZile() {
        return TERMEN_MAXIM_ZILE;
    }

    @Override
    public String getDetaliiSpecifice() {
        return "Ediția nr. " + numarEditie + " | " + periodicitate;
    }

    public int getNumarEditie() {
        return numarEditie;
    }

    public void setNumarEditie(int numarEditie) {
        if (numarEditie <= 0) {
            throw new IllegalArgumentException("Numărul ediției trebuie să fie pozitiv.");
        }
        this.numarEditie = numarEditie;
    }

    public String getPeriodicitate() {
        return periodicitate;
    }

    public void setPeriodicitate(String periodicitate) {
        if (periodicitate == null || periodicitate.isBlank()) {
            throw new IllegalArgumentException("Periodicitatea revistei este obligatorie.");
        }
        this.periodicitate = periodicitate.strip();
    }
}
