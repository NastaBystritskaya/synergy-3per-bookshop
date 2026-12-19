package com.synergy.bookshop.ui.admin;

import com.synergy.bookshop.domain.OrderType;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.service.AuthService;
import com.synergy.bookshop.service.DashboardService;
import com.synergy.bookshop.service.ReminderService;
import com.synergy.bookshop.service.dto.DashboardStats;
import com.synergy.bookshop.service.dto.OrderView;
import com.synergy.bookshop.service.dto.ReminderRunResult;
import com.synergy.bookshop.service.dto.ReminderView;
import com.synergy.bookshop.ui.AdminOnlyView;
import com.synergy.bookshop.ui.MainLayout;
import com.synergy.bookshop.ui.Ui;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Сводная панель администратора: выручка, заказы, активные и просроченные аренды,
 * ближайшие возвраты и последние напоминания.
 */
@Route(value = "admin", layout = MainLayout.class)
@PageTitle("Панель управления — Книжный дом «Переплёт»")
@StyleSheet("context://styles.css")
public class AdminDashboardView extends VerticalLayout implements AdminOnlyView, BeforeEnterObserver {

    private static final Logger log = LoggerFactory.getLogger(AdminDashboardView.class);

    private final AuthService authService;
    private final DashboardService dashboardService;
    private final ReminderService reminderService;
    private final Clock clock;
    private final Div content = new Div();

    public AdminDashboardView(AuthService authService, DashboardService dashboardService,
                              ReminderService reminderService, Clock clock) {
        this.authService = authService;
        this.dashboardService = dashboardService;
        this.reminderService = reminderService;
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
        render(authService.getCurrentUser());
    }

    private void render(User admin) {
        DashboardStats stats = dashboardService.getStats();
        List<OrderView> nearestReturns = dashboardService.getNearestReturns(5);
        List<OrderView> recentOrders = dashboardService.getRecentOrders(5);
        List<ReminderView> recentReminders = dashboardService.getRecentReminders(4);
        LocalDateTime now = LocalDateTime.now(clock);

        content.removeAll();

        Button check = Ui.button("Проверить сроки аренды", VaadinIcon.REFRESH, "btn-primary");
        check.addClickListener(event -> runReminderCheck());

        RouterLink manage = new RouterLink("Управление книгами", AdminBooksView.class);
        manage.addClassNames("btn", "btn-outline");

        content.add(Ui.pageHead("Администрирование", "Панель управления",
                greeting(admin) + ", " + admin.getFullName()
                        + ". Ключевые показатели книжного дома на " + Ui.formatDate(now) + ".",
                check, manage));

        // ---------- Карточки показателей ----------
        Div statsGrid = new Div();
        statsGrid.addClassName("stats-grid");

        Div revenue = Ui.statCard("Выручка книжного дома", Ui.money(stats.totalRevenue()),
                "продажи " + Ui.money(stats.salesRevenue()) + " · аренда " + Ui.money(stats.rentRevenue()),
                VaadinIcon.MONEY, "light");
        revenue.addClassName("stat-card-accent");
        statsGrid.add(revenue);

        statsGrid.add(Ui.statCard("Заказы", String.valueOf(stats.ordersTotal()),
                "покупок: " + stats.purchasesCount() + " · аренд открыто: " + stats.openRentals(),
                VaadinIcon.CART, "blue"));
        statsGrid.add(Ui.statCard("Просроченные аренды", String.valueOf(stats.overdueRentals()),
                stats.overdueRentals() > 0 ? "нужно связаться с читателями" : "просрочек нет",
                VaadinIcon.WARNING, stats.overdueRentals() > 0 ? "red" : "green"));
        statsGrid.add(Ui.statCard("Книги", String.valueOf(stats.booksTotal()),
                "в витрине: " + stats.booksInStore() + " · доступны сейчас: " + stats.booksAvailableNow(),
                VaadinIcon.BOOK, "green"));
        statsGrid.add(Ui.statCard("Напоминания", String.valueOf(stats.remindersTotal()),
                "непрочитанных читателями: " + stats.unreadReminders(),
                VaadinIcon.BELL, "purple"));
        content.add(statsGrid);

        // ---------- Ближайшие возвраты и последние заказы ----------
        Div columns = new Div();
        columns.addClassName("admin-columns");

        Div returnsPanel = panel("Ближайшие возвраты", "Все аренды", AdminOrdersView.class);
        if (nearestReturns.isEmpty()) {
            returnsPanel.add(emptyNote(VaadinIcon.CLOCK, "Открытых аренд пока нет."));
        } else {
            Div list = new Div();
            list.addClassName("panel-list");
            for (OrderView order : nearestReturns) {
                list.add(returnRow(order, now));
            }
            returnsPanel.add(list);
        }

        Div ordersPanel = panel("Последние заказы", "Все заказы", AdminOrdersView.class);
        if (recentOrders.isEmpty()) {
            ordersPanel.add(emptyNote(VaadinIcon.CART, "Заказов пока нет."));
        } else {
            Div list = new Div();
            list.addClassName("panel-list");
            for (OrderView order : recentOrders) {
                list.add(orderRow(order));
            }
            ordersPanel.add(list);
        }
        columns.add(returnsPanel, ordersPanel);
        content.add(columns);

        // ---------- Последние напоминания ----------
        Div remindersPanel = panel("Последние напоминания", "Журнал напоминаний", AdminRemindersView.class);
        if (recentReminders.isEmpty()) {
            remindersPanel.add(emptyNote(VaadinIcon.BELL, "Напоминаний пока нет. Нажмите «Проверить сроки аренды»."));
        } else {
            Div list = new Div();
            list.addClassName("panel-list");
            for (ReminderView reminder : recentReminders) {
                list.add(reminderRow(reminder));
            }
            remindersPanel.add(list);
        }
        content.add(remindersPanel);
    }

