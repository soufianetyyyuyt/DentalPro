package ma.dentalPro.repository.mySql;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import ma.dentalPro.domain.Rdv;
import ma.dentalPro.repository.api.RdvRepo;
import ma.dentalPro.repository.jdbc.JdbcUtil;
import ma.dentalPro.repository.jdbc.RowMappers;
import ma.dentalPro.shared.RepositoryException;

public class RdvRepoImpl implements RdvRepo {

    // La jointure avec le dossier donne aussi l'identifiant du patient
    private static final String BASE =
            "SELECT r.id_rdv, r.dossier_id, d.patient_id, r.date_heure, r.duree_minutes, r.statut, r.motif "
                    + "FROM rdv r JOIN dossiers_medicaux d ON d.id_dossier = r.dossier_id";

    private final Connection connection;

    public RdvRepoImpl(Connection connection) {
        this.connection = connection;
    }

    @Override
    public List<Rdv> findAll() {
        return lire(BASE + " ORDER BY r.date_heure", "Erreur pendant la lecture des rendez-vous");
    }

    @Override
    public Rdv findById(Long identity) {
        if (identity == null) {
            return null;
        }
        var liste = lire(BASE + " WHERE r.id_rdv = ?",
                "Erreur pendant la recherche du rendez-vous " + identity, identity);
        return liste.isEmpty() ? null : liste.get(0);
    }

    @Override
    public List<Rdv> findEntre(LocalDateTime debut, LocalDateTime fin) {
        return lire(BASE + " WHERE r.date_heure >= ? AND r.date_heure < ? ORDER BY r.date_heure",
                "Erreur pendant la lecture de l'agenda", debut, fin);
    }

    @Override
    public List<Rdv> findChevauchants(LocalDateTime debut, LocalDateTime fin) {
        // Deux plages se chevauchent si chacune commence avant que l'autre se termine
        return lire(BASE + " WHERE r.statut <> 'ANNULE' AND r.date_heure < ? "
                        + "AND DATE_ADD(r.date_heure, INTERVAL r.duree_minutes MINUTE) > ? "
                        + "ORDER BY r.date_heure",
                "Erreur pendant la vérification du créneau", fin, debut);
    }

    @Override
    public Rdv save(Rdv newElement) {
        if (newElement == null) {
            throw new IllegalArgumentException("Le rendez-vous à enregistrer ne peut pas être null");
        }
        var sql = "INSERT INTO rdv (dossier_id, date_heure, duree_minutes, statut, motif) "
                + "VALUES (?, ?, ?, ?, ?)";
        PreparedStatement statement = null;
        ResultSet generatedKeys = null;
        try {
            statement = JdbcUtil.prepareStatement(
                    connection, sql, true,
                    newElement.getDossierId(),
                    newElement.getDateHeure(),
                    newElement.getDureeMinutes(),
                    newElement.getStatut().name(),
                    newElement.getMotif()
            );
            var affectedRows = statement.executeUpdate();
            JdbcUtil.logAffectedRows("Ajout du rendez-vous", affectedRows);
            if (affectedRows == 0) {
                throw new RepositoryException("Aucun rendez-vous n'a été ajouté");
            }
            generatedKeys = statement.getGeneratedKeys();
            if (!generatedKeys.next()) {
                throw new RepositoryException("MySQL n'a retourné aucun identifiant de rendez-vous");
            }
            newElement.setIdRdv(generatedKeys.getLong(1));
            return newElement;
        } catch (SQLException e) {
            throw JdbcUtil.dataAccessException("Erreur pendant l'enregistrement du rendez-vous", e);
        } finally {
            JdbcUtil.closeResource(generatedKeys);
            JdbcUtil.closeResource(statement);
        }
    }

    @Override
    public boolean update(Rdv newValuesElement) {
        if (newValuesElement == null || newValuesElement.getIdRdv() == null) {
            return false;
        }
        var sql = "UPDATE rdv SET date_heure = ?, duree_minutes = ?, statut = ?, motif = ? "
                + "WHERE id_rdv = ?";
        PreparedStatement statement = null;
        try {
            statement = JdbcUtil.prepareStatement(
                    connection, sql, false,
                    newValuesElement.getDateHeure(),
                    newValuesElement.getDureeMinutes(),
                    newValuesElement.getStatut().name(),
                    newValuesElement.getMotif(),
                    newValuesElement.getIdRdv()
            );
            var affectedRows = statement.executeUpdate();
            JdbcUtil.logAffectedRows("Modification du rendez-vous", affectedRows);
            return affectedRows > 0;
        } catch (SQLException e) {
            throw JdbcUtil.dataAccessException(
                    "Erreur pendant la modification du rendez-vous " + newValuesElement.getIdRdv(), e);
        } finally {
            JdbcUtil.closeResource(statement);
        }
    }

    @Override
    public boolean delete(Rdv element) {
        return element != null && deleteById(element.getIdRdv());
    }

    @Override
    public boolean deleteById(Long identity) {
        if (identity == null) {
            return false;
        }
        var sql = "DELETE FROM rdv WHERE id_rdv = ?";
        PreparedStatement statement = null;
        try {
            statement = JdbcUtil.prepareStatement(connection, sql, false, identity);
            var affectedRows = statement.executeUpdate();
            JdbcUtil.logAffectedRows("Suppression du rendez-vous", affectedRows);
            return affectedRows > 0;
        } catch (SQLException e) {
            throw JdbcUtil.dataAccessException("Erreur pendant la suppression du rendez-vous " + identity, e);
        } finally {
            JdbcUtil.closeResource(statement);
        }
    }

    // Exécute un SELECT et transforme chaque ligne en Rdv
    private List<Rdv> lire(String sql, String messageErreur, Object... parametres) {
        var liste = new ArrayList<Rdv>();
        PreparedStatement statement = null;
        ResultSet resultSet = null;
        try {
            statement = JdbcUtil.prepareStatement(connection, sql, false, parametres);
            resultSet = statement.executeQuery();
            while (resultSet.next()) {
                liste.add(RowMappers.toRdv(resultSet));
            }
            return liste;
        } catch (SQLException e) {
            throw JdbcUtil.dataAccessException(messageErreur, e);
        } finally {
            JdbcUtil.closeResource(resultSet);
            JdbcUtil.closeResource(statement);
        }
    }
}