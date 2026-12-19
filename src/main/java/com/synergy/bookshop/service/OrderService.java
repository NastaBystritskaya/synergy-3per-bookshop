package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.BookOrder;
import com.synergy.bookshop.domain.BookStatus;
import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.OrderType;
import com.synergy.bookshop.domain.RentalPlan;
import com.synergy.bookshop.domain.Role;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.repo.BookOrderRepository;
import com.synergy.bookshop.repo.BookRepository;
import com.synergy.bookshop.repo.UserRepository;
import com.synergy.bookshop.service.dto.OrderView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrderService {

    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final BookOrderRepository orderRepository;
    private final Clock clock;

    public OrderService(BookRepository bookRepository, UserRepository userRepository,
                        BookOrderRepository orderRepository, Clock clock) {
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    /**
     * Покупка одного экземпляра книги. Строка книги блокируется до конца транзакции,
     * остаток уменьшается только после успешной проверки доступности.
     */
    @Transactional
    public OrderView purchase(Long userId, Long bookId) {
        User user = requireReader(userId);
        Book book = lockBook(bookId);
        if (!book.isPurchasable()) {
            throw new BusinessException("Книгу «" + book.getTitle() + "» сейчас нельзя купить: "
                    + purchaseUnavailableReason(book));
        }
        book.setStock(book.getStock() - 1);

        LocalDateTime now = LocalDateTime.now(clock);
        BookOrder order = new BookOrder();
        order.setUser(user);
        order.setBook(book);
        order.setType(OrderType.PURCHASE);
        order.setStatus(OrderStatus.COMPLETED);
        order.setUnitPrice(book.getPrice().setScale(2, RoundingMode.HALF_UP));
        order.setCreatedAt(now);
        BookOrder saved = orderRepository.saveAndFlush(order);
        return OrderView.from(saved);
    }

    /**
     * Аренда книги на срок 2 недели, 1 месяц или 3 месяца.
     */
    @Transactional
    public OrderView rent(Long userId, Long bookId, RentalPlan plan) {
        if (plan == null) {
            throw new BusinessException("Выберите срок аренды.");
        }
        User user = requireReader(userId);
        Book book = lockBook(bookId);
        if (!book.isRentable()) {
            throw new BusinessException("Книгу «" + book.getTitle() + "» сейчас нельзя взять в аренду: "
                    + rentUnavailableReason(book));
        }
        book.setStock(book.getStock() - 1);

        LocalDateTime now = LocalDateTime.now(clock);
        BookOrder order = new BookOrder();
        order.setUser(user);
        order.setBook(book);
        order.setType(OrderType.RENT);
        order.setStatus(OrderStatus.ACTIVE);
        order.setRentalPlan(plan);
        order.setUnitPrice(plan.priceFor(book.getRentalPricePerMonth()));
        order.setCreatedAt(now);
        order.setDueAt(now.plusDays(plan.getDays()));
        BookOrder saved = orderRepository.saveAndFlush(order);
        return OrderView.from(saved);
    }

    /**
     * Приём возврата арендованной книги администратором. Экземпляр возвращается на склад.
     */
    @Transactional
    public OrderView returnBook(Long orderId) {
        BookOrder order = orderRepository.findByIdWithDetails(orderId)
                .orElseThrow(() -> new BusinessException("Заказ не найден."));
        if (order.getType() != OrderType.RENT) {
            throw new BusinessException("Покупка не подлежит возврату через аренду.");
        }
        if (!order.getStatus().isOpenRental()) {
            throw new BusinessException("Аренда уже закрыта: книга возвращена в "
                    + order.getReturnedAt() + ".");
        }
        Book book = lockBook(order.getBook().getId());
        order.setStatus(OrderStatus.RETURNED);
        order.setReturnedAt(LocalDateTime.now(clock));
        book.setStock(book.getStock() + 1);
        BookOrder saved = orderRepository.saveAndFlush(order);
        return OrderView.from(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderView> findUserOrders(Long userId) {
        return orderRepository.findByUserIdWithDetails(userId).stream()
                .map(OrderView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderView> findAllOrders() {
        return orderRepository.findAllWithDetails().stream()
                .map(OrderView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderView getOrder(Long orderId) {
        return orderRepository.findByIdWithDetails(orderId)
                .map(OrderView::from)
                .orElseThrow(() -> new BusinessException("Заказ не найден."));
    }

    private User requireReader(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("Пользователь не найден."));
        if (!user.isEnabled()) {
            throw new BusinessException("Учётная запись заблокирована.");
        }
        if (user.getRole() != Role.USER) {
            throw new BusinessException("Оформлять покупки и аренды могут только читатели. "
                    + "Войдите под учётной записью пользователя.");
        }
        return user;
    }

    private Book lockBook(Long bookId) {
        return bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() -> new BusinessException("Книга не найдена."));
    }

    private String purchaseUnavailableReason(Book book) {
        if (book.getStatus() == BookStatus.COMING_SOON) {
            return "книга ещё не поступила в продажу.";
        }
        if (book.getStatus() == BookStatus.DISCONTINUED) {
            return "книга снята с продажи.";
        }
        if (!book.isAvailableForSale()) {
            return "продажа отключена, доступна только аренда.";
        }
        return "нет свободных экземпляров.";
    }

    private String rentUnavailableReason(Book book) {
        if (book.getStatus() == BookStatus.COMING_SOON) {
            return "книга ещё не поступила в продажу.";
        }
        if (book.getStatus() == BookStatus.DISCONTINUED) {
            return "книга снята с продажи.";
        }
        if (!book.isAvailableForRent()) {
            return "аренда отключена, доступна только покупка.";
        }
        return "нет свободных экземпляров.";
    }
}
