package da.gov.ru.ui.base;

import com.microsoft.playwright.Page;

/** Базовый класс UI-объектов: хранит страницу и себя для fluent-цепочек. */
public abstract class Core<T extends Core<T>> implements CoreOperations<T> {
    protected Page page;
    @SuppressWarnings("unchecked")
    protected final T self = (T) this;

    public Core(Page page) {
        this.page = page;
    }

    @Override
    public Page page() {
        return page;
    }

    @Override
    public T self() {
        return self;
    }
}
