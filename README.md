# QA Core Library

Библиотека для автоматизации тестирования: UI-тесты на базе Playwright, API-тесты на RestAssured и работа с базами данных (jOOQ / HikariCP).

<hr>
<details>
<summary><strong>🔧 ТРЕБОВАНИЯ</strong></summary>

- **Java 21** или выше
- **Maven 3.6+**
- **JUnit 5**
</details>
<hr>

<details>
<summary><strong>🔗 ПОДКЛЮЧЕНИЕ</strong></summary>

### 1. Версии зависимостей
Родительский POM `digital-platform-parent` больше не используется. Все версии зависимостей и плагинов зафиксированы в `pom.xml` самого `qa-core`, поэтому отдельный родительский POM подключать не нужно.

### 2. Свойства проекта
```xml
<properties>
    <!-- Каталог, в который генерируются jOOQ-классы (папка gen внутри него) -->
    <dbGenDir>src/test/java/common/db</dbGenDir>
    <!-- Сколько раз surefire перезапускает упавший тест -->
    <rerun.failing.tests.count>1</rerun.failing.tests.count>
</properties>
```

### 3. Зависимость QA Core
```xml
<dependencies>
    <dependency>
        <groupId>ru.da.gov</groupId>
        <artifactId>qa-core</artifactId>
        <version>1.0.0</version>
    </dependency>
</dependencies>
```

Транзитивные зависимости, которые подтянутся в проекте потребителе (scope `compile`):

| Библиотека | Для чего |
|---|---|
| JUnit 5, Allure (`allure-junit5`, `allure-rest-assured`) | тесты и отчётность |
| Playwright | UI-тесты |
| RestAssured, `json-schema-validator` | API-тесты и проверки ответов |
| AssertJ | проверки в тестах (`assertThat`) |
| Jackson (`annotations`, `databind`, `jsr310`) | DTO, JSON, даты |
| jOOQ, jOOQ-codegen, PostgreSQL JDBC, HikariCP | работа с БД и генерация классов |
| DataFaker, Awaitility | тестовые данные и ожидания |
| Lombok, SLF4J, Logback | код и логирование |
| OWNER (`org.aeonbits.owner:owner`) | типобезопасное чтение стандартных ключей конфигурации и значений по умолчанию |

Дополнительно в рантайм проекта-потребителя попадут `junit-jupiter-engine`, `junit-platform-engine` и `junit-platform-launcher` (scope `runtime` из `junit-jupiter` и `allure-junit5`) — без них JUnit 5 тесты не запускаются.
### 4. Плагины сборки
```xml
<build>
    <plugins>
        
        <!-- Генерация Allure-отчёта из результатов тестов: mvn allure:report -->
        <plugin>
            <groupId>io.qameta.allure</groupId>
            <artifactId>allure-maven</artifactId>
            <configuration>
                <resultsDirectory>${project.build.directory}/allure-results</resultsDirectory>
                <reportDirectory>${project.build.directory}/allure-report</reportDirectory>
            </configuration>
        </plugin>

        <!-- AspectJ -->
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-surefire-plugin</artifactId>
            <version>${maven-surefire-plugin.version}</version>
            <configuration>
                <rerunFailingTestsCount>${rerun.failing.tests.count}</rerunFailingTestsCount>
                <argLine>
                    -javaagent:"${settings.localRepository}/org/aspectj/aspectjweaver/${aspectj.version}/aspectjweaver-${aspectj.version}.jar"
                    -Dfile.encoding=UTF-8
                    -Dconsole.encoding=UTF-8
                    -Dstdout.encoding=UTF-8
                    -Dstderr.encoding=UTF-8
                </argLine>
                <encoding>UTF-8</encoding>
            </configuration>
            <dependencies>
                <dependency>
                    <groupId>org.aspectj</groupId>
                    <artifactId>aspectjweaver</artifactId>
                    <version>${aspectj.version}</version>
                </dependency>
            </dependencies>
        </plugin>

        <!-- Очищает папку allure-results перед прогоном и выводит сообщение -->
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-antrun-plugin</artifactId>
            <executions>
                <execution>
                    <id>clean-allure-results</id>
                    <phase>initialize</phase>
                    <goals><goal>run</goal></goals>
                    <configuration>
                        <target>
                            <delete dir="${project.build.directory}/allure-results" quiet="true"/>
                            <echo message="[allure] Папка target/allure-results очищена"/>
                        </target>
                    </configuration>
                </execution>
            </executions>
        </plugin>
        
    </plugins>
</build>
```

