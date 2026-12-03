package da.gov.ru.db;

import da.gov.ru.config.Stand;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Креды из -D → env → .env.&lt;стенд&gt; (или .env без стенда); файл читается один раз за прогон. */
@Slf4j
public final class CredentialResolver {
    private static Map<String, String> cache;

    private CredentialResolver() {}

    public static String resolve(String key) {
        String value = nonBlank(System.getProperty(key));
        if (value == null) value = nonBlank(System.getenv(key));
        if (value == null) value = nonBlank(dotEnv().get(key));
        return value;
    }

    private static synchronized Map<String, String> dotEnv() {
        if (cache == null) cache = readDotEnv();
        return cache;
    }

    /** Кред БД по ключу DB_&lt;ИМЯ&gt;_&lt;ПАРАМЕТР&gt; из файла текущего стенда. */
    public static String dbCredential(String db, String param) {
        return resolve("DB_" + db.toUpperCase(Locale.ROOT) + "_" + param.toUpperCase(Locale.ROOT));
    }

    /** Со стендом — только .env.&lt;стенд&gt;, без стенда — только .env. */
    public static Map<String, String> readDotEnv() {
        Path file = Stand.isConfigured() ? Path.of(".env." + Stand.get().getName()) : Path.of(".env");
        if (Stand.isConfigured() && !Files.exists(file)) {
            throw new IllegalStateException("Не найден " + file.toAbsolutePath()
                    + " (STAND=" + Stand.get().getName() + ")");
        }
        Map<String, String> map = new HashMap<>();
        read(file, map);
        log.info("🔐 Креды: {} ({} ключей)", file, map.size());
        return map;
    }

    private static void read(Path file, Map<String, String> map) {
        if (!Files.exists(file)) return;
        try (var lines = Files.lines(file, StandardCharsets.UTF_8)) {
            lines.forEach(line -> {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) return;
                int i = s.indexOf('=');
                if (i < 1) return;
                String key = s.substring(0, i).trim();
                String value = s.substring(i + 1).trim();
                if (!key.isEmpty() && !value.isEmpty()) map.put(key, value);
            });
        } catch (IOException e) {
            log.warn("Не удалось прочитать {}: {}", file, e.getMessage());
        }
    }

    private static String nonBlank(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
