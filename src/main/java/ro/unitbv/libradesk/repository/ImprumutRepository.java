package ro.unitbv.libradesk.repository;

import ro.unitbv.libradesk.model.Imprumut;
import ro.unitbv.libradesk.model.StatusExemplar;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Persistenta imprumuturilor. Inregistrarea si restituirea actualizeaza in aceeasi tranzactie
 * si statusul publicatiei (DISPONIBIL <-> IMPRUMUTAT).
 */
public class ImprumutRepository implements Repository<Imprumut, Integer> {

    private static final String SELECT_JOIN = "SELECT i.id AS imp_id, i.data_imprumut, i.data_scadenta, i.restituit, "
            + "c.id AS cit_id, c.marca_student AS cit_marca_student, c.nume_complet AS cit_nume_complet, "
            + "c.email AS cit_email, " + PublicatieRepository.COLOANE + " "
            + "FROM imprumuturi i "
            + "JOIN cititori c ON c.id = i.cititor_id "
            + "JOIN publicatii p ON p.id = i.publicatie_id ";

    private static final String SQL_INSERT = """
            INSERT INTO imprumuturi (publicatie_id, cititor_id, data_imprumut, data_scadenta, restituit)
            VALUES (?, ?, ?, ?, ?)
            RETURNING id""";
    private static final String SQL_FIND_BY_ID = SELECT_JOIN + "WHERE i.id = ?";
    private static final String SQL_FIND_ALL = SELECT_JOIN + "ORDER BY i.data_imprumut, i.id";
    private static final String SQL_UPDATE = "UPDATE imprumuturi SET restituit = ? WHERE id = ?";
    private static final String SQL_DELETE = "DELETE FROM imprumuturi WHERE id = ?";
    private static final String SQL_STATUS_IMPRUMUTAT =
            "UPDATE publicatii SET status = ? WHERE id = ? AND status = ?";
    private static final String SQL_STATUS = "UPDATE publicatii SET status = ? WHERE id = ?";

    private final DatabaseManager db;

    public ImprumutRepository(DatabaseManager db) {
        this.db = db;
    }

    /** Insereaza imprumutul si marcheaza publicatia IMPRUMUTAT, atomic. */
    @Override
    public Imprumut save(Imprumut imp) throws SQLException {
        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psStatus = conn.prepareStatement(SQL_STATUS_IMPRUMUTAT);
                 PreparedStatement psInsert = conn.prepareStatement(SQL_INSERT)) {
                // Conditia "AND status = 'DISPONIBIL'" protejeaza impotriva unui status depasit in memorie
                psStatus.setString(1, StatusExemplar.IMPRUMUTAT.name());
                psStatus.setInt(2, imp.getPublicatie().getId());
                psStatus.setString(3, StatusExemplar.DISPONIBIL.name());
                if (psStatus.executeUpdate() == 0) {
                    throw new SQLException("Publicația " + imp.getPublicatie().getCodCota()
                            + " nu mai este disponibilă în baza de date.");
                }
                psInsert.setInt(1, imp.getPublicatie().getId());
                psInsert.setInt(2, imp.getCititor().id());
                psInsert.setDate(3, Date.valueOf(imp.getDataImprumut()));
                psInsert.setDate(4, Date.valueOf(imp.getDataScadenta()));
                psInsert.setBoolean(5, imp.isRestituit());
                try (ResultSet rs = psInsert.executeQuery()) {
                    rs.next();
                    imp.setId(rs.getInt(1));
                }
                conn.commit();
                return imp;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    @Override
    public Optional<Imprumut> findById(Integer id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapeaza(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Imprumut> findAll() throws SQLException {
        List<Imprumut> rezultat = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rezultat.add(mapeaza(rs));
            }
        }
        return rezultat;
    }

    /** Actualizeaza flag-ul restituit si, in aceeasi tranzactie, statusul publicatiei. */
    @Override
    public void update(Imprumut imp) throws SQLException {
        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psImp = conn.prepareStatement(SQL_UPDATE);
                 PreparedStatement psStatus = conn.prepareStatement(SQL_STATUS)) {
                psImp.setBoolean(1, imp.isRestituit());
                psImp.setInt(2, imp.getId());
                psImp.executeUpdate();

                StatusExemplar statusNou = imp.isRestituit() ? StatusExemplar.DISPONIBIL : StatusExemplar.IMPRUMUTAT;
                psStatus.setString(1, statusNou.name());
                psStatus.setInt(2, imp.getPublicatie().getId());
                psStatus.executeUpdate();
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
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

    private static Imprumut mapeaza(ResultSet rs) throws SQLException {
        return new Imprumut(
                rs.getInt("imp_id"),
                CititorRepository.mapeaza(rs, "cit_"),
                PublicatieRepository.mapeaza(rs),
                rs.getDate("data_imprumut").toLocalDate(),
                rs.getDate("data_scadenta").toLocalDate(),
                rs.getBoolean("restituit"));
    }
}
