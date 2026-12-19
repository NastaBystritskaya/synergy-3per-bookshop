package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.BookStatus;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.repo.BookRepository;
import com.synergy.bookshop.support.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class BookServiceTest {

    @Autowired
    private BookService bookService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private AuthService authService;

    @Autowired
    private BookRepository bookRepository;

    @Test
    void catalogIsSortedByCategoryAuthorYearTitleAndPrice() {
        bookRepository.saveAllAndFlush(List.of(
                TestData.book("Gamma", "Charlie", "Beta", 2001, "500.00", "150.00", 3, BookStatus.AVAILABLE, true, true),
                TestData.book("Alpha", "Alice", "Alpha", 1999, "300.00", "100.00", 3, BookStatus.AVAILABLE, true, true),
                TestData.book("Beta", "Bob", "Alpha", 2010, "400.00", "120.00", 3, BookStatus.AVAILABLE, true, true),
                TestData.book("Delta", "Bob", "Alpha", 2005, "200.00", "90.00", 3, BookStatus.AVAILABLE, true, true)
        ));

        // Внутри категории книги дополнительно упорядочены по автору (по возрастанию), затем по названию.
        assertThat(titles(SortField.CATEGORY, true)).containsExactly("Alpha", "Beta", "Delta", "Gamma");
        assertThat(titles(SortField.CATEGORY, false)).containsExactly("Gamma", "Alpha", "Beta", "Delta");

        assertThat(titles(SortField.AUTHOR, true)).containsExactly("Alpha", "Delta", "Beta", "Gamma");
        assertThat(titles(SortField.AUTHOR, false)).containsExactly("Gamma", "Delta", "Beta", "Alpha");

        assertThat(titles(SortField.YEAR, true)).containsExactly("Alpha", "Gamma", "Delta", "Beta");
        assertThat(titles(SortField.YEAR, false)).containsExactly("Beta", "Delta", "Gamma", "Alpha");

        assertThat(titles(SortField.TITLE, true)).containsExactly("Alpha", "Beta", "Delta", "Gamma");
        assertThat(titles(SortField.TITLE, false)).containsExactly("Gamma", "Delta", "Beta", "Alpha");

        assertThat(titles(SortField.PRICE, true)).containsExactly("Delta", "Alpha", "Beta", "Gamma");
        assertThat(titles(SortField.PRICE, false)).containsExactly("Gamma", "Beta", "Alpha", "Delta");
    }

    @Test
    void catalogFiltersBySearchCategoryAvailabilityAndHidesArchivedFromReaders() {
        bookRepository.saveAllAndFlush(List.of(
                TestData.book("Alpha", "Author One", "AlphaCat", 2000, "100.00", "50.00", 2, BookStatus.AVAILABLE, true, true),
                TestData.book("Beta", "Author Two", "BetaCat", 2001, "200.00", "60.00", 1, BookStatus.AVAILABLE, true, false),
                TestData.book("Gamma", "Author Three", "BetaCat", 2002, "300.00", "70.00", 3, BookStatus.AVAILABLE, false, true),
                TestData.book("Delta", "Author Four", "GammaCat", 2003, "400.00", "80.00", 4, BookStatus.COMING_SOON, true, true),
                TestData.book("Epsilon", "Author Five", "GammaCat", 2004, "500.00", "90.00", 5, BookStatus.DISCONTINUED, true, true),
                TestData.book("Zeta", "Author Six", "AlphaCat", 2005, "600.00", "100.00", 0, BookStatus.AVAILABLE, true, true)
        ));

        // Читатель не видит снятую с продажи книгу, администратор — видит.
        assertThat(titles(false, null, null, AvailabilityFilter.ALL)).containsExactlyInAnyOrder(
                "Alpha", "Beta", "Gamma", "Delta", "Zeta");
        assertThat(titles(true, null, null, AvailabilityFilter.ALL)).containsExactlyInAnyOrder(
                "Alpha", "Beta", "Gamma", "Delta", "Epsilon", "Zeta");

        assertThat(titles(false, "gam", null, AvailabilityFilter.ALL)).containsExactlyInAnyOrder("Gamma", "Delta");
        assertThat(titles(false, "author six", null, AvailabilityFilter.ALL)).containsExactly("Zeta");
        assertThat(titles(false, null, "Betacat", AvailabilityFilter.ALL)).containsExactlyInAnyOrder("Beta", "Gamma");

        assertThat(titles(false, null, null, AvailabilityFilter.IN_STOCK)).containsExactlyInAnyOrder("Alpha", "Beta", "Gamma");
        assertThat(titles(false, null, null, AvailabilityFilter.FOR_SALE)).containsExactlyInAnyOrder("Alpha", "Beta");
        assertThat(titles(false, null, null, AvailabilityFilter.FOR_RENT)).containsExactlyInAnyOrder("Alpha", "Gamma");
    }

    @Test
    void saveBookCreatesNormalizesAndUpdatesBook() {
        Book createdForm = TestData.book("  Новая книга  ", "  Автор  ", "  Поэзия  ", 2020,
                "450.5", "120", 4, BookStatus.AVAILABLE, true, true);
        Book created = bookService.saveBook(createdForm);

        assertThat(created.getId()).isNotNull();
        assertThat(created.getTitle()).isEqualTo("Новая книга");
        assertThat(created.getAuthor()).isEqualTo("Автор");
        assertThat(created.getCategory()).isEqualTo("Поэзия");
        assertThat(created.getPrice()).isEqualByComparingTo("450.50");
        assertThat(created.getRentalPricePerMonth()).isEqualByComparingTo("120.00");

        Book updateForm = TestData.book("Новая книга", "Автор", "Поэзия", 2020,
                "550.00", "150.00", 7, BookStatus.COMING_SOON, true, false);
        updateForm.setId(created.getId());
        Book updated = bookService.saveBook(updateForm);

        assertThat(updated.getId()).isEqualTo(created.getId());
        Book reloaded = bookRepository.findById(created.getId()).orElseThrow();
        assertThat(reloaded.getPrice()).isEqualByComparingTo("550.00");
        assertThat(reloaded.getRentalPricePerMonth()).isEqualByComparingTo("150.00");
        assertThat(reloaded.getStock()).isEqualTo(7);
        assertThat(reloaded.getStatus()).isEqualTo(BookStatus.COMING_SOON);
        assertThat(reloaded.isAvailableForSale()).isTrue();
        assertThat(reloaded.isAvailableForRent()).isFalse();
    }

    @Test
    void saveBookRejectsInvalidData() {
        assertRejected(form -> form.setTitle("   "), "название");
        assertRejected(form -> form.setAuthor(""), "автора");
        assertRejected(form -> form.setCategory(""), "категорию");
        assertRejected(form -> form.setDescription("коротко"), "описание");
        assertRejected(form -> form.setYearWritten(0), "Год написания");
        assertRejected(form -> form.setYearWritten(3000), "Год написания");
        assertRejected(form -> form.setPrice(BigDecimal.ZERO), "Цена покупки");
        assertRejected(form -> form.setPrice(new BigDecimal("2000000")), "Цена покупки");
        assertRejected(form -> form.setRentalPricePerMonth(null), "аренды");
        assertRejected(form -> form.setStock(-1), "экземпляров");
        assertRejected(form -> form.setStatus(null), "статус");
        assertRejected(form -> {
            form.setAvailableForSale(false);
            form.setAvailableForRent(false);
        }, "хотя бы для покупки");
    }

    @Test
    void saveBookRejectsMissingBookOnUpdate() {
        Book form = TestData.book("Книга", "Автор", "Жанр", 2020, "100.00", "50.00", 1,
                BookStatus.AVAILABLE, true, true);
        form.setId(999_999L);

        assertThatThrownBy(() -> bookService.saveBook(form))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не найдена");
    }

    @Test
    void deleteBookIsRejectedWhenBookHasOrdersAndAllowedOtherwise() {
        User reader = authService.register("Иван Читатель", "reader_del", "reader_del@example.com", "secret123");
        Book ordered = TestData.availableBook(bookRepository, "С заказом", "Автор", "Проза", 2000,
                "500.00", "150.00", 2);
        orderService.purchase(reader.getId(), ordered.getId());

        assertThatThrownBy(() -> bookService.deleteBook(ordered.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже есть заказы")
                .hasMessageContaining("Снимите её с продажи");
        assertThat(bookRepository.existsById(ordered.getId())).isTrue();

        Book free = TestData.availableBook(bookRepository, "Без заказов", "Автор", "Проза", 2000,
                "500.00", "150.00", 1);
        bookService.deleteBook(free.getId());
        assertThat(bookRepository.existsById(free.getId())).isFalse();

        assertThatThrownBy(() -> bookService.deleteBook(888_888L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не найдена");
    }

    @Test
    void findCategoriesHonoursArchivedFlag() {
        bookRepository.saveAllAndFlush(List.of(
                TestData.book("A", "A", "Visible", 2000, "100.00", "50.00", 1, BookStatus.AVAILABLE, true, true),
                TestData.book("B", "B", "Hidden", 2000, "100.00", "50.00", 1, BookStatus.DISCONTINUED, true, true)
        ));

        assertThat(bookService.findCategories(false)).containsExactly("Visible");
        assertThat(bookService.findCategories(true)).containsExactly("Hidden", "Visible");
    }

    private List<String> titles(SortField field, boolean ascending) {
        return bookService.findCatalog(false, null, null, AvailabilityFilter.ALL, field, ascending).stream()
                .map(Book::getTitle)
                .toList();
    }

    private List<String> titles(boolean includeArchived, String search, String category, AvailabilityFilter filter) {
        return bookService.findCatalog(includeArchived, search, category, filter, SortField.TITLE, true).stream()
                .map(Book::getTitle)
                .toList();
    }

    private void assertRejected(java.util.function.Consumer<Book> mutation, String expectedMessagePart) {
        Book form = TestData.book("Корректная книга", "Корректный автор", "Жанр", 2020,
                "500.00", "150.00", 2, BookStatus.AVAILABLE, true, true);
        mutation.accept(form);
        assertThatThrownBy(() -> bookService.saveBook(form))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining(expectedMessagePart);
    }
}
