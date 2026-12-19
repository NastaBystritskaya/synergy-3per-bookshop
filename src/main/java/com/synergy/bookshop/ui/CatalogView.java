package com.synergy.bookshop.ui;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.RentalPlan;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.service.AuthService;
import com.synergy.bookshop.service.AvailabilityFilter;
import com.synergy.bookshop.service.BookService;
import com.synergy.bookshop.service.BusinessException;
import com.synergy.bookshop.service.OrderService;
import com.synergy.bookshop.service.SortField;
import com.synergy.bookshop.service.dto.OrderView;
import com.synergy.bookshop.ui.admin.AdminBooksView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Витрина книжного магазина: поиск, фильтры, сортировка по категории/автору/году,
 * карточки книг, покупка и аренда. Администратору витрина доступна в режиме просмотра.
 */
@Route(value = "", layout = MainLayout.class)
@PageTitle("Библиотека — Книжный дом «Переплёт»")
@StyleSheet("context://styles.css")
public class CatalogView extends VerticalLayout implements BeforeEnterObserver {

    private static final Logger log = LoggerFactory.getLogger(CatalogView.class);

    private final AuthService authService;
    private final BookService bookService;
    private final OrderService orderService;
    private final Clock clock;

    private User currentUser;
    private boolean admin;
    private boolean ascending = true;
    private boolean suppressRefresh;

    private final Span heroEyebrow = new Span();
    private final Div heroActions = new Div();
    private final Span statBooks = new Span();
    private final Span statCategories = new Span();
    private final Span statAvailable = new Span();

    private final TextField searchField = new TextField("Поиск по каталогу");
    private final ComboBox<String> categoryCombo = new ComboBox<>("Категория");
    private final ComboBox<AvailabilityFilter> availabilityCombo = new ComboBox<>("Наличие");
    private final ComboBox<SortField> sortCombo = new ComboBox<>("Сортировка");
    private final Button directionButton = new Button();
    private final Div resultsHeader = new Div();
    private final Span resultsLabel = new Span();
    private final Div booksContainer = new Div();

    public CatalogView(AuthService authService, BookService bookService, OrderService orderService, Clock clock) {
        this.authService = authService;
        this.bookService = bookService;
        this.orderService = orderService;
        this.clock = clock;

        addClassName("view-stack");
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        add(buildHero(), buildControls(), resultsHeader, booksContainer);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        currentUser = authService.getCurrentUser();
        admin = authService.isAdmin(currentUser);

        suppressRefresh = true;
        categoryCombo.setItems(bookService.findCategories(admin));
        categoryCombo.clear();
        suppressRefresh = false;

        configureHero();

        if (!admin) {
            // Приветственный бейдж для читателя не требуется, но полезно показать имя в заголовке результатов.
            resultsHeader.setVisible(true);
        }
        refreshCatalog();
    }

    // ---------- Заголовок витрины ----------

    private Div buildHero() {
        Div hero = new Div();
        hero.addClassName("catalog-hero");

        Div copy = new Div();
        copy.addClassName("catalog-hero-copy");
        heroEyebrow.addClassName("eyebrow-light");
        H1 title = new H1("Книги, которые хочется перечитывать");
        title.addClassName("catalog-hero-title");
        Paragraph lead = new Paragraph("В нашей библиотеке — любимые книги нескольких поколений: от школьной классики "
                + "до современного нон-фикшна. Покупайте экземпляр в личную коллекцию или берите книгу в аренду — "
                + "а мы напомним, когда придёт время вернуть её в магазин.");
        lead.addClassName("catalog-hero-lead");

        Div chips = new Div();
        chips.addClassName("hero-chips");
        chips.add(chip(VaadinIcon.CART, "Покупка навсегда"));
        chips.add(chip(VaadinIcon.CLOCK, "Аренда: 2 недели / месяц / 3 месяца"));
        chips.add(chip(VaadinIcon.BELL, "Напоминания о сроке"));

        Div stats = new Div();
        stats.addClassName("hero-stats");
        stats.add(heroStat(statBooks, "в каталоге"));
        stats.add(heroStat(statCategories, "категорий"));
        stats.add(heroStat(statAvailable, "доступны сейчас"));

        heroActions.addClassName("hero-actions");

        copy.add(heroEyebrow, title, lead, chips, stats, heroActions);

        Div art = new Div();
        art.addClassName("catalog-hero-art");
        art.add(Ui.cover("Мастер и Маргарита", "Михаил Булгаков", "Классика", "hero-cover", "hero-cover-1"));
        art.add(Ui.cover("Дюна", "Фрэнк Герберт", "Фантастика", "hero-cover", "hero-cover-2"));
        art.add(Ui.cover("1984", "Джордж Оруэлл", "Антиутопия", "hero-cover", "hero-cover-3"));

        hero.add(copy, art);
        return hero;
    }

