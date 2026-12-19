package com.synergy.bookshop.repo;

import com.synergy.bookshop.domain.Reminder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReminderRepository extends JpaRepository<Reminder, Long> {

    @Query("""
            select r from Reminder r
            join fetch r.user
            join fetch r.order o
            join fetch o.book
            order by r.createdAt desc, r.id desc
            """)
    List<Reminder> findAllWithDetails();

    @Query("""
            select r from Reminder r
            join fetch r.user
            join fetch r.order o
            join fetch o.book
            where r.user.id = :userId
            order by r.createdAt desc, r.id desc
            """)
    List<Reminder> findByUserIdWithDetails(@Param("userId") Long userId);

    @Query("""
            select r from Reminder r
            join fetch r.user
            join fetch r.order o
            join fetch o.book
            where r.id = :id
            """)
    Optional<Reminder> findByIdWithDetails(@Param("id") Long id);

    long countByReadAtIsNull();

    long countByUserIdAndReadAtIsNull(Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Reminder r set r.readAt = :now where r.user.id = :userId and r.readAt is null")
    int markAllReadForUser(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
