package ro.unitbv.libradesk.repository;

import ro.unitbv.libradesk.model.Carte;
import ro.unitbv.libradesk.model.Publicatie;
import ro.unitbv.libradesk.model.Revista;
import ro.unitbv.libradesk.model.StatusExemplar;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PublicatieRepository implements Repository<Publicatie, Integer> {

    static final String COLOANE =
            "p.id, p.cod_cota, p.tip_publicatie, p.titlu, p.an_aparitie, p.status, "
                    + "p.autor, p.gen_literar, p.numar_editie, p.periodicitate";

    private static final String SQL_INSERT = """
            INSERT INTO publicatii (cod_cota, tip_publicatie, titlu, an_aparitie, status,
                                    autor, gen_literar, numar_editie, periodicitate)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            RETURNING id""";
    private static final String SQL_FIND_BY_ID = "SELECT " + COLOANE + " FROM publicatii p WHERE p.id = ?";
    private static final String SQL_FIND_BY_COTA = "SELECT " + COLOANE + " FROM publicatii p WHERE p.cod_cota = ?";
    private static final String SQL_FIND_ALL = "SELECT " + COLOANE + " FROM publicatii p ORDER BY p.titlu";
    private static final String SQL_UPDATE = """
            UPDATE publicatii SET titlu = ?, an_aparitie = ?, status = ?,
                                  autor = ?, gen_literar = ?, numar_editie = ?, periodicitate = ?
            WHERE id = ?""";
    private static final String SQL_DELETE = "DELETE FROM publicatii WHERE id = ?";

    private final DatabaseManager db;

    public PublicatieRepository(DatabaseManager db) {
        this.db = db;
    }

    @Override
    public Publicatie save(Publicatie p) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            ps.setString(1, p.getCodCota());
            ps.setString(2, p.getTipPublicatie());
            ps.setString(3, p.getTitlu());
            ps.setInt(4, p.getAnAparitie());
            ps.setString(5, p.getStatus().name());
            seteazaColoaneSpecifice(ps, p, 6);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                p.setId(rs.getInt(1));
            }
            return p;
        }
    }

    @Override
    public Optional<Publicatie> findById(Integer id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapeaza(rs)) : Optional.empty();
            }
        }
    }

    public Optional<Publicatie> findByCodCota(String codCota) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_COTA)) {
            ps.setString(1, codCota);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapeaza(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Publicatie> findAll() throws SQLException {
        List<Publicatie> rezultat = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rezultat.add(mapeaza(rs));
            }
        }
        return rezultat;
    }

    @Override
    public void update(Publicatie p) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            ps.setString(1, p.getTitlu());
            ps.setInt(2, p.getAnAparitie());
            ps.setString(3, p.getStatus().name());
            seteazaColoaneSpecifice(ps, p, 4);
            ps.setInt(8, p.getId());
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

    /** Seteaza cele 4 coloane specifice (autor, gen, editie, periodicitate) incepand cu indexul dat. */
    private static void seteazaColoaneSpecifice(PreparedStatement ps, Publicatie p, int start) throws SQLException {
        switch (p) {
            case Carte c -> {
                ps.setString(start, c.getAutor());
                ps.setString(start + 1, c.getGenLiterar());
                ps.setNull(start + 2, Types.INTEGER);
                ps.setNull(start + 3, Types.VARCHAR);
            }
            case Revista r -> {
                ps.setNull(start, Types.VARCHAR);
                ps.setNull(start + 1, Types.VARCHAR);
                ps.setInt(start + 2, r.getNumarEditie());
                ps.setString(start + 3, r.getPeriodicitate());
            }
        }
    }

    /** Construieste obiectul potrivit (Carte / Revista) pe baza coloanei discriminator. */
    static Publicatie mapeaza(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String cota = rs.getString("cod_cota");
        String titlu = rs.getString("titlu");
        int an = rs.getInt("an_aparitie");
        StatusExemplar status = StatusExemplar.valueOf(rs.getString("status"));
        return switch (rs.getString("tip_publicatie")) {
            case "CARTE" -> new Carte(id, cota, titlu, an, status,
                    rs.getString("autor"), rs.getString("gen_literar"));
            case "REVISTA" -> new Revista(id, cota, titlu, an, status,
                    rs.getInt("numar_editie"), rs.getString("periodicitate"));
            default -> throw new SQLException("Tip de publicație necunoscut pentru " + cota);
        };
    }
}
