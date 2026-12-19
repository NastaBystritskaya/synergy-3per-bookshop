package com.synergy.bookshop.ui;

import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.OrderType;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.service.AuthService;
import com.synergy.bookshop.service.OrderService;
import com.synergy.bookshop.service.dto.OrderView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Личный кабинет читателя: активные аренды с прогрессом срока и история заказов.
 */
@Route(value = "my-orders", layout = MainLayout.class)
@PageTitle("Мои заказы — Книжный дом «Переплёт»")
@StyleSheet("context://styles.css")
public class MyOrdersView extends VerticalLayout implements UserOnlyView, BeforeEnterObserver {

    private final AuthService authService;
    private final OrderService orderService;
    private final Clock clock;
    private final Div content = new Div();

    public MyOrdersView(AuthService authService, OrderService orderService, Clock clock) {
        this.authService = authService;
        this.orderService = orderService;
        this.clock = clock;

        addClassName("view-stack");
        setPadding(false);
        setSpacing(false);
        setWidthFull();
        content.addClassName("view-stack");
        add(content);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        User user = authService.getCurrentUser();
        render(user, orderService.findUserOrders(user.getId()));
    }

    private void render(User user, List<OrderView> orders) {
        LocalDateTime now = LocalDateTime.now(clock);
        content.removeAll();

        RouterLink toCatalog = new RouterLink("Выбрать книгу", CatalogView.class);
        toCatalog.addClassNames("btn", "btn-primary");
        content.add(Ui.pageHead("Личный кабинет", "Мои заказы",
                "Покупки и аренды в одном месте: следите за сроками возврата и историей.", toCatalog));

        long openRentals = orders.stream().filter(OrderView::isOpenRental).count();
        long overdue = orders.stream().filter(order -> Ui.isOverdue(order, now)).count();
        BigDecimal totalPaid = orders.stream().map(OrderView::amount).reduce(BigDecimal.ZERO, BigDecimal::add);

        Div stats = new Div();
        stats.addClassName("stats-grid");
        stats.add(Ui.statCard("Оформлено заказов", String.valueOf(orders.size()), "покупки и аренды",
                VaadinIcon.CART, "blue"));
        stats.add(Ui.statCard("Активные аренды", String.valueOf(openRentals), "книги сейчас на руках",
                VaadinIcon.CLOCK, "green"));
        stats.add(Ui.statCard("Просрочено", String.valueOf(overdue),
                overdue > 0 ? "верните книгу как можно скорее" : "все книги возвращаются вовремя",
                VaadinIcon.WARNING, overdue > 0 ? "red" : "gold"));
        stats.add(Ui.statCard("Всего оплачено", Ui.money(totalPaid), "за покупки и аренду",
                VaadinIcon.MONEY, "gold"));
        content.add(stats);

        content.add(buildActiveRentals(orders, now));
        content.add(buildHistory(orders, now));
    }

    // ---------- Активные аренды ----------