    private Div chip(VaadinIcon icon, String text) {
        Div chip = new Div(Ui.icon(icon), new Span(text));
        chip.addClassName("hero-chip");
        return chip;
    }

    private Div heroStat(Span value, String label) {
        Div stat = new Div();
        stat.addClassName("hero-stat");
        value.addClassName("hero-stat-value");
        Span caption = new Span(label);
        caption.addClassName("hero-stat-label");
        stat.add(value, caption);
        return stat;
    }

    private void configureHero() {
        heroActions.removeAll();
        if (admin) {
            heroEyebrow.setText("Режим администратора · просмотр витрины");
            RouterLink manage = new RouterLink("Управление книгами", AdminBooksView.class);
            manage.addClassNames("btn", "btn-light");
            heroActions.add(manage);
        } else {
            heroEyebrow.setText("Онлайн-витрина книжного дома");
        }
    }

    // ---------- Фильтры и сортировка ----------

    private Div buildControls() {
        searchField.setPlaceholder("Название, автор или слово из описания");
        searchField.setPrefixComponent(Ui.icon(VaadinIcon.SEARCH, "field-prefix-icon"));
        searchField.setClearButtonVisible(true);
        searchField.setValueChangeMode(ValueChangeMode.LAZY);
        searchField.setValueChangeTimeout(350);
        searchField.setWidthFull();
        searchField.addValueChangeListener(event -> refreshCatalog());

        categoryCombo.setPlaceholder("Все категории");
        categoryCombo.setClearButtonVisible(true);
        categoryCombo.setWidthFull();
        categoryCombo.addValueChangeListener(event -> refreshCatalog());

        availabilityCombo.setItems(AvailabilityFilter.values());
        availabilityCombo.setItemLabelGenerator(AvailabilityFilter::getLabel);
        availabilityCombo.setValue(AvailabilityFilter.ALL);
        availabilityCombo.setWidthFull();
        availabilityCombo.addValueChangeListener(event -> {
            if (event.getValue() == null) {
                availabilityCombo.setValue(AvailabilityFilter.ALL);
            } else {
                refreshCatalog();
            }
        });

        sortCombo.setItems(SortField.values());
        sortCombo.setItemLabelGenerator(SortField::getLabel);
        sortCombo.setValue(SortField.CATEGORY);
        sortCombo.setWidthFull();
        sortCombo.addValueChangeListener(event -> {
            if (event.getValue() == null) {
                sortCombo.setValue(SortField.CATEGORY);
            } else {
                refreshCatalog();
            }
        });

        directionButton.addClassName("btn-outline");
        directionButton.addClassName("direction-btn");
        directionButton.setWidthFull();
        directionButton.addClickListener(event -> {
            ascending = !ascending;
            updateDirectionButton();
            refreshCatalog();
        });
        updateDirectionButton();

        Button reset = Ui.button("Сбросить фильтры", VaadinIcon.REFRESH, "btn-ghost");
        reset.addClickListener(event -> resetFilters());

        Div controls = new Div();
        controls.addClassName("catalog-controls");
        controls.add(filterGroup(searchField, "filter-search"));
        controls.add(filterGroup(categoryCombo, null));
        controls.add(filterGroup(availabilityCombo, null));
        controls.add(filterGroup(sortCombo, null));
        Div directionGroup = new Div();
        directionGroup.addClassName("filter-group");
        Span directionCaption = new Span("Направление");
        directionCaption.addClassName("filter-label");
        directionGroup.add(directionCaption, directionButton);
        controls.add(directionGroup);
        Div resetGroup = new Div(reset);
        resetGroup.addClassName("filter-reset");
        controls.add(resetGroup);

        resultsHeader.addClassName("catalog-results-head");
        resultsLabel.addClassName("results-count");
        Span hint = new Span("Цены указаны в рублях. Аренда рассчитана от месячного тарифа.");
        hint.addClassName("results-hint");
        resultsHeader.add(resultsLabel, hint);

        return controls;
    }