### 5. Профили запуска
Профили: ui, api, all (Позволяют запускать отдельно UI, API или ВСЕ тесты сразу)
<br>
Профиль: codegen (Позволяет генерировать jOOQ классы)

```xml
<profiles>

    <!-- Все тесты (активен по умолчанию): mvn test -->
    <profile>
        <id>all</id>
        <activation>
            <activeByDefault>true</activeByDefault>
        </activation>
        <build>
            <plugins>
                <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-surefire-plugin</artifactId>
                    <configuration>
                        <includes>
                            <include>**/*Test.java</include>
                        </includes>
                    </configuration>
                </plugin>
            </plugins>
        </build>
    </profile>

    <!-- Только UI тесты: mvn test -Pui -->
    <profile>
        <id>ui</id>
        <build>
            <plugins>
                <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-surefire-plugin</artifactId>
                    <configuration>
                        <includes>
                            <include>**/ui/tests/**/*Test.java</include>
                        </includes>
                    </configuration>
                </plugin>
            </plugins>
        </build>
    </profile>

    <!-- Только API тесты: mvn test -Papi -->
    <profile>
        <id>api</id>
        <build>
            <plugins>
                <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-surefire-plugin</artifactId>
                    <configuration>
                        <includes>
                            <include>**/api/tests/**/*Test.java</include>
                        </includes>
                    </configuration>
                </plugin>
            </plugins>
        </build>
    </profile>

    <!-- Генерация jOOQ классов -->
    <profile>
        <id>codegen</id>
        <build>
            <plugins>
                <plugin>
                    <groupId>org.codehaus.mojo</groupId>
                    <artifactId>exec-maven-plugin</artifactId>
                    <version>3.3.0</version>
                    <executions>
                        <execution>
                            <phase>generate-sources</phase>
                            <goals><goal>java</goal></goals>
                        </execution>
                    </executions>
                    <configuration>
                        <mainClass>da.gov.ru.codegen.JooqCodegen</mainClass>
                        <classpathScope>test</classpathScope>
                        <includeProjectDependencies>true</includeProjectDependencies>
                        <includePluginDependencies>true</includePluginDependencies>
                        <arguments>
                            <argument>${dbGenDir}</argument>
                        </arguments>
                    </configuration>
                </plugin>
            </plugins>
        </build>
    </profile>

</profiles>
```
</details>
<hr>

<details>
<summary><strong>⚙️ НАСТРОЙКА КОНФИГУРАЦИИ</strong></summary>

Конфигурация загружается автоматически при первом обращении к `TestConfigProvider.getConfig()`.
`PropertiesTestConfig` использует OWNER для приведения типов и значений по умолчанию; публичный контракт `TestConfig` и приоритет **-D > файл > default** не изменились.

### 1. Стандартные параметры

Создайте `config.properties` в `src/test/resources/`:

```properties
ui.base.url=https://example.com
api.base.url=https://api.example.com
browser=chromium
headless=true
timeout=30000
screenshot.enabled=true
screenshot.dir=target/screenshots
# Максимальное время создания BrowserContext и первой Page
browser.context.creation.timeout=60000
# Максимальное время этапа закрытия контекста/браузера или Driver
browser.cleanup.timeout=10000
interval=500
slow.motion=0
viewport.width=1920
viewport.height=1080
viewport.fullscreen=false
yandex.browser.path=C:\\Users\\User\\AppData\\Local\\Yandex\\YandexBrowser\\Application\\browser.exe
```

