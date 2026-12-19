package com.synergy.bookshop.ui.admin;

import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.OrderType;
import com.synergy.bookshop.service.OrderService;
import com.synergy.bookshop.service.ReminderService;
import com.synergy.bookshop.service.dto.OrderView;
import com.synergy.bookshop.service.dto.ReminderRunResult;
import com.synergy.bookshop.service.dto.ReminderView;
import com.synergy.bookshop.ui.AdminOnlyView;
import com.synergy.bookshop.ui.MainLayout;
import com.synergy.bookshop.ui.Ui;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Все заказы и аренды магазина. Администратор принимает возвраты книг
 * и отправляет читателям ручные напоминания о сроке.
 */
@Route(value = "admin/orders", layout = MainLayout.class)
@PageTitle("Заказы и аренды — Книжный дом «Переплёт»")
@StyleSheet("context://styles.css")
public class AdminOrdersView extends VerticalLayout implements AdminOnlyView, BeforeEnterObserver {

    private static final Logger log = LoggerFactory.getLogger(AdminOrdersView.class);

    private final OrderService orderService;
    private final ReminderService reminderService;
    private final Clock clock;

    private final Div summaryBox = new Div();
    private final TextField searchField = new TextField();
    private final ComboBox<TypeFilter> typeFilter = new ComboBox<>("Тип заказа");
    private final ComboBox<StatusFilter> statusFilter = new ComboBox<>("Статус");
    private final Grid<OrderView> grid = new Grid<>(OrderView.class, false);
    private List<OrderView> allOrders = List.of();

    public AdminOrdersView(OrderService orderService, ReminderService reminderService, Clock clock) {
        this.orderService = orderService;
        this.reminderService = reminderService;
        this.clock = clock;

        addClassName("view-stack");
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Button check = Ui.button("Проверить сроки аренды", VaadinIcon.REFRESH, "btn-primary");
        check.addClickListener(event -> runReminderCheck());

        Button refresh = Ui.button("Обновить", VaadinIcon.ROTATE_RIGHT, "btn-outline");
        refresh.addClickListener(event -> refreshData());

        add(Ui.pageHead("Аренды и продажи", "Заказы и аренды",
                "Принимайте возвраты книг, следите за сроками и отправляйте читателям напоминания.", check, refresh));

        summaryBox.addClassName("mini-stats");
        add(summaryBox);

        searchField.setPlaceholder("Номер заказа, книга или читатель");
        searchField.setPrefixComponent(Ui.icon(VaadinIcon.SEARCH, "field-prefix-icon"));
        searchField.setClearButtonVisible(true);
        searchField.setValueChangeMode(ValueChangeMode.LAZY);
        searchField.setValueChangeTimeout(250);
        searchField.setWidth("320px");
        searchField.addValueChangeListener(event -> updateGrid());

        typeFilter.setItems(TypeFilter.values());
        typeFilter.setItemLabelGenerator(TypeFilter::getLabel);
        typeFilter.setValue(TypeFilter.ALL);
        typeFilter.setWidth("190px");
        typeFilter.addValueChangeListener(event -> {
            if (event.getValue() == null) {
                typeFilter.setValue(TypeFilter.ALL);
            } else {
                updateGrid();
            }
        });

        statusFilter.setItems(StatusFilter.values());
        statusFilter.setItemLabelGenerator(StatusFilter::getLabel);
        statusFilter.setValue(StatusFilter.ALL);
        statusFilter.setWidth("220px");
        statusFilter.addValueChangeListener(event -> {
            if (event.getValue() == null) {
                statusFilter.setValue(StatusFilter.ALL);
            } else {
                updateGrid();
            }
        });

        Div toolbar = new Div(searchField, typeFilter, statusFilter);
        toolbar.addClassName("table-toolbar");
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

    private void configureGrid() {
        grid.addClassName("data-grid");
        grid.addClassName("admin-orders-grid");
        grid.setWidthFull();
        grid.setAllRowsVisible(true);
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);
        grid.setEmptyStateText("Заказы не найдены");

        grid.addComponentColumn(this::orderCell).setHeader("Заказ").setFlexGrow(2);
        grid.addComponentColumn(this::readerCell).setHeader("Читатель").setFlexGrow(1);
        grid.addColumn(order -> order.type() == OrderType.PURCHASE
                        ? "Покупка"
                        : "Аренда · " + (order.rentalPlan() == null ? "—" : order.rentalPlan().getLabel()))
                .setHeader("Тип").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(order -> Ui.money(order.amount())).setHeader("Сумма").setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(order -> Ui.statusBadge(order.status()))
                .setHeader("Статус").setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(this::dueCell).setHeader("Срок возврата").setFlexGrow(1);
        grid.addComponentColumn(this::actionsCell).setHeader("Действия").setAutoWidth(true).setFlexGrow(0);
    }