    private Div filterGroup(Component field, String extraClass) {
        Div group = new Div();
        group.addClassName("filter-group");
        if (extraClass != null) {
            group.addClassName(extraClass);
        }
        // Подпись поля рисует сам компонент Vaadin, поэтому отдельный caption не нужен.
        group.add(field);
        return group;
    }

    private void updateDirectionButton() {
        directionButton.setText(ascending ? "По возрастанию" : "По убыванию");
        directionButton.setIcon((ascending ? VaadinIcon.ARROW_UP : VaadinIcon.ARROW_DOWN).create());
    }

    private void resetFilters() {
        suppressRefresh = true;
        searchField.clear();
        categoryCombo.clear();
        availabilityCombo.setValue(AvailabilityFilter.ALL);
        sortCombo.setValue(SortField.CATEGORY);
        ascending = true;
        suppressRefresh = false;
        updateDirectionButton();
        refreshCatalog();
    }

    // ---------- Каталог ----------

    private void refreshCatalog() {
        if (suppressRefresh || currentUser == null) {
            return;
        }
        SortField sortField = sortCombo.getValue() == null ? SortField.CATEGORY : sortCombo.getValue();
        AvailabilityFilter availability = availabilityCombo.getValue() == null
                ? AvailabilityFilter.ALL : availabilityCombo.getValue();

        List<Book> books = bookService.findCatalog(admin, searchField.getValue(), categoryCombo.getValue(),
                availability, sortField, ascending);
        List<Book> allBooks = bookService.findCatalog(admin, null, null, AvailabilityFilter.ALL, SortField.TITLE, true);

        statBooks.setText(String.valueOf(allBooks.size()));
        statCategories.setText(String.valueOf(allBooks.stream().map(Book::getCategory).distinct().count()));
        statAvailable.setText(String.valueOf(allBooks.stream().filter(Book::isInStock).count()));

        resultsLabel.setText(books.isEmpty() ? "Книги не найдены"
                : (admin ? "В каталоге: " : "Найдено: ") + Ui.books(books.size()));

        booksContainer.removeAll();
        if (books.isEmpty()) {
            Div empty = Ui.emptyState(VaadinIcon.SEARCH, "Ничего не найдено",
                    "Попробуйте изменить запрос, выбрать другую категорию или сбросить фильтры.");
            Button reset = Ui.button("Сбросить фильтры", VaadinIcon.REFRESH, "btn-outline");
            reset.addClickListener(event -> resetFilters());
            empty.add(reset);
            booksContainer.add(empty);
            return;
        }

        Div grid = new Div();
        grid.addClassName("book-grid");
        for (Book book : books) {
            grid.add(buildBookCard(book));
        }
        booksContainer.add(grid);
    }