Все ключи можно задать и через `-D` (переопределяет файл).

### 2. Добавление своих параметров (в проекте-потребителе)

Отнаследуйтесь от `PropertiesTestConfig` и читайте свои ключи через `getProperty(key, default)` (приоритет: **-D > файл > default**):

```java
public class MyConfig extends PropertiesTestConfig {

    public int getMySize() {
        return Integer.parseInt(getProperty("my.conf.param", "0"));
    }
}
```

В `config.properties`:
```properties
my.conf.param=765
```

Подключите вместо стандартного конфига (до первого обращения к `getConfig()`):
```java
public abstract class MyBaseTest extends CoreUiBaseTest {
    @BeforeAll
    static void initConfig() {
        TestConfigProvider.setConfig(new MyConfig());
    }
}
```

Используйте:
```java
int size = TestConfigProvider.getConfig().getMySize();
```

> `getProperty` — `public`, поэтому работает и при наследовании, и при композиции (делегировании в `PropertiesTestConfig`). Если нужно полностью заменить чтение базовых настроек — реализуйте `TestConfig` полностью.

### 3. Выбор файла конфига

Приоритет выбора файла: **test.config.file > STAND > test.config.profile > config.properties**:

```bash
mvn test -Dtest.config.file=config-{standName}.properties   # 1. явный файл через -D
mvn test -DSTAND=qa-2                                    # 2. config-qa-2.properties
mvn test -Dtest.config.profile=qa-2                       # 3. совместимость со старым параметром
                                                        # 4. по умолчанию config.properties
```

`-DSTAND` выбирает и конфиг-файл (`config-<stand>.properties`), и файл кредов (`.env.<stand>`). Старый параметр `test.config.profile` выбирает только конфигурационный файл и используется, если `STAND` не задан. Пустые и неразрешённые значения вида `${env.STAND}` пропускаются.

### 4. Allure

Создайте `allure.properties` в `src/test/resources/`:

```properties
allure.results.directory=target/allure-results
```

### Приоритет значений

Для каждого ключа:
1. **Системное свойство** `-Dkey=...` (высший приоритет, удобно для CI)
2. **Значение из файла конфига**
3. **Значение по умолчанию** в коде (для необязательных)
</details>
<hr>

<details>
<summary><strong>🎭 UI ТЕСТИРОВАНИЕ</strong></summary>

### Иерархия классов

```
Core<T>                          # Содержит общие утилиты
  ├── CoreBasePage<T>                    # Базовый класс для страниц (Page Object)
  └── CoreBaseComponent<T>               # Базовый класс для компонентов
```

### Жизненный цикл Playwright

**Схема по потокам (параллельный запуск):**

```
JUnit прогон
│
├── worker-поток #1 ──────────────────────────────────────────────
│   PlaywrightSession #1          (1 на поток, весь прогон)
│     ├── Playwright              (создан 1 раз)
│     ├── Browser                 (создан 1 раз)
│     │
│     ├── Тест A → BrowserContext + Page   (новые на тест)
│     ├── Тест B → BrowserContext + Page   (новые на тест)
│     └── Тест C → BrowserContext + Page   (новые на тест)
│
├── worker-поток #2 ──────────────────────────────────────────────
│   PlaywrightSession #2          (1 на поток, весь прогон)
│     ├── Playwright              (создан 1 раз)
│     ├── Browser                 (создан 1 раз)
│     │
│     ├── Тест D → BrowserContext + Page   (новые на тест)
│     └── Тест E → BrowserContext + Page   (новые на тест)
│
└── конец прогона ────────────────────────────────────────────────
    PlaywrightExtension → closeAllSessions()
      для каждой сессии: context.close() → browser.close() → playwright.close()
```

**Иерархия владения:** `Playwright + Browser` — на worker-поток (переиспользуются между тестами потока), `BrowserContext + Page` — на один тест.

**Порядок вызовов:**

