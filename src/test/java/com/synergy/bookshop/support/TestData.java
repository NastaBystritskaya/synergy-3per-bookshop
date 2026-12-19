package com.synergy.bookshop.support;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.BookStatus;
import com.synergy.bookshop.domain.Role;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.repo.BookRepository;
import com.synergy.bookshop.repo.UserRepository;
import com.synergy.bookshop.service.PasswordHasher;

import java.math.BigDecimal;

/**
 * Фабрика тестовых сущностей.
 */
public final class TestData {

    private TestData() {
    }

    public static Book book(String title, String author, String category, int year,
                            String price, String rentalPricePerMonth, int stock,
                            BookStatus status, boolean forSale, boolean forRent) {
        Book book = new Book();
        book.setTitle(title);
        book.setAuthor(author);
        book.setCategory(category);
        book.setYearWritten(year);
        book.setDescription("Тестовое описание книги «" + title + "» для проверки бизнес-логики магазина.");
        book.setPrice(new BigDecimal(price));
        book.setRentalPricePerMonth(new BigDecimal(rentalPricePerMonth));
        book.setStock(stock);
        book.setStatus(status);
        book.setAvailableForSale(forSale);
        book.setAvailableForRent(forRent);
        return book;
    }

    public static Book availableBook(BookRepository repository, String title, String author, String category,
                                     int year, String price, String rentalPrice, int stock) {
        return repository.saveAndFlush(book(title, author, category, year, price, rentalPrice, stock,
                BookStatus.AVAILABLE, true, true));
    }

    public static User admin(UserRepository repository, PasswordHasher hasher, String username) {
        User admin = new User();
        admin.setUsername(username);
        admin.setFullName("Администратор " + username);
        admin.setEmail(username + "@pereplet.ru");
        admin.setPasswordHash(hasher.hash("admin123"));
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        return repository.saveAndFlush(admin);
    }
}
