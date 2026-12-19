package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.OrderType;
import com.synergy.bookshop.repo.BookOrderRepository;
import com.synergy.bookshop.repo.BookRepository;
import com.synergy.bookshop.repo.ReminderRepository;
import com.synergy.bookshop.service.dto.DashboardStats;
import com.synergy.bookshop.service.dto.OrderView;
import com.synergy.bookshop.service.dto.ReminderView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class DashboardService {

    private final BookRepository bookRepository;
    private final BookOrderRepository orderRepository;
    private final ReminderRepository reminderRepository;

    public DashboardService(BookRepository bookRepository, BookOrderRepository orderRepository,
                            ReminderRepository reminderRepository) {
        this.bookRepository = bookRepository;
        this.orderRepository = orderRepository;
        this.reminderRepository = reminderRepository;
    }

    @Transactional(readOnly = true)
    public DashboardStats getStats() {
        List<Book> books = bookRepository.findAll();
        long booksInStore = books.stream().filter(Book::isVisibleInStore).count();
        long booksAvailableNow = books.stream().filter(Book::isInStock).count();
        BigDecimal sales = money(orderRepository.sumRevenueByType(OrderType.PURCHASE));
        BigDecimal rent = money(orderRepository.sumRevenueByType(OrderType.RENT));
        return new DashboardStats(
                books.size(),
                booksInStore,
                booksAvailableNow,
                orderRepository.count(),
                orderRepository.countByType(OrderType.PURCHASE),
                orderRepository.countByTypeAndStatusIn(OrderType.RENT, List.of(OrderStatus.ACTIVE, OrderStatus.OVERDUE)),
                orderRepository.countByTypeAndStatus(OrderType.RENT, OrderStatus.OVERDUE),
                reminderRepository.count(),
                reminderRepository.countByReadAtIsNull(),
                money(orderRepository.sumRevenue()),
                sales,
                rent
        );
    }

    /** Ближайшие возвраты: открытые аренды, отсортированные по сроку. */
    @Transactional(readOnly = true)
    public List<OrderView> getNearestReturns(int limit) {
        return orderRepository.findByTypeAndStatusInWithDetails(OrderType.RENT,
                        List.of(OrderStatus.ACTIVE, OrderStatus.OVERDUE)).stream()
                .limit(limit)
                .map(OrderView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderView> getRecentOrders(int limit) {
        return orderRepository.findAllWithDetails().stream()
                .limit(limit)
                .map(OrderView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReminderView> getRecentReminders(int limit) {
        return reminderRepository.findAllWithDetails().stream()
                .limit(limit)
                .map(ReminderView::from)
                .toList();
    }

    private BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