    private Div buildBookCard(Book book) {
        Div card = new Div();
        card.addClassName("book-card");
        if (admin) {
            card.addClassName("book-card-admin");
        }
        if (!book.isVisibleInStore() || !book.isInStock()) {
            card.addClassName("book-card-muted");
        }

        card.add(Ui.cover(book.getTitle(), book.getAuthor(), book.getCategory(), "card-cover"));

        Div body = new Div();
        body.addClassName("book-card-body");

        Div meta = new Div();
        meta.addClassName("book-meta");
        Span category = new Span(book.getCategory());
        category.addClassName("book-category");
        meta.add(category, Ui.availabilityBadge(book));

        H3 title = new H3(book.getTitle());
        title.addClassName("book-title");
        Div author = new Div(book.getAuthor() + " · " + book.getYearWritten());
        author.addClassName("book-author");

        Paragraph description = new Paragraph(book.getDescription());
        description.addClassName("book-desc");

        Div formats = new Div();
        formats.addClassName("book-formats");
        formats.add(book.isAvailableForSale()
                ? Ui.text("Продажа", "chip", "chip-sale") : Ui.text("Без продажи", "chip", "chip-off"));
        formats.add(book.isAvailableForRent()
                ? Ui.text("Аренда", "chip", "chip-rent") : Ui.text("Без аренды", "chip", "chip-off"));

        Div prices = new Div();
        prices.addClassName("book-prices");
        if (book.isAvailableForSale()) {
            prices.add(priceBlock(Ui.money(book.getPrice()), "покупка", "price-buy"));
        } else {
            prices.add(priceBlock("—", "продажа отключена", "price-off"));
        }
        if (book.isAvailableForRent()) {
            prices.add(priceBlock("от " + Ui.money(RentalPlan.TWO_WEEKS.priceFor(book.getRentalPricePerMonth())),
                    "аренда на 2 недели", "price-rent"));
        } else {
            prices.add(priceBlock("—", "аренда отключена", "price-off"));
        }

        Div actions = new Div();
        actions.addClassName("book-actions");
        if (admin) {
            Button details = Ui.button("Подробнее о книге", VaadinIcon.EYE, "btn-outline", "btn-block");
            details.addClickListener(event -> openDetailsDialog(book));
            actions.add(details);
        } else {
            Button buy = Ui.button("Купить", VaadinIcon.CART, "btn-primary");
            buy.setEnabled(book.isPurchasable());
            buy.addClickListener(event -> openPurchaseDialog(book));

            Button rent = Ui.button("В аренду", VaadinIcon.CLOCK, "btn-outline");
            rent.setEnabled(book.isRentable());
            rent.addClickListener(event -> openRentDialog(book));

            Div row = new Div(buy, rent);
            row.addClassName("book-actions-row");

            Button details = new Button("Подробнее о книге");
            details.addClassName("btn-link");
            details.addClickListener(event -> openDetailsDialog(book));

            actions.add(row, details);
        }

        body.add(meta, title, author, description, formats, prices, actions);
        card.add(body);
        return card;
    }

    private Div priceBlock(String value, String label, String cssClass) {
        Div block = new Div();
        block.addClassName("price-block");
        Span valueSpan = new Span(value);
        valueSpan.addClassName("price-value");
        Span labelSpan = new Span(label);
        labelSpan.addClassName("price-label");
        block.add(valueSpan, labelSpan);
        block.addClassName(cssClass);
        return block;
    }

    // ---------- Общие элементы диалогов ----------

    private Dialog baseDialog(String title, String width) {
        Dialog dialog = new Dialog();
        dialog.addClassName("app-dialog");
        dialog.setHeaderTitle(title);
        dialog.setWidth(width);
        dialog.setCloseOnOutsideClick(false);
        return dialog;
    }

    private Div dialogBody() {
        Div body = new Div();
        body.addClassName("dialog-body");
        return body;
    }

    private Div dialogBook(Book book) {
        Div mini = new Div();
        mini.addClassName("dialog-book");
        mini.add(Ui.cover(book.getTitle(), book.getAuthor(), book.getCategory(), "dialog-cover"));
        Div info = new Div();
        info.addClassName("dialog-book-info");
        Span category = new Span(book.getCategory() + " · " + book.getYearWritten());
        category.addClassName("dialog-book-category");
        Span title = new Span(book.getTitle());
        title.addClassName("dialog-book-title");
        Span author = new Span(book.getAuthor());
        author.addClassName("dialog-book-author");
        info.add(category, title, author);
        mini.add(info);
        return mini;
    }

    private Div summaryRow(String label, String value, boolean emphasized) {
        Div row = new Div();
        row.addClassName("summary-row");
        if (emphasized) {
            row.addClassName("summary-row-total");
        }
        row.add(new Span(label), new Span(value));
        return row;
    }

    // ---------- Покупка ----------