    private String greeting(User admin) {
        int hour = LocalDateTime.now(clock).getHour();
        String name = admin.getFullName() == null ? "" : admin.getFullName().split("\\s+")[0];
        if (hour < 5) {
            return "Доброй ночи, " + name;
        }
        if (hour < 12) {
            return "Доброе утро, " + name;
        }
        if (hour < 18) {
            return "Добрый день, " + name;
        }
        return "Добрый вечер, " + name;
    }

    private void runReminderCheck() {
        try {
            ReminderRunResult result = reminderService.processReminders();
            if (result.totalSent() > 0) {
                Ui.notifySuccess("Проверка завершена. " + result.summary() + ".");
            } else {
                Ui.notifyInfo("Проверка завершена: новых напоминаний нет. Проверено аренд: "
                        + result.checkedRentals() + ".");
            }
            UI ui = UI.getCurrent();
            if (ui != null) {
                ui.navigate(AdminDashboardView.class);
            }
        } catch (RuntimeException ex) {
            log.error("Ошибка ручного запуска проверки напоминаний", ex);
            Ui.notifyError("Не удалось выполнить проверку сроков. Подробности в журнале приложения.");
        }
    }

    // ---------- Панели и строки ----------

    private Div panel(String title, String linkText, Class<? extends com.vaadin.flow.component.Component> route) {
        Div panel = new Div();
        panel.addClassName("panel-card");
        Div head = new Div();
        head.addClassName("panel-head");
        H2 heading = new H2(title);
        heading.addClassName("panel-title");
        RouterLink link = new RouterLink(linkText + " →", route);
        link.addClassName("panel-link");
        head.add(heading, link);
        panel.add(head);
        return panel;
    }

    private Div emptyNote(VaadinIcon icon, String text) {
        Div note = new Div(Ui.icon(icon), new Span(text));
        note.addClassName("panel-empty");
        return note;
    }

    private Div returnRow(OrderView order, LocalDateTime now) {
        Div row = new Div();
        row.addClassName("panel-row");

        row.add(Ui.miniCover(order.bookTitle(), order.bookCategory()));

        Div main = new Div();
        main.addClassName("panel-row-main");
        main.add(Ui.text(order.bookTitle(), "panel-row-title"),
                Ui.text(order.userName() + " · заказ №" + order.id(), "panel-row-sub"));

        Div side = new Div();
        side.addClassName("panel-row-side");
        side.add(Ui.dueBadge(order, now));
        side.add(Ui.text("до " + Ui.formatDate(order.dueAt()), "panel-row-sub"));
        row.add(main, side);
        return row;
    }

    private Div orderRow(OrderView order) {
        Div row = new Div();
        row.addClassName("panel-row");

        Div iconBox = Ui.iconCircle(order.type() == OrderType.PURCHASE ? VaadinIcon.CART : VaadinIcon.CLOCK,
                order.type() == OrderType.PURCHASE ? "tone-blue" : "tone-purple");
        iconBox.addClassName("panel-row-icon");
        row.add(iconBox);

        Div main = new Div();
        main.addClassName("panel-row-main");
        String type = order.type() == OrderType.PURCHASE
                ? "Покупка"
                : "Аренда · " + (order.rentalPlan() == null ? "—" : order.rentalPlan().getLabel());
        main.add(Ui.text("№" + order.id() + " · " + order.bookTitle(), "panel-row-title"),
                Ui.text(order.userName() + " · " + type + " · " + Ui.formatDate(order.createdAt()), "panel-row-sub"));

        Div side = new Div();
        side.addClassName("panel-row-side");
        side.add(Ui.text(Ui.money(order.amount()), "panel-row-amount"));
        side.add(Ui.statusBadge(order.status()));
        row.add(main, side);
        return row;
    }

    private Div reminderRow(ReminderView reminder) {
        Div row = new Div();
        row.addClassName("panel-row");

        Div iconBox = Ui.iconCircle(VaadinIcon.BELL, reminder.type().getCssClass().equals("badge-danger")
                ? "tone-red" : "tone-gold");
        iconBox.addClassName("panel-row-icon");
        row.add(iconBox);

        Div main = new Div();
        main.addClassName("panel-row-main");
        Div top = new Div();
        top.addClassName("panel-row-top");
        top.add(Ui.reminderBadge(reminder.type()));
        top.add(Ui.text(Ui.formatDateTime(reminder.createdAt()), "panel-row-sub"));
        Span message = new Span(reminder.message());
        message.addClassName("panel-row-message");
        main.add(top, message);
        row.add(main);

        Span state = reminder.read()
                ? Ui.badge("Прочитано", "badge-muted")
                : Ui.badge("Новое", "badge-accent");
        row.add(state);
        return row;
    }
}