    private Div buildActiveRentals(List<OrderView> orders, LocalDateTime now) {
        List<OrderView> open = orders.stream()
                .filter(OrderView::isOpenRental)
                .sorted(Comparator.comparing(OrderView::dueAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        Div section = new Div();
        section.addClassName("section-block");

        Div head = new Div();
        head.addClassName("section-head");
        H2 title = new H2("Активные аренды");
        title.addClassName("section-title");
        head.add(title, Ui.badge(String.valueOf(open.size()), open.isEmpty() ? "badge-muted" : "badge-blue"));
        section.add(head);

        if (open.isEmpty()) {
            section.add(Ui.emptyState(VaadinIcon.BOOK, "Сейчас на руках нет книг",
                    "Загляните в библиотеку и возьмите что-нибудь почитать — на 2 недели, месяц или сразу на 3 месяца."));
            return section;
        }

        Div list = new Div();
        list.addClassName("rental-list");
        for (OrderView order : open) {
            list.add(buildRentalCard(order, now));
        }
        section.add(list);
        return section;
    }

    private Div buildRentalCard(OrderView order, LocalDateTime now) {
        boolean overdue = Ui.isOverdue(order, now);
        Div card = new Div();
        card.addClassName("rental-card");
        if (overdue) {
            card.addClassName("rental-overdue");
        }

        card.add(Ui.cover(order.bookTitle(), order.bookAuthor(), order.bookCategory(), "rental-cover"));

        Div main = new Div();
        main.addClassName("rental-main");

        Div titleRow = new Div();
        titleRow.addClassName("rental-title-row");
        H3 title = new H3(order.bookTitle());
        title.addClassName("rental-title");
        Span plan = Ui.badge("Аренда · " + (order.rentalPlan() == null ? "" : order.rentalPlan().getLabel()), "badge-purple");
        titleRow.add(title, plan, Ui.dueBadge(order, now));

        Div author = new Div(order.bookAuthor() + " · заказ №" + order.id() + " от " + Ui.formatDate(order.createdAt()));
        author.addClassName("rental-author");

        Div dueLine = new Div();
        dueLine.addClassName("rental-due-line");
        Span dueDate = new Span("Вернуть до " + Ui.formatDateTime(order.dueAt()));
        dueDate.addClassName("rental-due-date");
        Span dueInfo = new Span(Ui.dueInfo(order, now));
        dueInfo.addClassName("rental-due-info");
        if (overdue) {
            dueInfo.addClassName("overdue");
        }
        dueLine.add(dueDate, dueInfo);

        ProgressBar progress = new ProgressBar();
        progress.addClassName("rental-progress");
        if (overdue) {
            progress.addClassName("overdue");
            progress.setValue(1);
        } else {
            progress.setValue(progressValue(order, now));
        }
        progress.setWidthFull();

        Div hint = new Div("Возврат оформляет администратор при визите в магазин. Напоминания приходят автоматически.");
        hint.addClassName("rental-hint");

        main.add(titleRow, author, dueLine, progress, hint);

        Div side = new Div();
        side.addClassName("rental-side");
        Span paidLabel = new Span("Оплачено");
        paidLabel.addClassName("rental-paid-label");
        Span paidValue = new Span(Ui.money(order.amount()));
        paidValue.addClassName("rental-paid-value");
        Button notifications = Ui.button("Уведомления", VaadinIcon.BELL, "btn-outline", "btn-small");
        notifications.addClickListener(event -> {
            UI ui = UI.getCurrent();
            if (ui != null) {
                ui.navigate(NotificationsView.class);
            }
        });
        side.add(paidLabel, paidValue, notifications);

        card.add(main, side);
        return card;
    }

    private double progressValue(OrderView order, LocalDateTime now) {
        if (order.createdAt() == null || order.dueAt() == null) {
            return 0;
        }
        long total = Duration.between(order.createdAt(), order.dueAt()).getSeconds();
        if (total <= 0) {
            return 1;
        }
        long elapsed = Duration.between(order.createdAt(), now).getSeconds();
        double value = (double) elapsed / (double) total;
        return Math.max(0, Math.min(1, value));
    }

    // ---------- История заказов ----------

    private Div buildHistory(List<OrderView> orders, LocalDateTime now) {
        Div section = new Div();
        section.addClassName("section-block");

        Div head = new Div();
        head.addClassName("section-head");
        H2 title = new H2("История заказов");
        title.addClassName("section-title");
        Span count = new Span("Все покупки и аренды, включая завершённые");
        count.addClassName("section-subtitle");
        head.add(title, count);
        section.add(head);

        if (orders.isEmpty()) {
            section.add(Ui.emptyState(VaadinIcon.CART, "Заказов пока нет",
                    "Купите книгу в личную библиотеку или оформите аренду — заказ сразу появится здесь."));
            return section;
        }

        Grid<OrderView> grid = new Grid<>(OrderView.class, false);
        grid.addClassName("data-grid");
        grid.setWidthFull();
        grid.setAllRowsVisible(true);
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);

        grid.addComponentColumn(this::bookCell).setHeader("Книга").setFlexGrow(2);
        grid.addColumn(order -> order.type() == OrderType.PURCHASE
                        ? "Покупка"
                        : "Аренда · " + (order.rentalPlan() == null ? "—" : order.rentalPlan().getLabel()))
                .setHeader("Тип").setFlexGrow(1);
        grid.addColumn(order -> Ui.money(order.amount())).setHeader("Сумма").setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(order -> Ui.statusBadge(order.status()))
                .setHeader("Статус").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(order -> Ui.formatDateTime(order.createdAt()))
                .setHeader("Оформлен").setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(order -> dueCell(order, now)).setHeader("Срок возврата").setFlexGrow(1);
        grid.setItems(orders);

        Div tableCard = new Div(grid);
        tableCard.addClassName("table-card");
        section.add(tableCard);
        return section;
    }

    private Div bookCell(OrderView order) {
        Div cell = new Div();
        cell.addClassName("table-book");
        cell.add(Ui.miniCover(order.bookTitle(), order.bookCategory()));
        Div text = new Div();
        text.addClassName("table-book-text");
        text.add(Ui.text(order.bookTitle(), "table-book-title"), Ui.text(order.bookAuthor(), "table-book-sub"));
        cell.add(text);
        return cell;
    }

    private Div dueCell(OrderView order, LocalDateTime now) {
        Div cell = new Div();
        cell.addClassName("due-cell");
        if (order.type() == OrderType.PURCHASE) {
            cell.add(Ui.text("—", "due-main muted"));
            return cell;
        }
        if (order.status() == OrderStatus.RETURNED) {
            cell.add(Ui.text("Возвращена " + Ui.formatDate(order.returnedAt()), "due-main"));
            cell.add(Ui.text("Срок был " + Ui.formatDate(order.dueAt()), "due-sub muted"));
            return cell;
        }
        boolean overdue = !now.isBefore(order.dueAt());
        cell.add(Ui.text("До " + Ui.formatDate(order.dueAt()), "due-main"));
        cell.add(Ui.text(Ui.dueInfo(order, now), "due-sub" + (overdue ? " due-overdue" : "")));
        return cell;
    }
}
