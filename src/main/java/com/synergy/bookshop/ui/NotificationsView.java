package com.synergy.bookshop.ui;

import com.synergy.bookshop.domain.ReminderType;
import com.synergy.bookshop.service.AuthService;
import com.synergy.bookshop.service.ReminderService;
import com.synergy.bookshop.service.dto.ReminderView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.util.List;

/**
 * Центр уведомлений читателя: напоминания о сроках аренды, отправленные планировщиком
 * или администратором. Непрочитанные уведомления выделяются и считаются в меню.
 */
@Route(value = "notifications", layout = MainLayout.class)
@PageTitle("Уведомления — Книжный дом «Переплёт»")
@StyleSheet("context://styles.css")
public class NotificationsView extends VerticalLayout implements UserOnlyView, BeforeEnterObserver {

    private final AuthService authService;
    private final ReminderService reminderService;
    private final Div content = new Div();

    public NotificationsView(AuthService authService, ReminderService reminderService) {
        this.authService = authService;
        this.reminderService = reminderService;

        addClassName("view-stack");
        setPadding(false);
        setSpacing(false);
        setWidthFull();
        content.addClassName("view-stack");
        add(content);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Long userId = authService.getCurrentUser().getId();
        render(userId);
    }

    private void render(Long userId) {
        List<ReminderView> reminders = reminderService.findUserReminders(userId);
        long unread = reminders.stream().filter(reminder -> !reminder.read()).count();

        content.removeAll();

        Div actions = new Div();
        actions.addClassName("page-head-actions");
        if (unread > 0) {
            Button markAll = Ui.button("Отметить все прочитанными", VaadinIcon.CHECK, "btn-outline");
            markAll.addClickListener(event -> {
                reminderService.markAllRead(userId);
                Ui.notifySuccess("Все уведомления отмечены как прочитанные.");
                navigateToSelf();
            });
            actions.add(markAll);
        }

        content.add(Ui.pageHead("Личный кабинет", "Уведомления",
                "Здесь появляются автоматические напоминания о возврате книг и сообщения администратора.", actions));

        if (reminders.isEmpty()) {
            content.add(Ui.emptyState(VaadinIcon.BELL, "Пока нет уведомлений",
                    "Когда срок аренды будет подходить к концу, мы обязательно напомним — за 3 дня, за 1 день и при просрочке."));
            return;
        }

        Div summary = new Div();
        summary.addClassName("notice-summary");
        summary.add(Ui.icon(VaadinIcon.BELL, "notice-summary-icon"));
        summary.add(new Span(unread > 0
                ? "Непрочитанных: " + unread + " из " + reminders.size() + ". Новые уведомления отмечены цветной полосой."
                : "Все уведомления прочитаны. Хорошего чтения!"));
        content.add(summary);

        Div list = new Div();
        list.addClassName("notification-list");
        for (ReminderView reminder : reminders) {
            list.add(buildCard(reminder, userId));
        }
        content.add(list);
    }

    private Div buildCard(ReminderView reminder, Long userId) {
        Div card = new Div();
        card.addClassName("notification-card");
        if (!reminder.read()) {
            card.addClassName("unread");
        }

        card.add(Ui.iconCircle(iconFor(reminder.type()), "reminder-icon " + toneFor(reminder.type())));

        Div main = new Div();
        main.addClassName("notification-main");

        Div top = new Div();
        top.addClassName("notification-top");
        top.add(Ui.reminderBadge(reminder.type()));
        if (!reminder.read()) {
            top.add(Ui.badge("Новое", "badge-accent"));
        }
        Span date = new Span(Ui.formatDateTime(reminder.createdAt()));
        date.addClassName("notification-date");
        top.add(date);

        Paragraph message = new Paragraph(reminder.message());
        message.addClassName("notification-message");

        String delivery = reminder.delivered()
                ? "письмо отправлено на " + reminder.userEmail()
                : "письмо не доставлено, уведомление доступно в кабинете";
        Div meta = new Div("Книга «" + reminder.bookTitle() + "» · заказ №" + reminder.orderId() + " · " + delivery);
        meta.addClassName("notification-meta");

        main.add(top, message, meta);
        card.add(main);

        if (!reminder.read()) {
            Button read = Ui.button("Прочитано", VaadinIcon.CHECK, "btn-ghost", "btn-small");
            read.addClickListener(event -> {
                reminderService.markRead(reminder.id(), userId);
                navigateToSelf();
            });
            card.add(read);
        }
        return card;
    }

    private VaadinIcon iconFor(ReminderType type) {
        return switch (type) {
            case DUE_IN_3_DAYS -> VaadinIcon.CLOCK;
            case DUE_TOMORROW -> VaadinIcon.HOURGLASS;
            case OVERDUE -> VaadinIcon.WARNING;
            case MANUAL -> VaadinIcon.BELL;
        };
    }

    private String toneFor(ReminderType type) {
        return switch (type) {
            case DUE_IN_3_DAYS -> "tone-blue";
            case DUE_TOMORROW -> "tone-gold";
            case OVERDUE -> "tone-red";
            case MANUAL -> "tone-purple";
        };
    }

    private void navigateToSelf() {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.navigate(NotificationsView.class);
        }
    }
}
