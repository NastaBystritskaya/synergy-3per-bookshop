package com.synergy.bookshop.ui.admin;

import com.synergy.bookshop.domain.ReminderType;
import com.synergy.bookshop.service.ReminderService;
import com.synergy.bookshop.service.dto.ReminderRunResult;
import com.synergy.bookshop.service.dto.ReminderView;
import com.synergy.bookshop.ui.AdminOnlyView;
import com.synergy.bookshop.ui.MainLayout;
import com.synergy.bookshop.ui.Ui;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Журнал напоминаний об окончании аренды: что, кому и когда отправлено,
 * прочитано ли уведомление читателем. Здесь же можно запустить проверку вручную.
 */
@Route(value = "admin/reminders", layout = MainLayout.class)
@PageTitle("Напоминания — Книжный дом «Переплёт»")
@StyleSheet("context://styles.css")
public class AdminRemindersView extends VerticalLayout implements AdminOnlyView, BeforeEnterObserver {

    private static final Logger log = LoggerFactory.getLogger(AdminRemindersView.class);

    private final ReminderService reminderService;

    private final Div summaryBox = new Div();
    private final ComboBox<TypeFilter> typeFilter = new ComboBox<>("Тип напоминания");
    private final Grid<ReminderView> grid = new Grid<>(ReminderView.class, false);
    private List<ReminderView> allReminders = List.of();

    public AdminRemindersView(ReminderService reminderService) {
        this.reminderService = reminderService;

        addClassName("view-stack");
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Button check = Ui.button("Проверить сейчас", VaadinIcon.REFRESH, "btn-primary");
        check.addClickListener(event -> runReminderCheck());

        Button refresh = Ui.button("Обновить журнал", VaadinIcon.ROTATE_RIGHT, "btn-outline");
        refresh.addClickListener(event -> refreshData());

        add(Ui.pageHead("Уведомления читателей", "Напоминания о сроках аренды",
                "Журнал автоматических и ручных напоминаний: кому, по какой книге и когда отправлено.", check, refresh));

        add(buildScheduleCard());

        summaryBox.addClassName("mini-stats");
        add(summaryBox);

        typeFilter.setItems(TypeFilter.values());
        typeFilter.setItemLabelGenerator(TypeFilter::getLabel);
        typeFilter.setValue(TypeFilter.ALL);
        typeFilter.setWidth("260px");
        typeFilter.addValueChangeListener(event -> {
            if (event.getValue() == null) {
                typeFilter.setValue(TypeFilter.ALL);
            } else {
                updateGrid();
            }
        });

        Div toolbar = new Div(typeFilter);
        toolbar.addClassName("table-toolbar");
        Div hint = new Div(Ui.icon(VaadinIcon.INFO_CIRCLE),
                new Span("Напоминания отправляются на e-mail читателя и дублируются в его личном кабинете. "
                        + "В демо-режиме письма записываются в журнал приложения."));
        hint.addClassName("table-toolbar-hint");
        toolbar.add(hint);
        add(toolbar);

        configureGrid();
        Div tableCard = new Div(grid);
        tableCard.addClassName("table-card");
        add(tableCard);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        refreshData();
    }

    private Div buildScheduleCard() {
        Div card = new Div();
        card.addClassName("schedule-card");

        Div intro = new Div();
        intro.addClassName("schedule-intro");
        Div iconBox = new Div(Ui.icon(VaadinIcon.CLOCK));
        iconBox.addClassName("schedule-icon");
        Div text = new Div();
        H2 title = new H2("Как работает авторассылка");
        title.addClassName("schedule-title");
        Span subtitle = new Span("Планировщик запускается при старте приложения и далее каждый час. "
                + "Повторный запуск не создаёт дублей.");
        subtitle.addClassName("schedule-subtitle");
        text.add(title, subtitle);
        intro.add(iconBox, text);

        Div steps = new Div();
        steps.addClassName("schedule-steps");
        steps.add(step("1", "За 3 дня до срока", "Первое письмо: пора спланировать возврат книги.", "step-blue"));
        steps.add(step("2", "За 1 день до срока", "Второе письмо: осталось менее суток.", "step-gold"));
        steps.add(step("3", "После истечения срока", "Аренда получает статус «Просрочена», письмо повторяется не чаще раза в сутки.", "step-red"));
        steps.add(step("4", "Ручное напоминание", "Администратор может отправить письмо в любой момент из раздела «Заказы и аренды».", "step-purple"));

        card.add(intro, steps);
        return card;
    }

    private Div step(String number, String title, String description, String tone) {
        Div step = new Div();
        step.addClassName("schedule-step");
        Div badge = new Div(new Span(number));
        badge.addClassNames("step-number", tone);
        Div text = new Div();
        text.addClassName("step-text");
        Span heading = new Span(title);
        heading.addClassName("step-title");
        Span desc = new Span(description);
        desc.addClassName("step-desc");
        text.add(heading, desc);
        step.add(badge, text);
        return step;
    }

    private void configureGrid() {
        grid.addClassName("data-grid");
        grid.addClassName("admin-reminders-grid");
        grid.setWidthFull();
        grid.setAllRowsVisible(true);
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);
        grid.setEmptyStateText("Напоминаний пока нет — нажмите «Проверить сейчас»");

