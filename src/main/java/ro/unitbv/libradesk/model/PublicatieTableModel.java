package ro.unitbv.libradesk.model;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/**
 * Modelul JTable-ului principal. View-ul nu modifica direct lista; dupa fiecare operatie
 * ii transmite lista calculata de BibliotecaManager, iar modelul notifica tabelul.
 */
public class PublicatieTableModel extends AbstractTableModel {

    private final String[] coloane = {"Cod Cotă", "Tip", "Titlu", "An", "Detalii Specifice", "Status"};
    private final List<Publicatie> randuri = new ArrayList<>();

    @Override
    public int getRowCount() {
        return randuri.size();
    }

    @Override
    public int getColumnCount() {
        return coloane.length;
    }

    @Override
    public String getColumnName(int column) {
        return coloane[column];
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        return columnIndex == 3 ? Integer.class : String.class;
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Publicatie p = randuri.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> p.getCodCota();
            case 1 -> switch (p) {
                case Carte c -> "Carte";
                case Revista r -> "Revistă";
            };
            case 2 -> p.getTitlu();
            case 3 -> p.getAnAparitie();
            case 4 -> p.getDetaliiSpecifice();   // polimorfism
            case 5 -> p.getStatus().getEticheta();
            default -> "";
        };
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return false;
    }

    /** Inlocuieste continutul tabelului (dupa adaugare, imprumut, retur sau filtrare). */
    public void setPublicatii(List<Publicatie> publicatiiNoi) {
        randuri.clear();
        randuri.addAll(publicatiiNoi);
        fireTableDataChanged();
    }

    public Publicatie getPublicatieLa(int rowIndex) {
        return randuri.get(rowIndex);
    }
}
