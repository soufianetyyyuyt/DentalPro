package ma.dentalPro.config;

import ma.dentalPro.repository.api.RdvRepo;
import ma.dentalPro.repository.mySql.RdvRepoImpl;
import ma.dentalPro.service.api.RdvService;
import ma.dentalPro.service.impl.RdvServiceImpl;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

// Factory - Singleton
public class ApplicationContext {

    private final static ApplicationContext INSTANCE = new ApplicationContext();

    Map<Class<?>, Object> beansByClass = new HashMap<>();
    private Connection connection;

    private ApplicationContext() {

        try {
            var cl = Thread.currentThread().getContextClassLoader();
            var configFile = cl.getResourceAsStream("application.properties");

            Properties props = new Properties();
            props.load(configFile);

            connection = JdbcConnectionFactory.createConnection(props);

            // ---- Module Rendez-vous ----
            RdvRepo rdvRepo = new RdvRepoImpl(connection);
            beansByClass.put(RdvRepo.class, rdvRepo);

            RdvService rdvService = new RdvServiceImpl(rdvRepo, dossierService);
            beansByClass.put(RdvService.class, rdvService);

            Runtime.getRuntime().addShutdownHook(new Thread(this::closeConnection));
        }
        catch (Exception e) {
            System.err.println("Error   : " + e.getMessage());
        }
    }

    public static ApplicationContext getInstance() {
        return INSTANCE;
    }

    public <T> T getBean(Class<T> beanClass) {
        var objet = beansByClass.get(beanClass);
        return beanClass.cast(objet);
    }

    private void closeConnection() {
        if (connection == null) {
            return;
        }
        try {
            if (!connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            System.err.println("Error while closing JDBC connection : " + e.getMessage());
        }
    }
}
