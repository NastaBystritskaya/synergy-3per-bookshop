package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.BookStatus;
import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.OrderType;
import com.synergy.bookshop.domain.RentalPlan;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.repo.BookRepository;
import com.synergy.bookshop.repo.UserRepository;
import com.synergy.bookshop.service.dto.OrderView;
import com.synergy.bookshop.support.MutableClock;
import com.synergy.bookshop.support.MutableClockConfig;
import com.synergy.bookshop.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(MutableClockConfig.class)
@Transactional
class OrderServiceTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private AuthService authService;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MutableClock clock;

    private User reader;
    private User admin;

    @BeforeEach
    void setUp() {
        clock.setLocalDateTime(MutableClockConfig.DEFAULT_START);
        reader = authService.register("Иван Читатель", "order_reader", "order_reader@example.com", "reader123");
        admin = TestData.admin(userRepository, passwordHasher, "order_admin");
    }

    @Test
    void purchaseDecreasesStockAndCreatesCompletedOrder() {
        Book book = TestData.availableBook(bookRepository, "Купить", "Автор", "Жанр", 2000,
                "1290.00", "390.00", 3);

        OrderView order = orderService.purchase(reader.getId(), book.getId());

        assertThat(order.type()).isEqualTo(OrderType.PURCHASE);
        assertThat(order.status()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(order.amount()).isEqualByComparingTo("1290.00");
        assertThat(order.createdAt()).isEqualTo(MutableClockConfig.DEFAULT_START);
        assertThat(order.dueAt()).isNull();
        assertThat(order.userId()).isEqualTo(reader.getId());
        assertThat(order.bookTitle()).isEqualTo("Купить");
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getStock()).isEqualTo(2);

        assertThat(orderService.findUserOrders(reader.getId())).hasSize(1);
        assertThat(orderService.findAllOrders()).hasSize(1);
        assertThat(orderService.getOrder(order.id()).bookTitle()).isEqualTo("Купить");
    }

    @Test
    void purchaseRejectsUnavailableBooksAndNonReaders() {
        User buyer = reader;
        Book outOfStock = TestData.availableBook(bookRepository, "Нет в наличии", "Автор", "Жанр", 2000,
                "500.00", "150.00", 0);
        Book saleDisabled = bookRepository.saveAndFlush(TestData.book("Только аренда", "Автор", "Жанр", 2000,
                "500.00", "150.00", 5, BookStatus.AVAILABLE, false, true));
        Book comingSoon = bookRepository.saveAndFlush(TestData.book("Скоро", "Автор", "Жанр", 2000,
                "500.00", "150.00", 5, BookStatus.COMING_SOON, true, true));
        Book discontinued = bookRepository.saveAndFlush(TestData.book("Снята", "Автор", "Жанр", 2000,
                "500.00", "150.00", 5, BookStatus.DISCONTINUED, true, true));
        Book available = TestData.availableBook(bookRepository, "Доступна", "Автор", "Жанр", 2000,
                "500.00", "150.00", 5);

        assertThatThrownBy(() -> orderService.purchase(buyer.getId(), outOfStock.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("нет свободных экземпляров");
        assertThatThrownBy(() -> orderService.purchase(buyer.getId(), saleDisabled.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("продажа отключена");
        assertThatThrownBy(() -> orderService.purchase(buyer.getId(), comingSoon.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ещё не поступила");
        assertThatThrownBy(() -> orderService.purchase(buyer.getId(), discontinued.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("снята с продажи");
        assertThatThrownBy(() -> orderService.purchase(admin.getId(), available.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("только читатели");
        assertThatThrownBy(() -> orderService.purchase(buyer.getId(), 777_777L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Книга не найдена");

        // Неудачные попытки не должны менять остаток и создавать заказы.
        assertThat(bookRepository.findById(available.getId()).orElseThrow().getStock()).isEqualTo(5);
        assertThat(orderService.findAllOrders()).isEmpty();
    }

    @Test
    void rentCalculatesPriceAndDueDateForEachPlan() {
        Book book = TestData.availableBook(bookRepository, "Аренда", "Автор", "Жанр", 2000,
                "1000.00", "300.00", 10);
        LocalDateTime start = MutableClockConfig.DEFAULT_START;

        OrderView twoWeeks = orderService.rent(reader.getId(), book.getId(), RentalPlan.TWO_WEEKS);
        assertThat(twoWeeks.type()).isEqualTo(OrderType.RENT);
        assertThat(twoWeeks.status()).isEqualTo(OrderStatus.ACTIVE);
        assertThat(twoWeeks.rentalPlan()).isEqualTo(RentalPlan.TWO_WEEKS);
        assertThat(twoWeeks.amount()).isEqualByComparingTo("180.00");
        assertThat(twoWeeks.createdAt()).isEqualTo(start);
        assertThat(twoWeeks.dueAt()).isEqualTo(start.plusDays(14));
        assertThat(twoWeeks.isOpenRental()).isTrue();

        OrderView oneMonth = orderService.rent(reader.getId(), book.getId(), RentalPlan.ONE_MONTH);
        assertThat(oneMonth.amount()).isEqualByComparingTo("300.00");
        assertThat(oneMonth.dueAt()).isEqualTo(start.plusDays(30));

        OrderView threeMonths = orderService.rent(reader.getId(), book.getId(), RentalPlan.THREE_MONTHS);
        assertThat(threeMonths.amount()).isEqualByComparingTo("750.00");
        assertThat(threeMonths.dueAt()).isEqualTo(start.plusDays(90));

        assertThat(bookRepository.findById(book.getId()).orElseThrow().getStock()).isEqualTo(7);
        assertThat(orderService.findUserOrders(reader.getId())).hasSize(3);
    }

    @Test
    void rentRejectsDisabledRentNoStockNullOrPlanAndNonReaders() {
        Book rentDisabled = bookRepository.saveAndFlush(TestData.book("Только покупка", "Автор", "Жанр", 2000,
                "500.00", "150.00", 5, BookStatus.AVAILABLE, true, false));
        Book outOfStock = TestData.availableBook(bookRepository, "Нет в наличии", "Автор", "Жанр", 2000,
                "500.00", "150.00", 0);
        Book available = TestData.availableBook(bookRepository, "Доступна", "Автор", "Жанр", 2000,
                "500.00", "150.00", 2);

        assertThatThrownBy(() -> orderService.rent(reader.getId(), rentDisabled.getId(), RentalPlan.ONE_MONTH))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("аренда отключена");
        assertThatThrownBy(() -> orderService.rent(reader.getId(), outOfStock.getId(), RentalPlan.TWO_WEEKS))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("нет свободных экземпляров");
        assertThatThrownBy(() -> orderService.rent(reader.getId(), available.getId(), null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Выберите срок аренды");
        assertThatThrownBy(() -> orderService.rent(admin.getId(), available.getId(), RentalPlan.TWO_WEEKS))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("только читатели");

        assertThat(bookRepository.findById(available.getId()).orElseThrow().getStock()).isEqualTo(2);
        assertThat(orderService.findAllOrders()).isEmpty();
    }

    @Test
    void returnBookRestoresStockClosesRentalAndRejectsInvalidReturns() {
        Book book = TestData.availableBook(bookRepository, "Возврат", "Автор", "Жанр", 2000,
                "500.00", "150.00", 5);
        OrderView rental = orderService.rent(reader.getId(), book.getId(), RentalPlan.TWO_WEEKS);
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getStock()).isEqualTo(4);

        LocalDateTime returnTime = MutableClockConfig.DEFAULT_START.plusDays(5);
        clock.setLocalDateTime(returnTime);
        OrderView returned = orderService.returnBook(rental.id());

        assertThat(returned.status()).isEqualTo(OrderStatus.RETURNED);
        assertThat(returned.returnedAt()).isEqualTo(returnTime);
        assertThat(returned.isOpenRental()).isFalse();
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getStock()).isEqualTo(5);

        assertThatThrownBy(() -> orderService.returnBook(rental.id()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже закрыта");
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getStock()).isEqualTo(5);

        OrderView purchase = orderService.purchase(reader.getId(), book.getId());
        assertThatThrownBy(() -> orderService.returnBook(purchase.id()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Покупка не подлежит возврату");
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getStock()).isEqualTo(4);

        assertThatThrownBy(() -> orderService.returnBook(999_999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Заказ не найден");
    }

    @Test
    void purchaseRejectedForDisabledUser() {
        User blocked = authService.register("Заблокированный Читатель", "blocked_reader",
                "blocked_reader@example.com", "reader123");
        blocked.setEnabled(false);
        userRepository.saveAndFlush(blocked);
        Book book = TestData.availableBook(bookRepository, "Книга", "Автор", "Жанр", 2000,
                "500.00", "150.00", 2);

        assertThatThrownBy(() -> orderService.purchase(blocked.getId(), book.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("заблокирована");
    }

    @Test
    void rentalPlanPricesAreRoundedToKopecks() {
        assertThat(RentalPlan.TWO_WEEKS.priceFor(new BigDecimal("333.33"))).isEqualByComparingTo("200.00");
        assertThat(RentalPlan.ONE_MONTH.priceFor(new BigDecimal("333.33"))).isEqualByComparingTo("333.33");
        assertThat(RentalPlan.THREE_MONTHS.priceFor(new BigDecimal("333.33"))).isEqualByComparingTo("833.33");
        assertThat(RentalPlan.TWO_WEEKS.priceFor(null)).isEqualByComparingTo("0.00");
    }
}