        grid.addComponentColumn(this::typeCell).setHeader("Напоминание").setFlexGrow(3);
        grid.addComponentColumn(this::readerCell).setHeader("Получатель").setFlexGrow(1);
        grid.addComponentColumn(this::orderCell).setHeader("Книга и заказ").setFlexGrow(1);
        grid.addColumn(reminder -> Ui.formatDateTime(reminder.createdAt()))
                .setHeader("Отправлено").setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(this::readCell).setHeader("Прочитано").setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(this::deliveryCell).setHeader("Письмо").setAutoWidth(true).setFlexGrow(0);
    }

    private void refreshData() {
        try {
            allReminders = reminderService.findAllReminders();
        } catch (RuntimeException ex) {
            log.error("Не удалось загрузить журнал напоминаний", ex);
            Ui.notifyError("Не удалось загрузить журнал напоминаний.");
            allReminders = List.of();
        }
        updateSummary();
        updateGrid();
    }

    private void updateSummary() {
        long unread = allReminders.stream().filter(reminder -> !reminder.read()).count();
        long overdue = allReminders.stream().filter(reminder -> reminder.type() == ReminderType.OVERDUE).count();
        long manual = allReminders.stream().filter(reminder -> reminder.type() == ReminderType.MANUAL).count();
        long delivered = allReminders.stream().filter(ReminderView::delivered).count();

        summaryBox.removeAll();
        summaryBox.add(miniStat("Всего напоминаний", String.valueOf(allReminders.size()), "blue"));
        summaryBox.add(miniStat("Не прочитано", String.valueOf(unread), unread > 0 ? "gold" : "green"));
        summaryBox.add(miniStat("О просрочке", String.valueOf(overdue), overdue > 0 ? "red" : "green"));
        summaryBox.add(miniStat("Ручных", String.valueOf(manual), "purple"));
        summaryBox.add(miniStat("Писем доставлено", String.valueOf(delivered), "green"));
    }

    private Div miniStat(String label, String value, String tone) {
        Div stat = new Div();
        stat.addClassNames("mini-stat", "mini-stat-" + tone);
        Span labelSpan = new Span(label);
        labelSpan.addClassName("mini-stat-label");
        Span valueSpan = new Span(value);
        valueSpan.addClassName("mini-stat-value");
        stat.add(labelSpan, valueSpan);
        return stat;
    }

    private void updateGrid() {
        TypeFilter type = typeFilter.getValue() == null ? TypeFilter.ALL : typeFilter.getValue();
        grid.setItems(allReminders.stream().filter(type::matches).toList());
    }

    // ---------- Ячейки ----------

    private Div typeCell(ReminderView reminder) {
        Div cell = new Div();
        cell.addClassName("reminder-cell");
        Div top = new Div();
        top.addClassName("reminder-cell-top");
        top.add(Ui.reminderBadge(reminder.type()));
        cell.add(top);
        Span message = new Span(reminder.message());
        message.addClassName("reminder-cell-message");
        cell.add(message);
        return cell;
    }

    private Div readerCell(ReminderView reminder) {
        Div cell = new Div();
        cell.addClassName("user-cell");
        cell.add(Ui.text(reminder.userName(), "user-cell-name"));
        cell.add(Ui.text(reminder.userEmail(), "user-cell-email"));
        return cell;
    }

    private Div orderCell(ReminderView reminder) {
        Div cell = new Div();
        cell.addClassName("table-book");
        cell.add(Ui.miniCover(reminder.bookTitle(), reminder.bookAuthor()));
        Div text = new Div();
        text.addClassName("table-book-text");
        text.add(Ui.text(reminder.bookTitle(), "table-book-title"),
                Ui.text("№" + reminder.orderId() + " · " + reminder.bookAuthor(), "table-book-sub"));
        cell.add(text);
        return cell;
    }

    private Div readCell(ReminderView reminder) {
        Div cell = new Div();
        cell.addClassName("cell-inline");
        cell.add(reminder.read() ? Ui.badge("Прочитано", "badge-success") : Ui.badge("Не прочитано", "badge-warning"));
        return cell;
    }

    private Div deliveryCell(ReminderView reminder) {
        Div cell = new Div();
        cell.addClassName("cell-inline");
        cell.add(reminder.delivered() ? Ui.badge("Доставлено", "badge-blue") : Ui.badge("Не доставлено", "badge-danger"));
        return cell;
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
            refreshData();
        } catch (RuntimeException ex) {
            log.error("Ошибка запуска проверки напоминаний", ex);
            Ui.notifyError("Не удалось выполнить проверку сроков. Подробности в журнале приложения.");
        }
    }

    private enum TypeFilter {
        ALL("Все напоминания"),
        DUE_IN_3_DAYS("За 3 дня до срока"),
        DUE_TOMORROW("За 1 день до срока"),
        OVERDUE("Просрочка возврата"),
        MANUAL("Ручные напоминания");

        private final String label;

        TypeFilter(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        boolean matches(ReminderView reminder) {
            return switch (this) {
                case ALL -> true;
                case DUE_IN_3_DAYS -> reminder.type() == ReminderType.DUE_IN_3_DAYS;
                case DUE_TOMORROW -> reminder.type() == ReminderType.DUE_TOMORROW;
                case OVERDUE -> reminder.type() == ReminderType.OVERDUE;
                case MANUAL -> reminder.type() == ReminderType.MANUAL;
            };
        }
    }
}
