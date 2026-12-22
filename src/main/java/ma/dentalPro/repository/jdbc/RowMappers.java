package ma.dentalPro.repository.jdbc;

import ma.dentalPro.domain.Rdv;
import ma.dentalPro.domain.StatutRdv;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Centralise les fonctions qui transforment une ligne SQL en objet métier.
 */
public final class RowMappers {

    private RowMappers() {
    }

    public static Rdv toRdv(ResultSet resultSet) throws SQLException {
        return new Rdv(
                resultSet.getLong("id_rdv"),
                resultSet.getLong("dossier_id"),
                resultSet.getLong("patient_id"),
                resultSet.getTimestamp("date_heure").toLocalDateTime(),
                resultSet.getInt("duree_minutes"),
                StatutRdv.valueOf(resultSet.getString("statut")),
                resultSet.getString("motif")
        );
    }
}