    private void refreshData() {
        try {
            allOrders = orderService.findAllOrders();
        } catch (RuntimeException ex) {
            log.error("Не удалось загрузить заказы", ex);
            Ui.notifyError("Не удалось загрузить список заказов.");
            allOrders = List.of();
        }
        updateSummary();
        updateGrid();
    }

    private void updateSummary() {
        long active = allOrders.stream().filter(order -> order.status() == OrderStatus.ACTIVE).count();
        long overdue = allOrders.stream().filter(order -> order.status() == OrderStatus.OVERDUE).count();
        long returned = allOrders.stream().filter(order -> order.status() == OrderStatus.RETURNED).count();
        long purchases = allOrders.stream().filter(order -> order.type() == OrderType.PURCHASE).count();
        BigDecimal revenue = allOrders.stream().map(OrderView::amount).reduce(BigDecimal.ZERO, BigDecimal::add);

        summaryBox.removeAll();
        summaryBox.add(miniStat("Всего заказов", String.valueOf(allOrders.size()), "blue"));
        summaryBox.add(miniStat("Активные аренды", String.valueOf(active), "green"));
        summaryBox.add(miniStat("Просрочено", String.valueOf(overdue), overdue > 0 ? "red" : "gold"));
        summaryBox.add(miniStat("Возвращено", String.valueOf(returned), "purple"));
        summaryBox.add(miniStat("Покупок", String.valueOf(purchases), "blue"));
        summaryBox.add(miniStat("Сумма заказов", Ui.money(revenue), "gold"));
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
        String query = searchField.getValue() == null ? "" : searchField.getValue().trim().toLowerCase(Locale.ROOT);
        TypeFilter type = typeFilter.getValue() == null ? TypeFilter.ALL : typeFilter.getValue();
        StatusFilter status = statusFilter.getValue() == null ? StatusFilter.ALL : statusFilter.getValue();

        List<OrderView> filtered = allOrders.stream()
                .filter(order -> type.matches(order))
                .filter(order -> status.matches(order))
                .filter(order -> query.isEmpty()
                        || String.valueOf(order.id()).contains(query)
                        || contains(order.bookTitle(), query)
                        || contains(order.bookAuthor(), query)
                        || contains(order.userName(), query)
                        || contains(order.userEmail(), query))
                .toList();
        grid.setItems(filtered);
    }

