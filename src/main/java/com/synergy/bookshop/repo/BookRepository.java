package com.synergy.bookshop.repo;

import com.synergy.bookshop.domain.Book;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {

    @Query("select distinct b.category from Book b order by b.category")
    List<String> findDistinctCategories();

    /**
     * Блокирует строку книги на время оформления заказа или возврата,
     * чтобы два параллельных запроса не могли продать один экземпляр.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Book b where b.id = :id")
    Optional<Book> findByIdForUpdate(@Param("id") Long id);
}