    private void openPurchaseDialog(Book book) {
        Dialog dialog = baseDialog("Покупка книги", "560px");
        Div body = dialogBody();
        body.add(dialogBook(book));

        Div summary = new Div();
        summary.addClassName("summary-box");
        summary.add(summaryRow("Цена книги", Ui.money(book.getPrice()), true));
        summary.add(summaryRow("Свободных экземпляров", book.getStock() + " шт.", false));
        summary.add(summaryRow("Останется после покупки", Math.max(0, book.getStock() - 1) + " шт.", false));

        Div note = new Div("Экземпляр останется у вас навсегда. Заказ появится в разделе «Мои заказы».");
        note.addClassName("dialog-hint");
        body.add(summary, note);

        Button cancel = Ui.button("Отмена", null, "btn-ghost");
        cancel.addClickListener(event -> dialog.close());

        Button confirm = Ui.button("Купить за " + Ui.money(book.getPrice()), VaadinIcon.CART, "btn-primary");
        confirm.addClickListener(event -> {
            try {
                OrderView order = orderService.purchase(currentUser.getId(), book.getId());
                dialog.close();
                Ui.notifySuccess("Книга «" + book.getTitle() + "» куплена! Заказ №" + order.id()
                        + " на сумму " + Ui.money(order.amount()) + ".");
                refreshCatalog();
            } catch (BusinessException ex) {
                dialog.close();
                Ui.notifyError(ex.getMessage());
                refreshCatalog();
            } catch (RuntimeException ex) {
                log.error("Ошибка оформления покупки книги {}", book.getId(), ex);
                dialog.close();
                Ui.notifyError("Не удалось оформить покупку. Попробуйте ещё раз.");
                refreshCatalog();
            }
        });

        dialog.getFooter().add(cancel, confirm);
        dialog.add(body);
        dialog.open();
    }

    // ---------- Аренда ----------

    private void openRentDialog(Book book) {
        Dialog dialog = baseDialog("Аренда книги", "640px");
        Div body = dialogBody();
        body.add(dialogBook(book));

        Paragraph intro = new Paragraph("Выберите срок аренды — стоимость и дата возврата пересчитаются автоматически.");
        intro.addClassName("dialog-lead");

        RadioButtonGroup<RentalPlan> plans = new RadioButtonGroup<>();
        plans.addClassName("rental-plans");
        plans.setItems(RentalPlan.values());
        plans.setItemLabelGenerator(RentalPlan::getLabel);
        plans.setRenderer(new ComponentRenderer<>(plan -> buildPlanOption(book, plan)));
        plans.setValue(RentalPlan.TWO_WEEKS);

        Button confirm = Ui.button("", VaadinIcon.CHECK, "btn-primary");
        updateRentButton(confirm, book, RentalPlan.TWO_WEEKS);
        plans.addValueChangeListener(event -> updateRentButton(confirm, book, event.getValue()));

        Div note = new Div();
        note.addClassName("rent-note");
        note.add(Ui.icon(VaadinIcon.BELL, "rent-note-icon"));
        note.add(new Span("Мы автоматически напомним о возврате за 3 дня, за 1 день и при просрочке. "
                + "Возврат книги оформляется администратором в магазине."));

        body.add(intro, plans, note);

        Button cancel = Ui.button("Отмена", null, "btn-ghost");
        cancel.addClickListener(event -> dialog.close());

        confirm.addClickListener(event -> {
            RentalPlan plan = plans.getValue();
            if (plan == null) {
                Ui.notifyWarning("Выберите срок аренды.");
                return;
            }
            try {
                OrderView order = orderService.rent(currentUser.getId(), book.getId(), plan);
                dialog.close();
                Ui.notifySuccess("Книга «" + book.getTitle() + "» взята в аренду на " + plan.getLabel()
                        + ". Вернуть до " + Ui.formatDateTime(order.dueAt()) + ". Заказ №" + order.id() + ".");
                refreshCatalog();
            } catch (BusinessException ex) {
                dialog.close();
                Ui.notifyError(ex.getMessage());
                refreshCatalog();
            } catch (RuntimeException ex) {
                log.error("Ошибка оформления аренды книги {}", book.getId(), ex);
                dialog.close();
                Ui.notifyError("Не удалось оформить аренду. Попробуйте ещё раз.");
                refreshCatalog();
            }
        });

        dialog.getFooter().add(cancel, confirm);
        dialog.add(body);
        dialog.open();
    }

    private void updateRentButton(Button button, Book book, RentalPlan plan) {
        RentalPlan effective = plan == null ? RentalPlan.TWO_WEEKS : plan;
        button.setText("Арендовать за " + Ui.money(effective.priceFor(book.getRentalPricePerMonth())));
    }