```
СТАРТ ПРОГОНА
  └─ root Store → registerShutdownHook()   (регистрирует уборку сессий в конце прогона)

ДЛЯ КАЖДОГО ТЕСТА (поток T):
  1. beforeEach()  ← ДО пользовательских @BeforeEach
     ├─ registerShutdownHook()      (кладёт Closeable в root Store: JUnit вызовет close() в конце прогона, один раз)
     ├─ TestContext.clear()         (чистит ThreadLocal прошлого теста)
     ├─ getOrCreateThreadSession()  (создаёт/проверяет Playwright + Browser потока)
     ├─ session.closeContext()      (закрывает контекст предыдущего теста)
     ├─ provideContextOptions()     (выбирает options: аннотация > провайдер > пустые)
     ├─ addNewContext()             (newContext + newPage + setDefaultTimeout)
     └─ THREAD_SESSION.set(session) (сохраняет сессию в текущем потоке)
  2. @BeforeEach пользователя → captureSession(session)  (из resolveParameter, кладёт в поле теста)
  3. @Test → supportsParameter() / resolveParameter()     (внедряет Session | Page | BrowserContext | TestContext)
  4. @AfterEach пользователя → shutdown()                 (только лог, контекст ещё открыт)
  5. TestWatcher → testFailed()                           (скриншоты вкладок в Allure)
     testSuccessful() / testAborted() / testDisabled()    (только логи; disabled — без beforeEach)
  6. след. beforeEach() → session.closeContext()          (закрывает контекст этого теста)

КОНЕЦ ПРОГОНА
  └─ Store.close()            (JUnit закрывает root Store)
     → ShutdownHook.close()   (вызывает closeAllSessions)
     → closeAllSessions()     (закрывает Browser + Playwright ВСЕХ потоков)
```

### Создание тестового класса

Требуется наследоваться от `da.gov.ru.ui.base.CoreUiBaseTest`:

```java
package your.project.tests;

import da.gov.ru.ui.base.CoreUiBaseTest;
import your.project.pages.HomePage;
import org.junit.jupiter.api.Test;

public class HomePageTest extends CoreUiBaseTest {

    @Test
    public void testHomePage() {
        HomePage homePage = openPage("/", HomePage.class);
        homePage.verifyPageLoaded();
    }
}
```

### Контекст с авторизацией через storageState

Чтобы контекст сразу создавался авторизованным, базовый класс проекта может
реализовать `BrowserContextOptionsProvider`. Provider вызывается до единственного
`Browser.newContext()` для каждого теста:

```java
import com.microsoft.playwright.Browser;
import da.gov.ru.ui.base.CoreUiBaseTest;
import da.gov.ru.ui.browser.BrowserContextOptionsProvider;
import org.junit.jupiter.api.extension.ExtensionContext;

public abstract class UiBaseTest extends CoreUiBaseTest
        implements BrowserContextOptionsProvider {

    @Override
    public Browser.NewContextOptions provideContextOptions(ExtensionContext context) {
        // Под внутренним AUTH_LOCK только проверяется/обновляется общий state.
        AuthSnapshot auth = UiAuthSessionManager.ensureStorageState();

        // newContext() будет вызван qa-core уже после выхода из AUTH_LOCK.
        return new Browser.NewContextOptions()
                .setIgnoreHTTPSErrors(true)
                .setStorageStatePath(auth.storageStatePath());
    }
}
```

Если менять базовый класс неудобно, provider можно зарегистрировать аннотацией:

```java
@UseBrowserContextOptions(ProjectContextOptionsProvider.class)
public class HomePageTest extends CoreUiBaseTest {
}
```

`PlaywrightManager.setCustomContext()` оставлен только для временной обратной
совместимости и помечен deprecated. Его не следует вызывать из `@BeforeEach`.

### Создание Page класса
Требуется создать класс страницы и наследоваться от `CoreBasePage`:

