package ro.unitbv.libradesk.view;

import ro.unitbv.libradesk.model.BibliotecaManager;
import ro.unitbv.libradesk.model.BibliotecaManager.FiltruCatalog;
import ro.unitbv.libradesk.model.BibliotecaManager.RaportImport;
import ro.unitbv.libradesk.model.Cititor;
import ro.unitbv.libradesk.model.ExemplarIndisponibilException;
import ro.unitbv.libradesk.model.Imprumut;
import ro.unitbv.libradesk.model.Publicatie;
import ro.unitbv.libradesk.model.PublicatieTableModel;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Fereastra principala LibraDesk. Contine doar componente grafice si listeners:
 * fiecare actiune este delegata catre BibliotecaManager, iar tabelul se actualizeaza
 * prin PublicatieTableModel. Nu exista SQL si nici filtrari de date in aceasta clasa.
 */
public class LibraDeskFrame extends JFrame {

    /** Actiune din UI care poate arunca exceptii de domeniu, SQL sau I/O. */
    @FunctionalInterface
    private interface ActiuneUI {
        void executa() throws Exception;
    }

    private final BibliotecaManager manager;
    private final PublicatieTableModel tableModel = new PublicatieTableModel();

    // NORTH - cautare si filtre
    private final JTextField txtCautare = new JTextField(22);
    private final JComboBox<FiltruCatalog> cmbFiltru = new JComboBox<>(FiltruCatalog.values());
    private final JButton btnReseteaza = new JButton("Resetează filtrele");

    // CENTER - tabel
    private final JTable tabel = new JTable(tableModel);

    // EAST - operatii pe randul selectat
    private final JComboBox<Cititor> cmbCititor = new JComboBox<>();
    private final JButton btnCititorNou = new JButton("Cititor nou...");
    private final JButton btnImprumuta = new JButton("Împrumută");
    private final JButton btnRestituie = new JButton("Restituie");
    private final JButton btnExporta = new JButton("Exportă fișă (.txt)");
    private final JButton btnDeteriorat = new JButton("Deteriorat / Reparat");
    private final JButton btnImport = new JButton("Importă catalog (.csv)");
    private final JButton btnIntarziate = new JButton("Împrumuturi întârziate");

    // SOUTH - formular publicatie noua + statistici
    private final JComboBox<String> cmbTip = new JComboBox<>(new String[]{"Carte", "Revistă"});
    private final JTextField txtCota = new JTextField();
    private final JTextField txtTitlu = new JTextField();
    private final JTextField txtAn = new JTextField();
    private final JTextField txtCamp1 = new JTextField();
    private final JTextField txtCamp2 = new JTextField();
    private final JLabel lblCamp1 = new JLabel("Autor:");
    private final JLabel lblCamp2 = new JLabel("Gen literar:");
    private final JButton btnAdauga = new JButton("Adaugă publicația");
    private final JLabel lblStatistici = new JLabel();

    public LibraDeskFrame(BibliotecaManager manager) {
        super("LibraDesk - Gestiunea bibliotecii universitare");
        this.manager = manager;

        setSize(1180, 720);
        setMinimumSize(new Dimension(980, 600));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel continut = new JPanel(new BorderLayout(10, 10));
        continut.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        setContentPane(continut);

        add(construiestePanouCautare(), BorderLayout.NORTH);
        add(construiesteTabel(), BorderLayout.CENTER);
        add(construiestePanouOperatii(), BorderLayout.EAST);
        add(construiestePanouInferior(), BorderLayout.SOUTH);

        configureazaEvenimente();
        reincarcaCititori();
        reimprospateaza();
    }

    // ------------------------------------------------------------------ constructie UI

    private JPanel construiestePanouCautare() {
        JPanel panou = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        panou.setBorder(BorderFactory.createTitledBorder("Căutare în catalog"));
        txtCautare.setToolTipText("Caută după titlu, autor sau cod cotă");
        panou.add(new JLabel("Text căutat:"));
        panou.add(txtCautare);
        panou.add(new JLabel("Filtru:"));
        panou.add(cmbFiltru);
        panou.add(btnReseteaza);
        return panou;
    }

