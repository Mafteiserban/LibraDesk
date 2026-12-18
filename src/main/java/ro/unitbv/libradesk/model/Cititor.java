package ro.unitbv.libradesk.model;

/**
 * Cititor inregistrat la biblioteca. Record imutabil; compact constructor-ul valideaza datele.
 */
public record Cititor(int id, String marcaStudent, String numeComplet, String email) {

    public Cititor {
        if (marcaStudent == null || marcaStudent.isBlank()) {
            throw new IllegalArgumentException("Marca studentului este obligatorie.");
        }
        if (numeComplet == null || numeComplet.isBlank()) {
            throw new IllegalArgumentException("Numele complet al cititorului este obligatoriu.");
        }
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("Adresa de e-mail trebuie să conțină caracterul '@'.");
        }
        marcaStudent = marcaStudent.strip();
        numeComplet = numeComplet.strip();
        email = email.strip();
    }

    /** Constructor pentru un cititor nou, inca nesalvat (id = 0). */
    public Cititor(String marcaStudent, String numeComplet, String email) {
        this(0, marcaStudent, numeComplet, email);
    }

    /** Copie a cititorului cu id-ul generat de baza de date. */
    public Cititor cuId(int idNou) {
        return new Cititor(idNou, marcaStudent, numeComplet, email);
    }

    /** Textul afisat in JComboBox<Cititor>. */
    @Override
    public String toString() {
        return numeComplet + " (" + marcaStudent + ")";
    }
}
