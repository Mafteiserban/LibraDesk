package ro.unitbv.libradesk.repository;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Interfata generica CRUD. T = tipul entitatii, ID = tipul cheii primare.
 */
public interface Repository<T, ID> {

    /** Insereaza entitatea si o returneaza cu id-ul generat de baza de date. */
    T save(T entity) throws SQLException;

    Optional<T> findById(ID id) throws SQLException;

    List<T> findAll() throws SQLException;

    void update(T entity) throws SQLException;

    void deleteById(ID id) throws SQLException;
}