    private JScrollPane construiesteTabel() {
        tabel.setRowHeight(24);
        tabel.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabel.setAutoCreateRowSorter(false); // ordinea este stabilita de BibliotecaManager
        tabel.getColumnModel().getColumn(0).setPreferredWidth(150);
        tabel.getColumnModel().getColumn(1).setPreferredWidth(70);
        tabel.getColumnModel().getColumn(2).setPreferredWidth(260);
        tabel.getColumnModel().getColumn(3).setPreferredWidth(50);
        tabel.getColumnModel().getColumn(4).setPreferredWidth(240);
        tabel.getColumnModel().getColumn(5).setPreferredWidth(90);
        tabel.getColumnModel().getColumn(5).setCellRenderer(new StatusRenderer());
        return new JScrollPane(tabel);
    }

    private JPanel construiestePanouOperatii() {
        JPanel panou = new JPanel(new GridLayout(0, 1, 6, 6));
        panou.setBorder(BorderFactory.createTitledBorder("Operații pe publicația selectată"));
        panou.add(new JLabel("Cititor:"));
        panou.add(cmbCititor);
        panou.add(btnCititorNou);
        panou.add(btnImprumuta);
        panou.add(btnRestituie);
        panou.add(btnExporta);
        panou.add(btnDeteriorat);
        panou.add(new JSeparator());
        panou.add(btnImport);
        panou.add(btnIntarziate);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(panou, BorderLayout.NORTH); // butoanele raman compacte in partea de sus
        wrapper.setPreferredSize(new Dimension(250, 0));
        return wrapper;
    }