    private boolean contains(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    // ---------- Ячейки ----------

    private Div orderCell(OrderView order) {
        Div cell = new Div();
        cell.addClassName("table-book");
        cell.add(Ui.miniCover(order.bookTitle(), order.bookCategory()));
        Div text = new Div();
        text.addClassName("table-book-text");
        text.add(Ui.text(order.bookTitle(), "table-book-title"),
                Ui.text("№" + order.id() + " · " + Ui.formatDateTime(order.createdAt()), "table-book-sub"));
        cell.add(text);
        return cell;
    }

    private Div readerCell(OrderView order) {
        Div cell = new Div();
        cell.addClassName("user-cell");
        cell.add(Ui.text(order.userName(), "user-cell-name"));
        cell.add(Ui.text(order.userEmail(), "user-cell-email"));
        return cell;
    }

    private Div dueCell(OrderView order) {
        LocalDateTime now = LocalDateTime.now(clock);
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
        boolean overdue = order.dueAt() != null && !now.isBefore(order.dueAt());
        cell.add(Ui.text("До " + Ui.formatDate(order.dueAt()), "due-main"));
        cell.add(Ui.text(Ui.dueInfo(order, now), "due-sub" + (overdue ? " due-overdue" : "")));
        return cell;
    }

    private Div actionsCell(OrderView order) {
        Div cell = new Div();
        cell.addClassName("row-actions");
        if (!order.isOpenRental()) {
            cell.add(Ui.text("—", "muted"));
            return cell;
        }
        Button remind = Ui.button("Напомнить", VaadinIcon.BELL, "btn-small", "btn-outline");
        remind.addClickListener(event -> openRemindDialog(order));

        Button accept = Ui.button("Возврат", VaadinIcon.REPLY, "btn-small", "btn-primary");
        accept.addClickListener(event -> openReturnDialog(order));

        cell.add(remind, accept);
        return cell;
    }

    // ---------- Действия ----------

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

    private void openReturnDialog(OrderView order) {
        Dialog dialog = new Dialog();
        dialog.addClassName("app-dialog");
        dialog.setHeaderTitle("Принять возврат книги?");
        dialog.setWidth("560px");
        dialog.setCloseOnOutsideClick(false);

        Div body = new Div();
        body.addClassName("dialog-body");

        Div error = new Div();
        error.addClassName("form-error");
        error.setVisible(false);

        Div book = dialogBook(order);

        LocalDateTime now = LocalDateTime.now(clock);
        Div summary = new Div();
        summary.addClassName("summary-box");
        summary.add(summaryRow("Читатель", order.userName() + " (" + order.userEmail() + ")"));
        summary.add(summaryRow("Срок аренды", order.rentalPlan() == null ? "—" : order.rentalPlan().getLabel()));
        summary.add(summaryRow("Вернуть до", Ui.formatDateTime(order.dueAt())));
        boolean overdue = order.dueAt() != null && !now.isBefore(order.dueAt());
        if (overdue) {
            Div overdueRow = summaryRow("Просрочка", Ui.days(Ui.overdueDays(order.dueAt(), now)));
            overdueRow.addClassName("summary-row-danger");
            summary.add(overdueRow);
        }

        Paragraph note = new Paragraph("После подтверждения аренда закроется, а экземпляр книги вернётся на склад "
                + "и снова станет доступен для покупки и аренды.");
        note.addClassName("dialog-text");

        body.add(error, book, summary, note);

        Button cancel = Ui.button("Отмена", null, "btn-ghost");
        cancel.addClickListener(event -> dialog.close());

        Button confirm = Ui.button("Принять возврат", VaadinIcon.REPLY, "btn-primary");
        confirm.addClickListener(event -> {
            hideError(error);
            try {
                OrderView returned = orderService.returnBook(order.id());
                dialog.close();
                Ui.notifySuccess("Возврат книги «" + returned.bookTitle() + "» принят. Экземпляр возвращён на склад.");
                refreshData();
            } catch (com.synergy.bookshop.service.BusinessException ex) {
                showError(error, ex.getMessage());
            } catch (RuntimeException ex) {
                log.error("Ошибка приёма возврата по заказу №{}", order.id(), ex);
                showError(error, "Не удалось принять возврат. Попробуйте ещё раз.");
            }
        });

        dialog.getFooter().add(cancel, confirm);
        dialog.add(body);
        dialog.open();
    }

    private void openRemindDialog(OrderView order) {
        Dialog dialog = new Dialog();
        dialog.addClassName("app-dialog");
        dialog.setHeaderTitle("Отправить напоминание?");
        dialog.setWidth("560px");
        dialog.setCloseOnOutsideClick(false);

        Div body = new Div();
        body.addClassName("dialog-body");

        Div error = new Div();
        error.addClassName("form-error");
        error.setVisible(false);

        body.add(error, dialogBook(order));

        LocalDateTime now = LocalDateTime.now(clock);
        boolean overdue = order.dueAt() != null && !now.isBefore(order.dueAt());
        Paragraph text = new Paragraph("Читатель " + order.userName() + " получит уведомление на "
                + order.userEmail() + " о том, что срок аренды "
                + (overdue ? "уже истёк " : "истекает ") + Ui.formatDateTime(order.dueAt()) + ". "
                + "Уведомление также появится в личном кабинете читателя.");
        text.addClassName("dialog-text");
        body.add(text);

        Button cancel = Ui.button("Отмена", null, "btn-ghost");
        cancel.addClickListener(event -> dialog.close());

        Button confirm = Ui.button("Отправить напоминание", VaadinIcon.BELL, "btn-primary");
        confirm.addClickListener(event -> {
            hideError(error);
            try {
                ReminderView sent = reminderService.sendManualReminder(order.id());
                dialog.close();
                Ui.notifySuccess("Напоминание отправлено читателю " + sent.userName() + ".");
                refreshData();
            } catch (com.synergy.bookshop.service.BusinessException ex) {
                showError(error, ex.getMessage());
            } catch (RuntimeException ex) {
                log.error("Ошибка отправки ручного напоминания по заказу №{}", order.id(), ex);
                showError(error, "Не удалось отправить напоминание. Попробуйте ещё раз.");
            }
        });

        dialog.getFooter().add(cancel, confirm);
        dialog.add(body);
        dialog.open();
    }

    private Div dialogBook(OrderView order) {
        Div box = new Div();
        box.addClassName("dialog-book");
        box.add(Ui.cover(order.bookTitle(), order.bookAuthor(), order.bookCategory(), "dialog-cover"));
        Div info = new Div();
        info.addClassName("dialog-book-info");
        Span category = new Span(order.bookCategory() + " · заказ №" + order.id());
        category.addClassName("dialog-book-category");
        Span title = new Span(order.bookTitle());
        title.addClassName("dialog-book-title");
        Span author = new Span(order.bookAuthor());
        author.addClassName("dialog-book-author");
        info.add(category, title, author);
        box.add(info);
        return box;
    }

    private Div summaryRow(String label, String value) {
        Div row = new Div();
        row.addClassName("summary-row");
        row.add(new Span(label), new Span(value));
        return row;
    }

    private void showError(Div box, String message) {
        box.setText(message == null ? "Произошла ошибка." : message);
        box.setVisible(true);
    }

    private void hideError(Div box) {
        box.setVisible(false);
        box.setText("");
    }

    // ---------- Фильтры ----------

    private enum TypeFilter {
        ALL("Все типы"),
        PURCHASE("Покупки"),
        RENT("Аренды");

        private final String label;

        TypeFilter(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        boolean matches(OrderView order) {
            return switch (this) {
                case ALL -> true;
                case PURCHASE -> order.type() == OrderType.PURCHASE;
                case RENT -> order.type() == OrderType.RENT;
            };
        }
    }

    private enum StatusFilter {
        ALL("Все статусы"),
        OPEN("Открытые аренды"),
        OVERDUE("Просроченные"),
        RETURNED("Возвращённые"),
        COMPLETED("Завершённые покупки");

        private final String label;

        StatusFilter(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        boolean matches(OrderView order) {
            return switch (this) {
                case ALL -> true;
                case OPEN -> order.isOpenRental();
                case OVERDUE -> order.status() == OrderStatus.OVERDUE;
                case RETURNED -> order.status() == OrderStatus.RETURNED;
                case COMPLETED -> order.status() == OrderStatus.COMPLETED;
            };
        }
    }
}