При обновлении замените в проекте-потребителе `BaseCore`, `BasePage`, `BaseComponent` на `Core`, `CoreBasePage`, `CoreBaseComponent` соответственно и пересоберите проект. Адаптеров со старыми именами нет.

```java
package your.project.pages;

import com.microsoft.playwright.Page;
import da.gov.ru.ui.base.CoreBasePage;
import da.gov.ru.ui.utils.PageInfo;
import io.qameta.allure.Step;

@PageInfo(title = "Главная страница")
public class HomePage extends CoreBasePage<HomePage> {

    public HomePage(Page page) {
        super(page);
    }

    @Override
    public void checkLoaded() {
        // Проверка, что страница загрузилась
        // Например, проверка наличия ключевого элемента
    }

    @Step("Проверить заголовок страницы")
    public HomePage verifyPageLoaded() {
        // Ваша логика проверки
        return this;
    }
}
```

### Работа с компонентами
Требуется создать класс компонента и наследоваться от `CoreBaseComponent`:

```java
package your.project.components;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import da.gov.ru.ui.base.CoreBaseComponent;

public class HeaderComponent extends CoreBaseComponent<HeaderComponent> {

    private final Locator loginButton;

    public HeaderComponent(Page page) {
        super(page, "header"); // rootSelector для компонента
        this.loginButton = page.locator("button.login");
    }

    public void clickLogin() {
        loginButton.click();
    }
}
```

#### Как добавлять компоненты на страницы:
```java
@PageInfo(title = "Главная страница")
public class HomePage extends CoreBasePage<HomePage> {
    // Объявляем компонент как поле класса
    protected HeaderComponent headerComponent;

    public HomePage(Page page) {
        super(page);
        // Инициализируем компонент
        headerComponent = new HeaderComponent(page);
    }

    // Создаем метод для работы с компонентом через функциональный интерфейс
    // Использует шаблон Fluent Interface для цепочки вызовов
    public HomePage header(Consumer<HeaderComponent> action) {
        action.accept(headerComponent);
        return this;
    }

    @Override
    public void checkLoaded() {
        // Проверка, что страница загрузилась
        // Например, проверка наличия ключевого элемента
    }

    @Step("Проверить заголовок страницы")
    public HomePage verifyPageLoaded() {
        // Ваша логика проверки
        return this;
    }
}
```

#### Как использовать компоненты в тестах:
```java
// ПРИМЕР 1:
@Test
public void test1() {
    // 1. Метод авторизации
    login("user1")
        // 2. Выбор магазина (возвращает страницу)        
        .selectStore("Магазин1")
        // 3. Переход на главную страницу
    .goToPage(HomePage.class)
        // 4. Взаимодействие с компонентом headerComponent
        // Используем лямбда-выражение для передачи действий
        .header(header -> { header // Внутри лямбды имеем доступ к объекту headerComponent
            .clickLogin(); // Вызываем метод компонента  
        })
        // 5. Проверка загрузки страницы (метод HomePage)
        .verifyPageLoaded();
}

// ПРИМЕР 2: Несколько компонентов в одном тесте
@Test
public void test2() {
    login("user1")
        .selectStore("Магазин1")
    .goToPage(HomePage.class)
        // Взаимодействие с хедером
        .header(header -> { header
            .verifyLogoVisible()
            .clickUserMenu()
            .verifyUserName("Иван Иванов");
        })
        // Взаимодействие с левой панелью
        .leftSection(left -> { left
            .selectCategory("Электроника")
            .applyPriceFilter(1000, 5000)
            .verifyFiltersApplied();
        })
        // Взаимодействие с правой панелью
        .rightSection(right -> { right
            .verifyProductsCount(15)
            .selectProduct(0)
            .verifyProductDetails();
        });
}
```

### Работа с элементами
Библиотека предоставляет удобные методы для работы с элементами страницы, которые располагаются в `Core`