    private JPanel construiestePanouInferior() {
        JPanel formular = new JPanel(new GridLayout(2, 7, 8, 4));
        formular.setBorder(BorderFactory.createTitledBorder("Adăugare publicație nouă"));
        formular.add(new JLabel("Tip:"));
        formular.add(new JLabel("Cod cotă:"));
        formular.add(new JLabel("Titlu:"));
        formular.add(new JLabel("An apariție:"));
        formular.add(lblCamp1);
        formular.add(lblCamp2);
        formular.add(new JLabel(""));
        formular.add(cmbTip);
        formular.add(txtCota);
        formular.add(txtTitlu);
        formular.add(txtAn);
        formular.add(txtCamp1);
        formular.add(txtCamp2);
        formular.add(btnAdauga);

        lblStatistici.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder("Statistici (Stream API)"),
                BorderFactory.createEmptyBorder(2, 6, 4, 6)));

        JPanel panou = new JPanel(new BorderLayout(8, 8));
        panou.add(formular, BorderLayout.NORTH);
        panou.add(lblStatistici, BorderLayout.SOUTH);
        return panou;
    }

    // ------------------------------------------------------------------ evenimente

    private void configureazaEvenimente() {
        txtCautare.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                aplicaFiltre();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                aplicaFiltre();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                aplicaFiltre();
            }
        });
        cmbFiltru.addActionListener(e -> aplicaFiltre());
        btnReseteaza.addActionListener(e -> {
            txtCautare.setText("");
            cmbFiltru.setSelectedItem(FiltruCatalog.TOATE);
            aplicaFiltre();
        });

        cmbTip.addActionListener(e -> {
            boolean carte = cmbTip.getSelectedIndex() == 0;
            lblCamp1.setText(carte ? "Autor:" : "Număr ediție:");
            lblCamp2.setText(carte ? "Gen literar:" : "Periodicitate:");
        });

        btnAdauga.addActionListener(e -> executa(this::onAdaugaPublicatie));
        btnCititorNou.addActionListener(e -> executa(this::onCititorNou));
        btnImprumuta.addActionListener(e -> executa(this::onImprumuta));
        btnRestituie.addActionListener(e -> executa(this::onRestituie));
        btnExporta.addActionListener(e -> executa(this::onExportaFisa));
        btnDeteriorat.addActionListener(e -> executa(this::onComutaDeteriorat));
        btnImport.addActionListener(e -> executa(this::onImportaCatalog));
        btnIntarziate.addActionListener(e -> onAfiseazaIntarziate());
    }

    private void onAdaugaPublicatie() throws SQLException {
        String tip = cmbTip.getSelectedIndex() == 0 ? "CARTE" : "REVISTA";
        Publicatie p = BibliotecaManager.creeazaPublicatie(tip, txtCota.getText(), txtTitlu.getText(),
                txtAn.getText(), txtCamp1.getText(), txtCamp2.getText());
        manager.adaugaPublicatie(p);
        for (JTextField camp : List.of(txtCota, txtTitlu, txtAn, txtCamp1, txtCamp2)) {
            camp.setText("");
        }
        reimprospateaza();
        selecteaza(p);
    }

    private void onCititorNou() throws SQLException {
        JTextField txtMarca = new JTextField();
        JTextField txtNume = new JTextField();
        JTextField txtEmail = new JTextField();
        JPanel panou = new JPanel(new GridLayout(3, 2, 6, 6));
        panou.add(new JLabel("Marcă student:"));
        panou.add(txtMarca);
        panou.add(new JLabel("Nume complet:"));
        panou.add(txtNume);
        panou.add(new JLabel("E-mail:"));
        panou.add(txtEmail);
        int raspuns = JOptionPane.showConfirmDialog(this, panou, "Înregistrare cititor nou",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (raspuns == JOptionPane.OK_OPTION) {
            // compact constructor-ul record-ului valideaza datele (IllegalArgumentException)
            Cititor nou = manager.adaugaCititor(new Cititor(txtMarca.getText(), txtNume.getText(), txtEmail.getText()));
            reincarcaCititori();
            cmbCititor.setSelectedItem(nou);
        }
    }

    private void onImprumuta() throws ExemplarIndisponibilException, SQLException {
        Publicatie p = publicatieSelectata();
        Imprumut imp = manager.imprumuta(p, (Cititor) cmbCititor.getSelectedItem());
        reimprospateaza();
        selecteaza(p);
        JOptionPane.showMessageDialog(this,
                "\"" + p.getTitlu() + "\" a fost împrumutată lui " + imp.getCititor().numeComplet()
                        + ".\nTermen de restituire: " + imp.getDataScadenta()
                        + " (" + p.getTermenMaximZile() + " zile).",
                "Împrumut înregistrat", JOptionPane.INFORMATION_MESSAGE);
    }

    private void onRestituie() throws SQLException {
        Publicatie p = publicatieSelectata();
        Imprumut imp = manager.restituie(p);
        reimprospateaza();
        selecteaza(p);
        JOptionPane.showMessageDialog(this,
                "\"" + p.getTitlu() + "\" a fost restituită de " + imp.getCititor().numeComplet() + ".",
                "Restituire înregistrată", JOptionPane.INFORMATION_MESSAGE);
    }

    private void onExportaFisa() throws IOException {
        Publicatie p = publicatieSelectata();
        Imprumut imp = manager.ultimulImprumut(p).orElseThrow(() ->
                new IllegalArgumentException("Publicația \"" + p.getTitlu() + "\" nu a fost împrumutată niciodată."));
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Salvează fișa de împrumut");
        chooser.setFileFilter(new FileNameExtensionFilter("Fișiere text (*.txt)", "txt"));
        chooser.setSelectedFile(new File(manager.numeImplicitFisa(imp)));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path destinatie = chooser.getSelectedFile().toPath();
            if (!destinatie.getFileName().toString().toLowerCase().endsWith(".txt")) {
                destinatie = destinatie.resolveSibling(destinatie.getFileName() + ".txt");
            }
            manager.exportaFisa(imp, destinatie);
            JOptionPane.showMessageDialog(this, "Fișa a fost salvată în:\n" + destinatie.toAbsolutePath(),
                    "Export reușit", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void onComutaDeteriorat() throws SQLException {
        Publicatie p = publicatieSelectata();
        manager.comutaDeteriorat(p);
        reimprospateaza();
        selecteaza(p);
    }

    private void onImportaCatalog() throws IOException, SQLException {
        JFileChooser chooser = new JFileChooser(new File(System.getProperty("user.dir")));
        chooser.setDialogTitle("Alegeți fișierul catalog (.csv)");
        chooser.setFileFilter(new FileNameExtensionFilter("Fișiere CSV (*.csv)", "csv"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        RaportImport raport = manager.importaCatalog(chooser.getSelectedFile().toPath());
        reimprospateaza();
        StringBuilder mesaj = new StringBuilder()
                .append("Publicații importate: ").append(raport.importate())
                .append("\nLinii ignorate: ").append(raport.ignorate());
        if (!raport.erori().isEmpty()) {
            mesaj.append("\n\n").append(String.join("\n", raport.erori()));
        }
        JOptionPane.showMessageDialog(this, mesaj.toString(), "Import catalog",
                raport.ignorate() == 0 ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
    }

    private void onAfiseazaIntarziate() {
        List<Imprumut> intarziate = manager.imprumuturiIntarziate();
        String text = intarziate.isEmpty()
                ? "Nu există împrumuturi întârziate."
                : intarziate.stream()
                .map(i -> "• " + i.getPublicatie().getTitlu() + " - " + i.getCititor().numeComplet()
                        + " (scadent " + i.getDataScadenta() + ")")
                .collect(Collectors.joining("\n"));
        JOptionPane.showMessageDialog(this, text, "Împrumuturi întârziate (" + intarziate.size() + ")",
                intarziate.isEmpty() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
    }

    // ------------------------------------------------------------------ utilitare UI

    /** Ruleaza o actiune si afiseaza orice eroare intr-un dialog JOptionPane. */
    private void executa(ActiuneUI actiune) {
        try {
            actiune.executa();
        } catch (ExemplarIndisponibilException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Exemplar indisponibil", JOptionPane.WARNING_MESSAGE);
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Date invalide", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Eroare la baza de date:\n" + e.getMessage(),
                    "Eroare PostgreSQL", JOptionPane.ERROR_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Eroare la lucrul cu fișierul:\n" + e.getMessage(),
                    "Eroare I/O", JOptionPane.ERROR_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Eroare neașteptată:\n" + e, "Eroare", JOptionPane.ERROR_MESSAGE);
        }
    }

    private Publicatie publicatieSelectata() {
        int rand = tabel.getSelectedRow();
        if (rand < 0) {
            throw new IllegalArgumentException("Selectați mai întâi o publicație din tabel.");
        }
        return tableModel.getPublicatieLa(rand);
    }

    private void selecteaza(Publicatie p) {
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            if (tableModel.getPublicatieLa(i).equals(p)) {
                tabel.setRowSelectionInterval(i, i);
                tabel.scrollRectToVisible(tabel.getCellRect(i, 0, true));
                return;
            }
        }
    }

    private void aplicaFiltre() {
        tableModel.setPublicatii(manager.filtreaza(txtCautare.getText(),
                (FiltruCatalog) cmbFiltru.getSelectedItem()));
    }

    private void reimprospateaza() {
        aplicaFiltre();
        lblStatistici.setText(manager.rezumatStatistici());
    }

    private void reincarcaCititori() {
        Object selectat = cmbCititor.getSelectedItem();
        cmbCititor.setModel(new DefaultComboBoxModel<>(manager.getCititori().toArray(Cititor[]::new)));
        if (selectat != null) {
            cmbCititor.setSelectedItem(selectat);
        }
    }

    /** Coloreaza celula de status (verde / portocaliu / rosu). */
    private static class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected) {
                c.setForeground(switch (String.valueOf(value)) {
                    case "Disponibil" -> new Color(0, 120, 0);
                    case "Împrumutat" -> new Color(190, 100, 0);
                    default -> new Color(180, 0, 0);
                });
            }
            return c;
        }
    }
}