    private Div buildPlanOption(Book book, RentalPlan plan) {
        LocalDateTime now = LocalDateTime.now(clock);
        BigDecimal price = plan.priceFor(book.getRentalPricePerMonth());

        Div card = new Div();
        card.addClassName("plan-card");

        Div left = new Div();
        left.addClassName("plan-card-main");
        Span name = new Span(plan.getLabel());
        name.addClassName("plan-name");
        Span description = new Span(plan.getDescription());
        description.addClassName("plan-desc");
        left.add(name, description);

        Div right = new Div();
        right.addClassName("plan-card-side");
        Span priceLabel = new Span(Ui.money(price));
        priceLabel.addClassName("plan-price");
        Span due = new Span("вернуть до " + Ui.formatDate(now.plusDays(plan.getDays())));
        due.addClassName("plan-due");
        right.add(priceLabel, due);

        card.add(left, right);
        return card;
    }

    // ---------- Подробности о книге ----------

    private void openDetailsDialog(Book book) {
        Dialog dialog = baseDialog("Подробнее о книге", "840px");
        Div body = dialogBody();

        HorizontalLayout layout = new HorizontalLayout();
        layout.addClassName("details-layout");
        layout.setPadding(false);
        layout.setSpacing(false);
        layout.setWidthFull();
        layout.add(Ui.cover(book.getTitle(), book.getAuthor(), book.getCategory(), "details-cover"));

        Div info = new Div();
        info.addClassName("details-info");

        Div badges = new Div();
        badges.addClassName("details-badges");
        badges.add(Ui.badge(book.getCategory(), "badge-purple"), Ui.availabilityBadge(book));
        badges.add(book.isAvailableForSale() ? Ui.badge("Продажа", "chip-sale") : Ui.badge("Без продажи", "chip-off"));
        badges.add(book.isAvailableForRent() ? Ui.badge("Аренда", "chip-rent") : Ui.badge("Без аренды", "chip-off"));

        H2 title = new H2(book.getTitle());
        title.addClassName("details-title");
        Div meta = new Div("Автор: " + book.getAuthor() + "  ·  Год написания: " + book.getYearWritten()
                + "  ·  Экземпляров в наличии: " + book.getStock());
        meta.addClassName("details-meta");
        Paragraph description = new Paragraph(book.getDescription());
        description.addClassName("details-desc");

        Div priceGrid = new Div();
        priceGrid.addClassName("details-prices");
        priceGrid.add(detailPrice("Покупка", book.isAvailableForSale() ? Ui.money(book.getPrice()) : "недоступна",
                !book.isAvailableForSale()));
        for (RentalPlan plan : RentalPlan.values()) {
            String value = book.isAvailableForRent() ? Ui.money(plan.priceFor(book.getRentalPricePerMonth())) : "недоступна";
            priceGrid.add(detailPrice("Аренда · " + plan.getLabel(), value, !book.isAvailableForRent()));
        }

        info.add(badges, title, meta, description, priceGrid);
        layout.add(info);
        body.add(layout);

        Button close = Ui.button("Закрыть", null, "btn-ghost");
        close.addClickListener(event -> dialog.close());
        dialog.getFooter().add(close);

        if (!admin) {
            if (book.isRentable()) {
                Button rent = Ui.button("Арендовать", VaadinIcon.CLOCK, "btn-outline");
                rent.addClickListener(event -> {
                    dialog.close();
                    openRentDialog(book);
                });
                dialog.getFooter().add(rent);
            }
            if (book.isPurchasable()) {
                Button buy = Ui.button("Купить за " + Ui.money(book.getPrice()), VaadinIcon.CART, "btn-primary");
                buy.addClickListener(event -> {
                    dialog.close();
                    openPurchaseDialog(book);
                });
                dialog.getFooter().add(buy);
            }
        }

        dialog.add(body);
        dialog.open();
    }

    private Div detailPrice(String label, String value, boolean unavailable) {
        Div block = new Div();
        block.addClassName("detail-price");
        if (unavailable) {
            block.addClassName("detail-price-off");
        }
        Span labelSpan = new Span(label);
        labelSpan.addClassName("detail-price-label");
        Span valueSpan = new Span(value);
        valueSpan.addClassName("detail-price-value");
        block.add(labelSpan, valueSpan);
        return block;
    }
}