| Метод | Описание | Доступ |
|-------|----------|--------|
| `getElement(String locator)` | Получить элемент по локатору с ожиданием видимости | `protected` |
| `getElement(Locator parent, String locator)` | Получить элемент внутри родителя с ожиданием видимости | `protected` |
| `getElementNoWait(String xpath)` | Получить элемент по XPath без ожидания видимости | `protected` |
| `getElementNoWait(Locator parent, String xpath)` | Получить элемент внутри родителя по XPath без ожидания видимости | `protected` |
| `getList(String locator)` | Получить список элементов | `protected` |
| `checkListIsEmpty(String locator)` | Проверить что список пуст | `protected` |
| `compareValues(T actual, T expected, String msg)` | Сравнить два значения с кастомным сообщением | `static public` |
| `fetchListItemEqualsText(String listLocator, String text)` | Найти в списке элемент с точным совпадением текста | `public` |
| `fetchListItemContainsText(String listLocator, String text)` | Найти в списке элемент содержащий текст | `public` |
| `clickOnListItemEqualsText(String listLocator, String text)` | Кликнуть на элемент списка с точным совпадением текста | `public` |
| `clickOnListItemContainsText(String listLocator, String text)` | Кликнуть на элемент списка содержащий текст | `public` |
| `checkContextValuesIsEquals(String v1, String v2)` | Проверить что два значения равны (chainable) | `public` |
| `checkContextValuesIsNotEquals(String v1, String v2)` | Проверить что два значения не равны (chainable) | `public` |

### Использование TestContext

Для хранения данных между шагами теста используйте `TestContext`:

```java
import da.gov.ru.ui.context.TestContext;

@Test
public void testWithContext() {
    // Сохранение значения
    TestContext.put("userId", "12345");

    // Получение значения
    String userId = TestContext.get("userId");

    // Очистка контекста (выполняется автоматически перед каждым тестом)
}
```

### Внедрение зависимостей в методы тестов

`PlaywrightExtension` автоматически разрешает параметры тестов и методов (`@BeforeEach`/`@AfterEach`):

```java
import com.microsoft.playwright.Page;
import com.microsoft.playwright.BrowserContext;
import da.gov.ru.ui.browser.PlaywrightSession;

@Test
public void testWithInjection(Page page, BrowserContext context, PlaywrightSession session) {
    page.navigate("/");                        // страница текущего теста
    context.setStorageState(...);              // контекст текущего теста
    String testId = session.getTestId();       // идентификатор сессии
}
```

Доступны типы: `PlaywrightSession`, `Page`, `BrowserContext`, `TestContext`.

`TestContext` использует данные текущего worker-потока. Условия в `WaitUtils.waitForCondition()`
и поиск элементов списка выполняются в этом же потоке. Условие должно завершаться
за ограниченное время: не помещайте внутрь бесконечные ожидания или операции без timeout.

### Авторизация через storage state (роли)

Передавайте cookies/localStorage роли через `BrowserContextOptionsProvider`, чтобы каждый тест сразу получал один окончательный контекст:

```java
import com.microsoft.playwright.Browser;
import da.gov.ru.ui.base.CoreUiBaseTest;
import da.gov.ru.ui.browser.BrowserContextOptionsProvider;
import org.junit.jupiter.api.extension.ExtensionContext;
import java.nio.file.Path;

public abstract class AdminUiBaseTest extends CoreUiBaseTest
        implements BrowserContextOptionsProvider {
    @Override
    public Browser.NewContextOptions provideContextOptions(ExtensionContext context) {
        return new Browser.NewContextOptions()
                .setStorageStatePath(Path.of("src/test/resources/states/admin.json"));
    }
}
```

Provider вызывается перед каждым тестом. Встроенного retry в qa-core нет; при повторном запуске через JUnit снова выполняется обычный lifecycle. Метод `setCustomContext()` сохранён как deprecated для временной совместимости и заменяет уже созданный контекст.

</details>
<hr>

<details>
<summary><strong>🗄️ БД</strong></summary>

### 1. В проекте создайте enum с БД

Создать файл `Databases.java`

