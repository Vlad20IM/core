package da.gov.ru.codegen;

import da.gov.ru.config.Stand;
import da.gov.ru.db.CredentialResolver;
import org.jooq.codegen.GenerationTool;
import org.jooq.meta.jaxb.Configuration;
import org.jooq.meta.jaxb.Database;
import org.jooq.meta.jaxb.Jdbc;
import org.jooq.meta.jaxb.Target;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Генератор jOOQ-классов по схеме БД (профиль {@code codegen}) */
public final class JooqCodegen {

    /** Каталог генерации по умолчанию (внутри создаётся папка пакета). */
    private static final String DEFAULT_DB_GEN_DIR = "src/test/java";
    /** Базовый пакет по умолчанию. */
    private static final String DEFAULT_PACKAGE = "gen";
    /** JDBC-драйвер по умолчанию. */
    private static final String DEFAULT_DRIVER = "org.postgresql.Driver";

    /** Утилитный класс, экземпляры не создаются. */
    private JooqCodegen() {}

    /** Точка входа: генерирует классы выбранных БД и публикует их в каталог {@code dbGenDir}. */
    public static void main(String[] args) throws Exception {
        String basePkg = System.getProperty("package", DEFAULT_PACKAGE).trim();
        validatePackage(basePkg);
        String dbGenDir = firstNonBlank(
                args.length > 0 ? args[0] : null,
                System.getProperty("dbGenDir"),
                System.getenv("dbGenDir"),
                DEFAULT_DB_GEN_DIR);
        String driver = System.getProperty("driver", DEFAULT_DRIVER);
        String explicitSchema = System.getProperty("schema");
        String explicitIncludes = System.getProperty("includes");

        List<String> dbs = resolveDatabases(System.getProperty("db", "MAIN"));

        Path outputRoot = Path.of(dbGenDir).toAbsolutePath().normalize();
        List<GenerationPlan> plans = new ArrayList<>();

        for (String db : dbs) {
            String schema = explicitSchema != null ? explicitSchema : db.toLowerCase(Locale.ROOT);
            String includes = explicitIncludes != null ? explicitIncludes : schema + "\\..*";
            String pkg = basePkg + "." + db.toLowerCase(Locale.ROOT);

            String url = credential("URL", db);
            String user = credential("USER", db);
            String password = credential("PASSWORD", db);

            Configuration configuration = new Configuration()
                    .withJdbc(new Jdbc()
                            .withDriver(driver)
                            .withUrl(url)
                            .withUser(user)
                            .withPassword(password))
                    .withGenerator(new org.jooq.meta.jaxb.Generator()
                            .withDatabase(new Database()
                                    .withName("org.jooq.meta.postgres.PostgresDatabase")
                                    .withInputSchema(schema)
                                    .withIncludes(includes))
                            .withGenerate(new org.jooq.meta.jaxb.Generate().withRelations(false))
                            .withTarget(new Target()
                                    .withPackageName(pkg)
                                    .withDirectory(dbGenDir)));

            validatePackage(pkg);
            validateTarget(outputRoot, outputRoot.resolve(pkg.replace('.', '/')));
            plans.add(new GenerationPlan(db, pkg, configuration));
        }

        Files.createDirectories(outputRoot);
        Path staging = Files.createTempDirectory(outputRoot, ".jooq-stage-");
        Path generated = staging.resolve("generated");
        boolean publishing = false;
        try {
            for (GenerationPlan plan : plans) {
                plan.configuration().getGenerator().getTarget().setDirectory(generated.toString());
                GenerationTool.generate(plan.configuration());
                Path packageDir = generated.resolve(plan.packageName().replace('.', '/'));
                if (!Files.isDirectory(packageDir)) {
                    throw new IllegalStateException("Для БД " + plan.database() +
                            " не создан пакет " + plan.packageName() + "; прежние файлы сохранены.");
                }
            }
            publishing = true;
            publish(outputRoot, generated, staging.resolve("backup"), plans);
            publishing = false;
            for (GenerationPlan plan : plans) {
                System.out.println("jOOQ-классы для '" + plan.database() + "' опубликованы в " +
                        outputRoot.resolve(plan.packageName().replace('.', '/')));
            }
        } catch (Exception error) {
            if (publishing) {
                throw new IOException("Не удалось опубликовать jOOQ-классы. Временные файлы и резервные " +
                        "копии сохранены в " + staging, error);
            }
            throw error;
        } finally {
            if (!publishing) deleteStaging(outputRoot, staging);
        }
    }

    /** План генерации одной БД: имя, целевой пакет и конфигурация jOOQ. */
    private record GenerationPlan(String database, String packageName, Configuration configuration) {}

    /** Состояние публикации одного пакета: пути и флаги для отката. */
    private static final class Publication {
        private final Path target;
        private final Path generated;
        private final Path backup;
        private boolean originalMoved;
        private boolean installed;

        private Publication(Path target, Path generated, Path backup) {
            this.target = target;
            this.generated = generated;
            this.backup = backup;
        }
    }

