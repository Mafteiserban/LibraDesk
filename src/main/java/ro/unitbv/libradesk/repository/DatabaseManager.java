package ro.unitbv.libradesk.repository;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Gestioneaza conexiunea JDBC la PostgreSQL si creeaza tabelele la pornirea aplicatiei.
 * Setarile se citesc din db.properties (classpath) si pot fi suprascrise cu
 * proprietati de sistem: -Ddb.url=... -Ddb.user=... -Ddb.password=...
 */
public class DatabaseManager {

    private static final String SQL_PUBLICATII = """
            CREATE TABLE IF NOT EXISTS publicatii (
                id SERIAL PRIMARY KEY,
                cod_cota VARCHAR(40) UNIQUE NOT NULL,
                tip_publicatie VARCHAR(20) NOT NULL CHECK (tip_publicatie IN ('CARTE', 'REVISTA')),
                titlu VARCHAR(200) NOT NULL,
                an_aparitie INTEGER NOT NULL,
                status VARCHAR(20) NOT NULL DEFAULT 'DISPONIBIL',
                autor VARCHAR(120),
                gen_literar VARCHAR(60),
                numar_editie INTEGER,
                periodicitate VARCHAR(40)
            )""";

    private static final String SQL_CITITORI = """
            CREATE TABLE IF NOT EXISTS cititori (
                id SERIAL PRIMARY KEY,
                marca_student VARCHAR(30) UNIQUE NOT NULL,
                nume_complet VARCHAR(120) NOT NULL,
                email VARCHAR(120) NOT NULL
            )""";

    private static final String SQL_IMPRUMUTURI = """
            CREATE TABLE IF NOT EXISTS imprumuturi (
                id SERIAL PRIMARY KEY,
                publicatie_id INTEGER NOT NULL REFERENCES publicatii(id) ON DELETE RESTRICT,
                cititor_id INTEGER NOT NULL REFERENCES cititori(id) ON DELETE RESTRICT,
                data_imprumut DATE NOT NULL DEFAULT CURRENT_DATE,
                data_scadenta DATE NOT NULL,
                restituit BOOLEAN NOT NULL DEFAULT FALSE
            )""";

    // O publicatie poate avea un singur imprumut activ la un moment dat
    private static final String SQL_INDEX_IMPRUMUT_ACTIV = """
            CREATE UNIQUE INDEX IF NOT EXISTS ux_imprumut_activ
                ON imprumuturi(publicatie_id) WHERE restituit = FALSE""";

    private static final String SQL_CITITORI_DEMO = """
            INSERT INTO cititori (marca_student, nume_complet, email) VALUES (?, ?, ?)
            ON CONFLICT (marca_student) DO NOTHING""";

    private final String url;
    private final String user;
    private final String password;

    public DatabaseManager() {
        Properties props = new Properties();
        try (InputStream in = DatabaseManager.class.getResourceAsStream("/db.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            System.err.println("[DB] Nu s-a putut citi db.properties: " + e.getMessage());
        }
        this.url = System.getProperty("db.url",
                props.getProperty("db.url", "jdbc:postgresql://localhost:5432/libradesk_db"));
        this.user = System.getProperty("db.user", props.getProperty("db.user", "postgres"));
        this.password = System.getProperty("db.password", props.getProperty("db.password", "postgres"));
    }

    public DatabaseManager(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** Deschide o conexiune noua; apelantul o inchide prin try-with-resources. */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /** Creeaza tabelele (daca lipsesc) si adauga cativa cititori demonstrativi daca tabela e goala. */
    public void initializeazaSchema() throws SQLException {
        try (Connection conn = getConnection();
             Statement st = conn.createStatement()) {
            st.execute(SQL_PUBLICATII);
            st.execute(SQL_CITITORI);
            st.execute(SQL_IMPRUMUTURI);
            st.execute(SQL_INDEX_IMPRUMUT_ACTIV);
        }
        if (numarCititori() == 0) {
            adaugaCititoriDemo();
        }
    }

    private long numarCititori() throws SQLException {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM cititori");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private void adaugaCititoriDemo() throws SQLException {
        String[][] demo = {
                {"ID-2025-001", "Ana Popescu", "ana.popescu@student.unitbv.ro"},
                {"ID-2025-002", "Mihai Ionescu", "mihai.ionescu@student.unitbv.ro"},
                {"ID-2025-003", "Elena Dumitrescu", "elena.dumitrescu@student.unitbv.ro"}
        };
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_CITITORI_DEMO)) {
            for (String[] c : demo) {
                ps.setString(1, c[0]);
                ps.setString(2, c[1]);
                ps.setString(3, c[2]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public String getUrl() {
        return url;
    }
}