```java
package your.project.config;

import da.gov.ru.db.DatabaseConfig;

public enum Databases implements DatabaseConfig {
    EVENT_PLANNING,
    DICTIONARY_SERVICE
}
```

### 2. Задать креды БД (url, username, password) в `.env`

Креды ищутся по ключу `DB_{ИМЯ_БД}_{ПАРАМЕТР}` **без суффикса стенда** в следующем порядке:
1. **Системное свойство** `-DDB_EVENT_PLANNING_PASSWORD=...`
2. **Переменная окружения** `DB_EVENT_PLANNING_PASSWORD=...`
3. **Файл кредов** в корне проекта-потребителя: `.env.<stand>` при `-DSTAND`, иначе `.env`

Стенд задаётся системным свойством `-DSTAND` (или переменной `STAND`) и определяет имя файла.
Например для `-DSTAND=qa-2` выберется файл `.env.qa-2`
```properties
DB_EVENT_PLANNING_URL=jdbc:postgresql://localhost:5432/audit-qa-2?currentSchema=event_planning
DB_EVENT_PLANNING_USER=postgres
DB_EVENT_PLANNING_PASSWORD=*****

DB_DICTIONARY_SERVICE_URL=jdbc:postgresql://localhost:5432/dictionary
DB_DICTIONARY_SERVICE_USER=postgres
DB_DICTIONARY_SERVICE_PASSWORD=*****
```

### 3. Использование в тесте
```java
import static your.project.config.Databases.EVENT_PLANNING;
import static da.gov.ru.db.DB.connect;
import static da.gov.ru.db.DB.close;
import static gen.event_planning.tables.RiskVersion.RISK_VERSION;
import static org.assertj.core.api.Assertions.assertThat;

@Test
void testSelect() {
    var results = connect(EVENT_PLANNING)
            .select(RISK_VERSION.ID)
            .from(RISK_VERSION)
            .where(RISK_VERSION.IS_DELETED.eq(false))
            .fetch();

    assertThat(results).withFailMessage("Нет записей в event_planning.risk_version").isNotEmpty();
    UUID id = results.getFirst().get(RISK_VERSION.ID);
}

@AfterEach
void tearDown() { close(EVENT_PLANNING); }
```

Соединения закрываются автоматически при завершении JVM. Можно также закрыть конкретную БД: `close(EVENT_PLANNING)` или все сразу: `closeAll()`.
<br>

### 4. Поддерживаемые БД

PostgreSQL, MySQL, H2, SQLite (определяется по URL автоматически).<br>
Из коробки включён только JDBC-драйвер PostgreSQL; для остальных БД добавьте драйвер в `pom.xml` проекта-потребителя.

### 5. Команды

| Назначение                                                                 | Команда |
|----------------------------------------------------------------------------|---|
| Одна БД, стенд по умолчанию (`dev`), классы в `src/test/java/gen/{имя_бд}` | `mvn generate-sources -Pcodegen -Ddb=EVENT_PLANNING` |
| Одна БД на конкретном стенде                                               | `mvn generate-sources -Pcodegen -Ddb=EVENT_PLANNING -DSTAND=qa-2` |
| Несколько БД                                                               | `mvn generate-sources -Pcodegen -Ddb=EVENT_PLANNING,DICTIONARY_SERVICE` |
| Все БД из `.env` на выбранном стенде                                       | `mvn generate-sources -Pcodegen -Ddb=ALL -DSTAND=qa-2` |
| Свой каталог генерации                                                     | `mvn generate-sources -Pcodegen -Ddb=EVENT_PLANNING -DSTAND=qa-2 -DdbGenDir=src/test/java/common/db` |

### 6. Параметры генерации

