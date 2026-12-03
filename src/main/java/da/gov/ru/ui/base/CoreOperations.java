package da.gov.ru.ui.base;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import da.gov.ru.ui.utils.WaitUtils;
import org.assertj.core.api.Assertions;
import org.awaitility.core.ConditionTimeoutException;

import java.time.Duration;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static org.awaitility.Awaitility.await;

/**
 * UI-операции наследников {@link Core}: локаторы, списки и проверки.
 * <p>
 * Все методы — {@code default}, поэтому наследникам достаточно реализовать
 * {@link #page()} и {@link #self()}; вызывать методы можно как раньше, без delegate-обёрток.
 */
public interface CoreOperations<T> {

    /** Страница, с которой работают локаторы. */
    Page page();

    /** Текущий объект для fluent-цепочек. */
    T self();

    default Locator getElement(String locator) {
        Locator element = page().locator(locator);
        try {
            WaitUtils.waitForElementVisible(element);
        } catch (PlaywrightException e) {
            throw new IllegalStateException(
                    "Элемент не появился за " + WaitUtils.getTimeout() + " мс. Локатор: " + locator, e);
        }
        return element;
    }

    default Locator getElement(Locator parent, String locator) {
        Locator element = parent.locator(locator);
        try {
            WaitUtils.waitForElementVisible(element);
        } catch (PlaywrightException e) {
            throw new IllegalStateException(

                    "Элемент не появился за " + WaitUtils.getTimeout() + " мс." +
                    "\nЛокатор: " + locator
                    + (parent == page() ? "" : "\nРодитель: " + selector(element)), e);
        }
        return element;
    }

    default Locator getElementNoWait(String xpath) {
        return page().locator(xpath);
    }

    default Locator getElementNoWait(Locator parent, String xpath) {
        return parent.locator(xpath);
    }

    default List<Locator> getList(String locator) {
        Locator list = page().locator(locator);
        try {
            WaitUtils.waitForElementVisible(list.first());
            return list.all();
        } catch (PlaywrightException e) {
            throw new IllegalStateException("Список не найден по локатору: " + locator, e);
        }
    }

    default void checkListIsEmpty(String locator) {
        Assertions.assertThat(page().locator(locator).all().size())
                .withFailMessage("Список не пустой")
                .isEqualTo(0);
    }

    default <V> void compareValues(V actualValue, V expectedValue, String errorMessage) {
        Assertions.assertThat(actualValue)
                .withFailMessage(errorMessage +
                        "\nОжидалось:\n" + expectedValue + "\n" +
                        "Фактическое значение:\n" + actualValue)
                .isEqualTo(expectedValue);
    }

    default Locator fetchListItemEqualsText(String listLocator, String text) {
        return fetchListItem(
                listLocator,
                itemText -> itemText.equals(text),
                "В списке не найден элемент с текстом \"" + text + "\""
        );
    }

    default Locator fetchListItemContainsText(String listLocator, String text) {
        return fetchListItem(
                listLocator,
                itemText -> itemText.contains(text),
                "В списке не найден элемент содержащий текст \"" + text + "\""
        );
    }

    private Locator fetchListItem(String listLocator,
                                  Predicate<String> matcher,
                                  String errorMessage) {
        Supplier<Locator> supplier = () -> getList(listLocator).stream()
                .filter(item -> matcher.test(item.textContent().trim()))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException(errorMessage));

        try {
            return await()
                    .pollInSameThread()
                    .atMost(Duration.ofMillis(WaitUtils.getTimeout()))
                    .pollInterval(Duration.ofMillis(WaitUtils.getInterval()))
                    .until(() -> {
                        try {
                            return supplier.get();
                        } catch (NoSuchElementException | IllegalStateException e) {
                            return null;
                        }
                    }, Objects::nonNull);
        } catch (ConditionTimeoutException e) {
            throw new IllegalStateException(errorMessage, e);
        }
    }

    default void clickOnListItemEqualsText(String listLocator, String text) {
        fetchListItemEqualsText(listLocator, text).click();
    }

    default void clickOnListItemContainsText(String listLocator, String text) {
        fetchListItemContainsText(listLocator, text).click();
    }

    default T checkContextValuesIsEquals(String value1, String value2) {
        Assertions.assertThat(value1)
                .withFailMessage("\nПеременные контекста не равны:\nvalue 1:\n" + value1 + "\nvalue 2:\n" + value2)
                .isEqualTo(value2);

        return self();
    }

    default T checkContextValuesIsNotEquals(String value1, String value2) {
        Assertions.assertThat(value1)
                .withFailMessage("\nПеременные контекста равны:\nvalue 1:\n" + value1 + "\nvalue 2:\n" + value2)
                .isNotEqualTo(value2);

        return self();
    }

    private String selector(Locator locator) {
        String string = locator.toString();
        return string.startsWith("Locator@") ? string.substring("Locator@".length()) : string;
    }
}
