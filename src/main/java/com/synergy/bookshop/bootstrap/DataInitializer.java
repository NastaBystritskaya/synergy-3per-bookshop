package com.synergy.bookshop.bootstrap;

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
import com.synergy.bookshop.service.PasswordHasher;
import com.synergy.bookshop.service.ReminderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Первичное наполнение БД: каталог любимых книг, демо-пользователи и заказы.
 * Выполняется только для пустой базы, поэтому перезапуск приложения не дублирует данные.
 */
@Component
@ConditionalOnProperty(name = "bookshop.demo-data.enabled", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final BookRepository bookRepository;
    private final BookOrderRepository orderRepository;
    private final PasswordHasher passwordHasher;
    private final ReminderService reminderService;
    private final Clock clock;

    public DataInitializer(UserRepository userRepository, BookRepository bookRepository,
                           BookOrderRepository orderRepository, PasswordHasher passwordHasher,
                           ReminderService reminderService, Clock clock) {
        this.userRepository = userRepository;
        this.bookRepository = bookRepository;
        this.orderRepository = orderRepository;
        this.passwordHasher = passwordHasher;
        this.reminderService = reminderService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0 || bookRepository.count() > 0) {
            log.info("База уже содержит данные — демо-наполнение пропущено.");
            return;
        }

        List<Book> books = List.of(
                book("Мастер и Маргарита", "Михаил Булгаков", "Классика", 1967, "1290.00", "390.00", 6,
                        "Роман о добре и зле, любви и трусости, в котором сатана приезжает в Москву 1930-х, "
                                + "а параллельно разворачивается история Понтия Пилата. Любимая книга о том, "
                                + "что рукописи не горят.",
                        BookStatus.AVAILABLE, true, true),
                book("Преступление и наказание", "Фёдор Достоевский", "Классика", 1866, "990.00", "320.00", 5,
                        "История бывшего студента Родиона Раскольникова, решившегося на убийство ради идеи "
                                + "и попавшего в ловушку собственной совести. Психологический детектив и вечный "
                                + "разговор о вине и искуплении.",
                        BookStatus.AVAILABLE, true, true),
                book("Три товарища", "Эрих Мария Ремарк", "Классика", 1936, "890.00", "290.00", 4,
                        "Дружба, любовь и потеря на фоне послевоенной Германии. Роман о поколении, "
                                + "которое пытается жить, когда мир вокруг ещё не оправился от войны.",
                        BookStatus.AVAILABLE, true, true),
                book("1984", "Джордж Оруэлл", "Антиутопия", 1949, "790.00", "260.00", 7,
                        "Классическая антиутопия о мире тотального надзора, новояза и Министерства правды. "
                                + "Роман, который с каждым годом читается всё более злободневно.",
                        BookStatus.AVAILABLE, true, true),
                book("Гарри Поттер и философский камень", "Джоан Роулинг", "Фэнтези", 1997, "1090.00", "350.00", 8,
                        "Первая книга о мальчике, который выжил: письмо из Хогвартса, дружба, магия "
                                + "и первое настоящее испытание. История, с которой начинается большое путешествие.",
                        BookStatus.AVAILABLE, true, true),
                book("Властелин колец. Братство Кольца", "Джон Р. Р. Толкин", "Фэнтези", 1954, "1390.00", "420.00", 5,
                        "Начало эпической саги о Средиземье: хоббит Фродо получает Кольцо Всевластья "
                                + "и отправляется в путь, от которого зависит судьба мира.",
                        BookStatus.AVAILABLE, true, true),
                book("Дюна", "Фрэнк Герберт", "Фантастика", 1965, "1190.00", "370.00", 6,
                        "Планета Арракис, пряность, великие дома и путь Пола Атрейдеса. Масштабная история "
                                + "о власти, религии, экологии и цене пророчества.",
                        BookStatus.AVAILABLE, true, true),
                book("Солярис", "Станислав Лем", "Фантастика", 1961, "850.00", "280.00", 4,
                        "Океан планеты Солярис способен материализовать самые болезненные воспоминания. "
                                + "Философская фантастика о невозможности понять Другое и о встрече с самим собой.",
                        BookStatus.AVAILABLE, true, true),
                book("Марсианин", "Энди Вейер", "Фантастика", 2011, "920.00", "300.00", 5,
                        "Астронавт Марк Уотни остаётся один на Марсе и должен выжить, опираясь на науку, "
                                + "картошку и чувство юмора. Технотриллер, в котором инженерия — главный герой.",
                        BookStatus.AVAILABLE, true, true),
                book("Убийство в «Восточном экспрессе»", "Агата Кристи", "Детектив", 1934, "690.00", "230.00", 6,
                        "Роскошный поезд застрял в снегу, а пассажир убит двенадцатью ударами ножа. "
                                + "Эркюль Пуаро расследует одно из самых знаменитых дел в истории детектива.",
                        BookStatus.AVAILABLE, true, true),
                book("Собака Баскервилей", "Артур Конан Дойл", "Детектив", 1902, "650.00", "220.00", 4,
                        "Легенда о чудовищном псе преследует род Баскервилей. Шерлок Холмс и доктор Ватсон "
                                + "отправляются в мрачные болота Девоншира, чтобы отделить суеверие от преступления.",
                        BookStatus.AVAILABLE, true, false),
                book("Маленький принц", "Антуан де Сент-Экзюпери", "Философия", 1943, "590.00", "200.00", 7,
                        "Сказка-притча о мальчике с крошечной планеты, который учит взрослых видеть главное. "
                                + "Книга, которую перечитывают в разном возрасте и каждый раз находят что-то новое.",
                        BookStatus.AVAILABLE, true, true),
                book("Sapiens. Краткая история человечества", "Юваль Ной Харари", "Нон-фикшн", 2011, "1190.00", "380.00", 5,
                        "Большой рассказ о том, как Homo sapiens прошёл путь от собирателей до вершителей судеб "
                                + "планеты. О деньгах, империях, религии и общих вымыслах, которые связывают миллионы людей.",
                        BookStatus.AVAILABLE, true, true),
                book("Думай медленно… решай быстро", "Даниэль Канеман", "Нон-фикшн", 2011, "1290.00", "410.00", 4,
                        "Нобелевский лауреат о двух системах мышления, когнитивных искажениях и о том, почему мы "
                                + "так уверенно ошибаемся. Практическое руководство по вниманию к собственным решениям.",
                        BookStatus.AVAILABLE, true, true),
                book("Цветы для Элджернона", "Дэниел Киз", "Фантастика", 1966, "760.00", "250.00", 3,
                        "Чарли Гордон проходит эксперимент по повышению интеллекта и в дневниковых записях наблюдает, "
                                + "как меняются его ум и отношения с миром. Одно из самых трогательных произведений "
                                + "о достоинстве человека.",
                        BookStatus.AVAILABLE, false, true),
                book("Пикник на обочине", "Аркадий и Борис Стругацкие", "Фантастика", 1972, "780.00", "260.00", 0,
                        "Сталкер Рэд Шухарт ходит в Зону за артефактами, которые исполняют желания — но не так, "
                                + "как их себе представляют. Философская фантастика о цене мечты и человеческой жадности.",
                        BookStatus.AVAILABLE, true, true),
                book("Проект «Аве Мария»", "Энди Вейер", "Фантастика", 2021, "1090.00", "350.00", 0,
                        "Учитель естествознания просыпается на космическом корабле без памяти о прошлом и оказывается "
                                + "единственной надеждой человечества. Новинка, ожидаемая к поступлению в магазин.",
                        BookStatus.COMING_SOON, true, true),
                book("Шантарам", "Грегори Дэвид Робертс", "Приключения", 2003, "1190.00", "380.00", 2,
                        "Беглец из австралийской тюрьмы находит убежище в Бомбее, где становится частью пёстрого "
                                + "мира местных кварталов, мафии и дружбы. Книга снята с продажи в нашем магазине.",
                        BookStatus.DISCONTINUED, true, true)
        );
        bookRepository.saveAll(books);
        bookRepository.flush();

        User admin = user("admin", "Ирина Соколова", "admin@pereplet.ru", "admin123", Role.ADMIN);
        User reader = user("reader", "Иван Читатель", "reader@pereplet.ru", "reader123", Role.USER);
        User anna = user("anna", "Анна Морозова", "anna@example.com", "anna123", Role.USER);
        userRepository.saveAll(List.of(admin, reader, anna));
        userRepository.flush();

        Map<String, Book> byTitle = new HashMap<>();
        for (Book book : books) {
            byTitle.put(book.getTitle(), book);
        }

        LocalDateTime now = LocalDateTime.now(clock);

        // Иван: две аренды с приближающимся сроком, одна просроченная, покупка и закрытая аренда.
        seedRental(reader, byTitle.get("1984"), RentalPlan.TWO_WEEKS,
                now.minusDays(12), now.plusDays(2), OrderStatus.ACTIVE, null);
        seedRental(reader, byTitle.get("Дюна"), RentalPlan.ONE_MONTH,
                now.minusDays(29).minusHours(2), now.plusHours(22), OrderStatus.ACTIVE, null);
        seedRental(reader, byTitle.get("Мастер и Маргарита"), RentalPlan.TWO_WEEKS,
                now.minusDays(17), now.minusDays(3), OrderStatus.ACTIVE, null);
        seedPurchase(reader, byTitle.get("Маленький принц"), now.minusDays(5));

        Book returnedBook = byTitle.get("Три товарища");
        BookOrder returned = seedRental(reader, returnedBook, RentalPlan.ONE_MONTH,
                now.minusDays(40), now.minusDays(10), OrderStatus.RETURNED, now.minusDays(12));
        returned.setReminder3DaysSent(true);
        returned.setReminder1DaySent(true);

        // Анна: просроченная аренда, долгосрочная аренда и покупка.
        seedRental(anna, byTitle.get("Солярис"), RentalPlan.TWO_WEEKS,
                now.minusDays(15), now.minusDays(1), OrderStatus.ACTIVE, null);
        seedRental(anna, byTitle.get("Гарри Поттер и философский камень"), RentalPlan.THREE_MONTHS,
                now.minusDays(10), now.plusDays(80), OrderStatus.ACTIVE, null);
        seedPurchase(anna, byTitle.get("Думай медленно… решай быстро"), now.minusDays(2));

        orderRepository.flush();

        // Сразу формируем стартовые уведомления, чтобы демо-интерфейс не был пустым до первого запуска планировщика.
        reminderService.processReminders();
        log.info("Демо-данные загружены: {} книг, {} пользователей, {} заказов.",
                books.size(), 3, orderRepository.count());
    }

    private Book book(String title, String author, String category, int year, String price,
                      String rentalPricePerMonth, int stock, String description, BookStatus status,
                      boolean availableForSale, boolean availableForRent) {
        Book book = new Book();
        book.setTitle(title);
        book.setAuthor(author);
        book.setCategory(category);
        book.setYearWritten(year);
        book.setPrice(new BigDecimal(price));
        book.setRentalPricePerMonth(new BigDecimal(rentalPricePerMonth));
        book.setStock(stock);
        book.setDescription(description);
        book.setStatus(status);
        book.setAvailableForSale(availableForSale);
        book.setAvailableForRent(availableForRent);
        return book;
    }

    private User user(String username, String fullName, String email, String rawPassword, Role role) {
        User user = new User();
        user.setUsername(username);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordHasher.hash(rawPassword));
        user.setRole(role);
        user.setEnabled(true);
        return user;
    }

    /**
     * Создаёт аренду и списывает экземпляр со склада, если аренда ещё не закрыта.
     */
    private BookOrder seedRental(User user, Book book, RentalPlan plan, LocalDateTime createdAt,
                                 LocalDateTime dueAt, OrderStatus status, LocalDateTime returnedAt) {
        BookOrder order = new BookOrder();
        order.setUser(user);
        order.setBook(book);
        order.setType(OrderType.RENT);
        order.setStatus(status);
        order.setRentalPlan(plan);
        order.setUnitPrice(plan.priceFor(book.getRentalPricePerMonth()));
        order.setCreatedAt(createdAt);
        order.setDueAt(dueAt);
        order.setReturnedAt(returnedAt);
        if (status.isOpenRental()) {
            book.setStock(book.getStock() - 1);
        }
        return orderRepository.save(order);
    }

    private BookOrder seedPurchase(User user, Book book, LocalDateTime createdAt) {
        BookOrder order = new BookOrder();
        order.setUser(user);
        order.setBook(book);
        order.setType(OrderType.PURCHASE);
        order.setStatus(OrderStatus.COMPLETED);
        order.setUnitPrice(book.getPrice());
        order.setCreatedAt(createdAt);
        book.setStock(book.getStock() - 1);
        return orderRepository.save(order);
    }
}