    /** Публикует сгенерированные пакеты; при ошибке откатывает уже применённые изменения. */
    private static void publish(Path root, Path generated, Path backup, List<GenerationPlan> plans)
            throws IOException {
        List<Publication> changes = new ArrayList<>();
        try {
            for (GenerationPlan plan : plans) {
                Path relative = Path.of(plan.packageName().replace('.', '/'));
                Publication change = new Publication(root.resolve(relative),
                        generated.resolve(relative), backup.resolve(relative));
                validateTarget(root, change.target);
                changes.add(change);
                Files.createDirectories(change.target.getParent());
                if (Files.exists(change.target)) {
                    Files.createDirectories(change.backup.getParent());
                    Files.move(change.target, change.backup);
                    change.originalMoved = true;
                }
                Files.move(change.generated, change.target);
                change.installed = true;
            }
        } catch (IOException | RuntimeException error) {
            for (int index = changes.size() - 1; index >= 0; index--) {
                Publication change = changes.get(index);
                try {
                    if (change.installed) Files.move(change.target, change.generated);
                    if (change.originalMoved) Files.move(change.backup, change.target);
                } catch (IOException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
            }
            throw error;
        }
    }

    /** Проверяет корректность имени Java-пакета. */
    private static void validatePackage(String packageName) {
        if (!packageName.matches("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*")) {
            throw new IllegalArgumentException("Некорректное имя пакета: " + packageName);
        }
    }

    /** Проверяет, что путь пакета лежит внутри каталога генерации и не проходит через симлинки. */
    private static void validateTarget(Path root, Path target) {
        if (target.equals(root) || !target.normalize().startsWith(root)) {
            throw new IllegalArgumentException("Пакет находится вне каталога генерации: " + target);
        }
        Path cursor = root;
        if (Files.isSymbolicLink(cursor)) {
            throw new IllegalArgumentException("Каталог генерации не должен быть символической ссылкой: " + cursor);
        }
        for (Path part : root.relativize(target)) {
            cursor = cursor.resolve(part);
            if (Files.isSymbolicLink(cursor)) {
                throw new IllegalArgumentException("Путь пакета содержит символическую ссылку: " + cursor);
            }
            if (Files.exists(cursor) && !Files.isDirectory(cursor)) {
                throw new IllegalArgumentException("Путь пакета занят файлом: " + cursor);
            }
        }
    }

    /** Определить список имён БД: из -Ddb (через запятую) либо ALL из файла кредов. */
    private static List<String> resolveDatabases(String dbArg) {
        Set<String> result = new LinkedHashSet<>();
        for (String part : dbArg.split(",")) {
            String name = part.trim().toUpperCase(Locale.ROOT);
            if (name.isEmpty()) continue;
            if (name.equals("ALL")) {
                result.addAll(findAllFromDotEnv());
            } else {
                if (!name.matches("[A-Z_][A-Z0-9_]*")) {
                    throw new IllegalArgumentException("Некорректное имя БД: " + name);
                }
                result.add(name);
            }
        }
        if (result.isEmpty()) {
            throw new IllegalStateException("Не задана ни одна БД. Используйте -Ddb=ИМЯ_БД[,...] или -Ddb=ALL.");
        }
        return new ArrayList<>(result);
    }

    /** Найти все БД по ключам DB_*_URL из файла текущего стенда. */
    private static Set<String> findAllFromDotEnv() {
        Pattern pattern = Pattern.compile("^DB_(.*)_URL$");
        Set<String> names = new LinkedHashSet<>();
        for (String key : CredentialResolver.readDotEnv().keySet()) {
            Matcher m = pattern.matcher(key);
            if (m.matches()) names.add(m.group(1));
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("Не найдено БД по ключам 'DB_*_URL'. Проверьте файл кредов и -DSTAND.");
        }
        return names;
    }

    /** Креды БД по ключу DB_&lt;ИМЯ&gt;_&lt;ПАРАМЕТР&gt; из файла текущего стенда. */
    private static String credential(String kind, String db) {
        String key = "DB_" + db.toUpperCase(Locale.ROOT) + "_" + kind.toUpperCase(Locale.ROOT);
        String value = CredentialResolver.dbCredential(db, kind);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("❌ Кред БД не найден: " + key + " (стенд " + Stand.get().getName()
                    + "). Проверьте файл кредов, -D или окружение.");
        }
        return value.trim();
    }

    /** Первое непустое значение из списка, иначе null. */
    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    /** Удаляет только временный каталог, созданный текущим запуском. */
    private static void deleteStaging(Path outputRoot, Path staging) throws IOException {
        if (!staging.getParent().equals(outputRoot) ||
                !staging.getFileName().toString().startsWith(".jooq-stage-")) {
            throw new IllegalArgumentException("Отказ от очистки постороннего каталога: " + staging);
        }
        List<Path> files;
        try (var stream = Files.walk(staging)) {
            files = stream.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path file : files) Files.deleteIfExists(file);
    }
}
