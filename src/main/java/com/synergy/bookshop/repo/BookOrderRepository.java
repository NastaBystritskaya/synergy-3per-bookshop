package com.synergy.bookshop.repo;

import com.synergy.bookshop.domain.BookOrder;
import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.OrderType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookOrderRepository extends JpaRepository<BookOrder, Long> {

    @Query("""
            select o from BookOrder o
            join fetch o.user
            join fetch o.book
            order by o.createdAt desc, o.id desc
            """)
    List<BookOrder> findAllWithDetails();

    @Query("""
            select o from BookOrder o
            join fetch o.user
            join fetch o.book
            where o.user.id = :userId
            order by o.createdAt desc, o.id desc
            """)
    List<BookOrder> findByUserIdWithDetails(@Param("userId") Long userId);

    @Query("""
            select o from BookOrder o
            join fetch o.user
            join fetch o.book
            where o.id = :id
            """)
    Optional<BookOrder> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            select o from BookOrder o
            join fetch o.user
            join fetch o.book
            where o.type = :type and o.status in :statuses
            order by o.dueAt asc, o.id asc
            """)
    List<BookOrder> findByTypeAndStatusInWithDetails(@Param("type") OrderType type,
                                                     @Param("statuses") Collection<OrderStatus> statuses);

    boolean existsByBookId(Long bookId);

    long countByType(OrderType type);

    long countByTypeAndStatus(OrderType type, OrderStatus status);

    @Query("select count(o) from BookOrder o where o.type = :type and o.status in :statuses")
    long countByTypeAndStatusIn(@Param("type") OrderType type, @Param("statuses") Collection<OrderStatus> statuses);

    @Query("select sum(o.unitPrice) from BookOrder o where o.type = :type")
    BigDecimal sumRevenueByType(@Param("type") OrderType type);

    @Query("select sum(o.unitPrice) from BookOrder o")
    BigDecimal sumRevenue();
}
