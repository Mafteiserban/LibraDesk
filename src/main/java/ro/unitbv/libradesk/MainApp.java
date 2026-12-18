package ro.unitbv.libradesk;

import ro.unitbv.libradesk.model.BibliotecaManager;
import ro.unitbv.libradesk.repository.CititorRepository;
import ro.unitbv.libradesk.repository.DatabaseManager;
import ro.unitbv.libradesk.repository.ImprumutRepository;
import ro.unitbv.libradesk.repository.PublicatieRepository;
import ro.unitbv.libradesk.view.LibraDeskFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.sql.SQLException;

public class MainApp {

    public static void main(String[] args) {
        // Toata interfata grafica se construieste pe Event Dispatch Thread (EDT)
        SwingUtilities.invokeLater(MainApp::porneste);
    }

    private static void porneste() {
        DatabaseManager db = new DatabaseManager();
        try {
            db.initializeazaSchema();
            BibliotecaManager manager = new BibliotecaManager(
                    new PublicatieRepository(db),
                    new CititorRepository(db),
                    new ImprumutRepository(db));
            manager.incarcaDate();

            LibraDeskFrame frame = new LibraDeskFrame(manager);
            frame.setVisible(true); // se apeleaza dupa configurarea tuturor componentelor
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null,
                    "Nu se poate conecta la baza de date PostgreSQL.\n\n"
                            + "URL: " + db.getUrl() + "\n"
                            + "Eroare: " + e.getMessage() + "\n\n"
                            + "Verificați că serverul PostgreSQL rulează, că baza libradesk_db există\n"
                            + "și că utilizatorul/parola din db.properties sunt corecte.",
                    "LibraDesk - Eroare conexiune", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }
}
