package da.gov.ru.db;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.jooq.DSLContext;
import org.jooq.ExecuteListenerProvider;
import org.jooq.impl.DSL;
import org.jooq.impl.DefaultConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Управление пулами соединений HikariCP и создание {@link DSLContext}. */
@Slf4j
public class DB {

    /** Открытые пулы по конфигурациям БД. */
    private static final Map<DatabaseConfig, ConnectionPool> POOLS = new HashMap<>();
    private static final Object LOCK = new Object();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(DB::closeAll));
    }

    /** Утилитный класс, экземпляры не создаются. */
    private DB() {}

    /** Возвращает DSLContext для конфигурации, создавая пул при первом обращении. */
    public static DSLContext connect(DatabaseConfig config) {
        synchronized (LOCK) {
            ConnectionPool pool = POOLS.get(config);
            if (pool == null) {
                pool = createPool(config);
                POOLS.put(config, pool);
            }
            return pool.dsl;
        }
    }

    /** Создаёт пул HikariCP и DSLContext по конфигурации. */
    private static ConnectionPool createPool(DatabaseConfig config) {
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(config.getUrl());
        hikariConfig.setUsername(config.getUsername());
        hikariConfig.setPassword(config.getPassword());
        hikariConfig.setDriverClassName(config.getDriverClassName());
        hikariConfig.setMaximumPoolSize(config.getMaxPoolSize());
        hikariConfig.setMinimumIdle(config.getMinimumIdle());
        hikariConfig.setConnectionTimeout(config.getConnectionTimeoutMs());
        hikariConfig.setIdleTimeout(config.getIdleTimeoutMs());
        hikariConfig.setMaxLifetime(config.getMaxLifetimeMs());
        hikariConfig.setPoolName("HikariCP-" + config.name());

        HikariDataSource ds = new HikariDataSource(hikariConfig);

        // Создаёт DSLContext с логирующим слушателем и диалектом БД
        org.jooq.Configuration configuration = new DefaultConfiguration()
                .set(ds)
                .set(config.getSqlDialect())
                .set((ExecuteListenerProvider) LoggingExecuteListener::new);

        DSLContext dsl = DSL.using(configuration);

        return new ConnectionPool(ds, dsl);
    }

    /** Закрывает и удаляет пул указанной конфигурации. */
    public static void close(DatabaseConfig config) {
        ConnectionPool pool;
        synchronized (LOCK) {
            pool = POOLS.remove(config);
        }
        if (pool != null) {
            closePool(pool);
        }
    }

    /** Закрывает все пулы; также вызывается при завершении JVM. */
    public static void closeAll() {
        List<ConnectionPool> snapshot;
        synchronized (LOCK) {
            snapshot = new ArrayList<>(POOLS.values());
            POOLS.clear();
        }
        log.info("Закрытие всех {} пулов БД...", snapshot.size());
        snapshot.forEach(DB::closePool);
    }

    private static void closePool(ConnectionPool pool) {
        try {
            if (!pool.ds.isClosed()) {
                pool.ds.close();
            }
        } catch (Exception e) {
            log.error("Не удалось закрыть пул {}", pool.ds.getPoolName(), e);
        }
    }

    /** Связка DataSource и DSLContext для одной конфигурации. */
    private record ConnectionPool(HikariDataSource ds, DSLContext dsl) {}
}
