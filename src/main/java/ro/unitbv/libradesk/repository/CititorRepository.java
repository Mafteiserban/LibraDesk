package ro.unitbv.libradesk.repository;

import ro.unitbv.libradesk.model.Cititor;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CititorRepository implements Repository<Cititor, Integer> {

    private static final String SQL_INSERT =
            "INSERT INTO cititori (marca_student, nume_complet, email) VALUES (?, ?, ?) RETURNING id";
    private static final String SQL_FIND_BY_ID =
            "SELECT id, marca_student, nume_complet, email FROM cititori WHERE id = ?";
    private static final String SQL_FIND_ALL =
            "SELECT id, marca_student, nume_complet, email FROM cititori ORDER BY nume_complet";
    private static final String SQL_UPDATE =
            "UPDATE cititori SET marca_student = ?, nume_complet = ?, email = ? WHERE id = ?";
    private static final String SQL_DELETE = "DELETE FROM cititori WHERE id = ?";

    private final DatabaseManager db;

    public CititorRepository(DatabaseManager db) {
        this.db = db;
    }

    @Override
    public Cititor save(Cititor c) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            ps.setString(1, c.marcaStudent());
            ps.setString(2, c.numeComplet());
            ps.setString(3, c.email());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return c.cuId(rs.getInt(1)); // record imutabil: returnam o copie cu id-ul generat
            }
        }
    }

    @Override
    public Optional<Cititor> findById(Integer id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapeaza(rs, "")) : Optional.empty();
            }
        }
    }

    @Override
    public List<Cititor> findAll() throws SQLException {
        List<Cititor> rezultat = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rezultat.add(mapeaza(rs, ""));
            }
        }
        return rezultat;
    }

    @Override
    public void update(Cititor c) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            ps.setString(1, c.marcaStudent());
            ps.setString(2, c.numeComplet());
            ps.setString(3, c.email());
            ps.setInt(4, c.id());
            ps.executeUpdate();
        }
    }

    @Override
    public void deleteById(Integer id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    /** Prefixul permite citirea coloanelor aliasate intr-un JOIN (ex. "cit_"). */
    static Cititor mapeaza(ResultSet rs, String prefix) throws SQLException {
        return new Cititor(
                rs.getInt(prefix + "id"),
                rs.getString(prefix + "marca_student"),
                rs.getString(prefix + "nume_complet"),
                rs.getString(prefix + "email"));
    }
}
