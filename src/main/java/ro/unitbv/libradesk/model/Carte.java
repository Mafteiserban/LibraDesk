package ro.unitbv.libradesk.model;

public final class Carte extends Publicatie {

    public static final int TERMEN_MAXIM_ZILE = 21;

    private String autor;
    private String genLiterar;

    public Carte(String codCota, String titlu, int anAparitie, String autor, String genLiterar) {
        this(0, codCota, titlu, anAparitie, StatusExemplar.DISPONIBIL, autor, genLiterar);
    }

    public Carte(int id, String codCota, String titlu, int anAparitie, StatusExemplar status,
                 String autor, String genLiterar) {
        super(id, codCota, titlu, anAparitie, status);
        setAutor(autor);
        setGenLiterar(genLiterar);
    }

    @Override
    public int getTermenMaximZile() {
        return TERMEN_MAXIM_ZILE;
    }

    @Override
    public String getDetaliiSpecifice() {
        return autor + " | " + genLiterar;
    }

    public String getAutor() {
        return autor;
    }

    public void setAutor(String autor) {
        if (autor == null || autor.isBlank()) {
            throw new IllegalArgumentException("Autorul cărții este obligatoriu.");
        }
        this.autor = autor.strip();
    }

    public String getGenLiterar() {
        return genLiterar;
    }

    public void setGenLiterar(String genLiterar) {
        if (genLiterar == null || genLiterar.isBlank()) {
            throw new IllegalArgumentException("Genul literar este obligatoriu.");
        }
        this.genLiterar = genLiterar.strip();
    }
}