| Параметр | По умолчанию | Описание |
|---|---|---|
| `-Ddb` | `MAIN` | Имя БД или список через запятую; `ALL` — все БД из файла кредов |
| `-DSTAND` | `dev` | Стенд (`-DSTAND=qa-2` → читается `.env.qa-2`) |
| `-DdbGenDir` | `src/test/java` | Каталог, в котором лежит папка `gen` (в него кладутся сгенерированные классы) |
| `-Dpackage` | `gen` | Базовый пакет (имя папки `gen` и префикс пакета) |
| `-Dschema` | `db` в нижнем регистре | Входная схема (`inputSchema`) |
| `-Dincludes` | `schema\..*` | Маска включаемых объектов |
| `-Ddriver` | `org.postgresql.Driver` | JDBC-драйвер |

### 7. Генерация jOOQ классов

Перед тем как запустить автотесты требуется сгенерировать jOOQ классы таблиц.

| Описание | Команда |
|----------|---------|
| Одна БД, стенд dev | `mvn generate-sources -Pcodegen -Ddb=EVENT_PLANNING` |
| Конкретный стенд | `mvn generate-sources -Pcodegen -Ddb=EVENT_PLANNING -DSTAND=qa-2` |
| Все БД на выбранном стенде | `mvn generate-sources -Pcodegen -Ddb=ALL -DSTAND=qa-2` |
| Несколько конкретных БД | `mvn generate-sources -Pcodegen -Ddb=EVENT_PLANNING,DICTIONARY_SERVICE` |


</details>
<hr>

<details>
<summary><strong>👤 УЧЁТНЫЕ ЗАПИСИ</strong></summary>

Фреймворк задаёт простое правило: креды УЗ лежат в `.env`, а в коде они привязаны к enum потребителя.

### 1. Создать `.env` в корне проекта-потребителя
```properties
# УЗ админа
LOGIN_ADMIN=admin_user
PASS_ADMIN=secret
# УЗ обычного пользователя
LOGIN_VIEWER=viewer_user
PASS_VIEWER=secret2
```

### 1.1. Создать файлы стендов `.env.<stand>`

Если стенд **указан**, то будет читаться файл `.env.<stand>`
<br>
Если стенд **не указан**, то будет читаться файл `.env`

### 2. Создать UserEnum в проекте
По умолчанию суффикс должен совпадать с именем константы enum: `ADMIN("ADMIN")`
<br>
Если хочется, чтобы он отличался `ADMIN("MODULE_ADMIN")`, то нужно, чтобы enum реализовал `Accounts.EnvKey`:
```java
import da.gov.ru.config.Accounts;

public enum UserEnum implements Accounts.EnvKey {
    ADMIN("MODULE_ADMIN"),
    EXPERT1("EXPERT_RG00"),
    EXPERT2("EXPERT_RG01");

    private final String suffix;

    UserEnum(String suffix) {
        this.suffix = suffix;
    }

    @Override
    public String envSuffix() {
        return suffix;
    }
}
```

### 3. Получение кредов

```java
import da.gov.ru.config.Accounts;

Accounts.Credentials admin = Accounts.get(UserEnum.ADMIN);
String login = admin.login();
String password = admin.password();

String viewerLogin = Accounts.get(UserEnum.VIEWER).login();
```

`Accounts` ищет значения в том же порядке, что и `CredentialResolver`:
<br>
`-D` → переменные окружения → `.env.<stand>` (или `.env` без стенда).
<br>
Если ключ не задан или пустой, ошибка сразу скажет, какие именно `LOGIN_...` и `PASS_...` нужны.

</details>
<hr>

<details>
<summary><strong>▶️ ЗАПУСК</strong></summary>

| Команда | Описание |
|---|---|
| `mvn test` | Запустить все тесты |
| `mvn test -Pui` | Запустить только UI тесты |
| `mvn test -Papi` | Запустить только API тесты |
| `mvn allure:report` | Сгенерировать Allure-отчёт |
| `mvn allure:serve` | Открыть Allure-отчёт в браузере |
</details>
<br>

<!-- docs-source: repository=core; branch=feature/ECP-7327; commit=9c286ccd2ce7c3113c9d635bb311e4ef95f04def; tag=; path=README.md; dirty=true -->
