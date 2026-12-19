package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.BookStatus;
import com.synergy.bookshop.repo.BookOrderRepository;
import com.synergy.bookshop.repo.BookRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class BookService {

    private static final BigDecimal MAX_PRICE = new BigDecimal("1000000");
    private static final int MAX_STOCK = 100_000;

    private final BookRepository bookRepository;
    private final BookOrderRepository orderRepository;
    private final Clock clock;

    public BookService(BookRepository bookRepository, BookOrderRepository orderRepository, Clock clock) {
        this.bookRepository = bookRepository;
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    /**
     * Каталог с фильтрацией и сортировкой. Сортировка выполняется на уровне БД,
     * фильтрация — по небольшой выборке книг.
     *
     * @param includeArchived true для администратора (видны и снятые с продажи книги)
     */
    @Transactional(readOnly = true)
    public List<Book> findCatalog(boolean includeArchived, String search, String category,
                                  AvailabilityFilter availability, SortField sortField, boolean ascending) {
        Sort sort = buildSort(sortField == null ? SortField.CATEGORY : sortField, ascending);
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String categoryFilter = category == null ? "" : category.trim();
        AvailabilityFilter availabilityFilter = availability == null ? AvailabilityFilter.ALL : availability;

        return bookRepository.findAll(sort).stream()
                .filter(book -> includeArchived || book.isVisibleInStore())
                .filter(book -> categoryFilter.isEmpty() || book.getCategory().equalsIgnoreCase(categoryFilter))
                .filter(book -> matchesAvailability(book, availabilityFilter))
                .filter(book -> matchesSearch(book, query))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> findCategories(boolean includeArchived) {
        return bookRepository.findAll().stream()
                .filter(book -> includeArchived || book.isVisibleInStore())
                .map(Book::getCategory)
                .filter(Objects::nonNull)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Book> findAllForAdmin() {
        return bookRepository.findAll(Sort.by(Sort.Direction.ASC, "title"));
    }

    @Transactional(readOnly = true)
    public Book getBook(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Книга не найдена."));
    }

    /**
     * Создаёт или обновляет книгу. Форма приходит как отдельный (detached) объект:
     * id == null — новая книга, иначе обновляются поля существующей записи.
     */
    @Transactional
    public Book saveBook(Book form) {
        BookData data = validateAndNormalize(form);
        Book target;
        if (form.getId() == null) {
            target = new Book();
        } else {
            target = bookRepository.findById(form.getId())
                    .orElseThrow(() -> new BusinessException("Редактируемая книга не найдена."));
        }
        target.setTitle(data.title());
        target.setAuthor(data.author());
        target.setCategory(data.category());
        target.setYearWritten(data.yearWritten());
        target.setDescription(data.description());
        target.setPrice(data.price());
        target.setRentalPricePerMonth(data.rentalPricePerMonth());
        target.setStock(data.stock());
        target.setStatus(data.status());
        target.setAvailableForSale(data.availableForSale());
        target.setAvailableForRent(data.availableForRent());
        return bookRepository.saveAndFlush(target);
    }

    /**
     * Удалить можно только книгу без заказов; иначе ссылочная целостность БД
     * будет нарушена. Для книг с историей продаж используйте статус «Снята с продажи».
     */
    @Transactional
    public void deleteBook(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Книга не найдена."));
        if (orderRepository.existsByBookId(id)) {
            throw new BusinessException("Нельзя удалить книгу «" + book.getTitle()
                    + "»: по ней уже есть заказы. Снимите её с продажи — она исчезнет из каталога, "
                    + "а история заказов сохранится.");
        }
        bookRepository.delete(book);
    }

    private boolean matchesAvailability(Book book, AvailabilityFilter filter) {
        return switch (filter) {
            case ALL -> true;
            case IN_STOCK -> book.isInStock();
            case FOR_SALE -> book.isPurchasable();
            case FOR_RENT -> book.isRentable();
        };
    }

    private boolean matchesSearch(Book book, String lowerQuery) {
        if (lowerQuery.isEmpty()) {
            return true;
        }
        return containsIgnoreCase(book.getTitle(), lowerQuery)
                || containsIgnoreCase(book.getAuthor(), lowerQuery)
                || containsIgnoreCase(book.getCategory(), lowerQuery)
                || containsIgnoreCase(book.getDescription(), lowerQuery);
    }

    private boolean containsIgnoreCase(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    private Sort buildSort(SortField field, boolean ascending) {
        Sort.Direction direction = ascending ? Sort.Direction.ASC : Sort.Direction.DESC;
        return switch (field) {
            case CATEGORY -> Sort.by(direction, "category")
                    .and(Sort.by(Sort.Direction.ASC, "author"))
                    .and(Sort.by(Sort.Direction.ASC, "title"));
            case AUTHOR -> Sort.by(direction, "author")
                    .and(Sort.by(Sort.Direction.ASC, "yearWritten"))
                    .and(Sort.by(Sort.Direction.ASC, "title"));
            case YEAR -> Sort.by(direction, "yearWritten")
                    .and(Sort.by(Sort.Direction.ASC, "title"));
            case TITLE -> Sort.by(direction, "title");
            case PRICE -> Sort.by(direction, "price")
                    .and(Sort.by(Sort.Direction.ASC, "title"));
        };
    }

    private BookData validateAndNormalize(Book form) {
        if (form == null) {
            throw new BusinessException("Нет данных книги для сохранения.");
        }
        String title = clean(form.getTitle());
        if (title.isEmpty() || title.length() > 200) {
            throw new BusinessException("Укажите название книги (от 1 до 200 символов).");
        }
        String author = clean(form.getAuthor());
        if (author.isEmpty() || author.length() > 150) {
            throw new BusinessException("Укажите автора книги (от 1 до 150 символов).");
        }
        String category = clean(form.getCategory());
        if (category.isEmpty() || category.length() > 80) {
            throw new BusinessException("Укажите категорию (от 1 до 80 символов).");
        }
        String description = clean(form.getDescription());
        if (description.length() < 10 || description.length() > 4000) {
            throw new BusinessException("Добавьте описание книги (от 10 до 4000 символов).");
        }
        int currentYear = Year.now(clock).getValue();
        if (form.getYearWritten() == null || form.getYearWritten() < 1 || form.getYearWritten() > currentYear) {
            throw new BusinessException("Год написания должен быть в диапазоне от 1 до " + currentYear + ".");
        }
        BigDecimal price = normalizeMoney(form.getPrice(), "Цена покупки");
        BigDecimal rentalPrice = normalizeMoney(form.getRentalPricePerMonth(), "Стоимость аренды за месяц");
        if (form.getStock() < 0 || form.getStock() > MAX_STOCK) {
            throw new BusinessException("Количество экземпляров должно быть от 0 до " + MAX_STOCK + ".");
        }
        if (form.getStatus() == null) {
            throw new BusinessException("Выберите статус книги.");
        }
        if (!form.isAvailableForSale() && !form.isAvailableForRent()) {
            throw new BusinessException("Книга должна быть доступна хотя бы для покупки или аренды. "
                    + "Чтобы полностью скрыть её из каталога, выберите статус «Снята с продажи».");
        }
        return new BookData(title, author, category, form.getYearWritten(), description, price, rentalPrice,
                form.getStock(), form.getStatus(), form.isAvailableForSale(), form.isAvailableForRent());
    }

    private BigDecimal normalizeMoney(BigDecimal value, String fieldTitle) {
        if (value == null) {
            throw new BusinessException(fieldTitle + ": укажите сумму.");
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(fieldTitle + " должна быть больше нуля.");
        }
        if (value.compareTo(MAX_PRICE) > 0) {
            throw new BusinessException(fieldTitle + " не может превышать " + MAX_PRICE.toPlainString() + " ₽.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private record BookData(String title, String author, String category, Integer yearWritten, String description,
                            BigDecimal price, BigDecimal rentalPricePerMonth, int stock, BookStatus status,
                            boolean availableForSale, boolean availableForRent) {
    }
}
