package com.synergy.bookshop.ui;

import com.synergy.bookshop.domain.BookStatus;
import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.OrderType;
import com.synergy.bookshop.domain.ReminderType;
import com.synergy.bookshop.service.dto.OrderView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Небольшие UI-хелперы: форматирование, бейджи, обложки, уведомления.
 */
public final class Ui {

    private static final Locale RU = Locale.forLanguageTag("ru");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", RU);
    private static final DateTimeFormatter DATE_SHORT = DateTimeFormatter.ofPattern("d MMM yyyy", RU);

    private Ui() {
    }

    // ---------- Форматирование ----------

    public static String money(BigDecimal value) {
        return number(value) + " ₽";
    }

    public static String number(BigDecimal value) {
        BigDecimal safe = value == null ? BigDecimal.ZERO : value;
        DecimalFormat format = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(RU));
        return format.format(safe);
    }

    public static String formatDateTime(LocalDateTime value) {
        return value == null ? "—" : DATE_TIME.format(value);
    }

    public static String formatDate(LocalDateTime value) {
        return value == null ? "—" : DATE_SHORT.format(value);
    }

    public static String plural(int count, String one, String few, String many) {
        int mod100 = Math.abs(count) % 100;
        int mod10 = mod100 % 10;
        if (mod100 >= 11 && mod100 <= 14) {
            return many;
        }
        if (mod10 == 1) {
            return one;
        }
        if (mod10 >= 2 && mod10 <= 4) {
            return few;
        }
        return many;
    }

    public static String books(int count) {
        return count + " " + plural(count, "книга", "книги", "книг");
    }

    public static String orders(int count) {
        return count + " " + plural(count, "заказ", "заказа", "заказов");
    }

    public static String reminders(int count) {
        return count + " " + plural(count, "напоминание", "напоминания", "напоминаний");
    }

    public static String days(long count) {
        return count + " " + plural((int) count, "день", "дня", "дней");
    }

    public static String hours(long count) {
        return count + " " + plural((int) count, "час", "часа", "часов");
    }

    // ---------- Бейджи ----------

    public static Span badge(String text, String cssClass) {
        Span badge = new Span(text);
        badge.addClassName("badge");
        if (cssClass != null && !cssClass.isBlank()) {
            badge.addClassName(cssClass);
        }
        return badge;
    }

    public static Span statusBadge(OrderStatus status) {
        return badge(status.getLabel(), status.getCssClass());
    }

    public static Span reminderBadge(ReminderType type) {
        return badge(type.getLabel(), type.getCssClass());
    }

    public static Span bookStatusBadge(BookStatus status) {
        return badge(status.getLabel(), status.getCssClass());
    }

    /**
     * Бейдж наличия для карточки книги в каталоге.
     */
    public static Span availabilityBadge(com.synergy.bookshop.domain.Book book) {
        if (book.getStatus() == BookStatus.COMING_SOON) {
            return badge("Скоро в продаже", "badge-warning");
        }
        if (book.getStatus() == BookStatus.DISCONTINUED) {
            return badge("Снята с продажи", "badge-muted");
        }
        if (book.getStock() <= 0) {
            return badge("Нет в наличии", "badge-danger");
        }
        if (book.getStock() <= 2) {
            return badge("Осталось " + book.getStock() + " экз.", "badge-warning");
        }
        return badge("В наличии · " + book.getStock() + " экз.", "badge-success");
    }

    // ---------- Кнопки и иконки ----------

    public static Button button(String text, VaadinIcon icon, String... classNames) {
        Button button = new Button(text);
        if (icon != null) {
            button.setIcon(icon.create());
        }
        if (classNames.length > 0) {
            button.addClassNames(classNames);
        }
        return button;
    }

    public static Button iconButton(VaadinIcon icon, String ariaLabel, String... classNames) {
        Button button = new Button(icon.create());
        button.getElement().setAttribute("aria-label", ariaLabel);
        if (classNames.length > 0) {
            button.addClassNames(classNames);
        }
        return button;
    }

    public static Icon icon(VaadinIcon icon, String... classNames) {
        Icon component = icon.create();
        if (classNames.length > 0) {
            component.addClassNames(classNames);
        }
        return component;
    }

    public static Div iconCircle(VaadinIcon icon, String cssClass) {
        Div circle = new Div(icon(icon));
        circle.addClassNames("icon-circle", cssClass);
        return circle;
    }

    public static Span text(String text, String... classNames) {
        Span span = new Span(text == null ? "" : text);
        if (classNames.length > 0) {
            span.addClassNames(classNames);
        }
        return span;
    }

    public static Div emptyState(VaadinIcon icon, String title, String subtitle) {
        Div empty = new Div();
        empty.addClassName("empty-state");
        Div circle = new Div(icon(icon));
        circle.addClassName("empty-icon");
        Div heading = new Div(new Span(title));
        heading.addClassName("empty-title");
        Div text = new Div(new Span(subtitle));
        text.addClassName("empty-subtitle");
        empty.add(circle, heading, text);
        return empty;
    }

    /**
     * Карточка показателя для панели управления и личного кабинета.
     */
    public static Div statCard(String label, String value, String note, VaadinIcon icon, String tone) {
        Div card = new Div();
        card.addClassName("stat-card");
        Div top = new Div();
        top.addClassName("stat-card-top");
        Span labelSpan = new Span(label);
        labelSpan.addClassName("stat-label");
        Div iconBox = new Div(icon(icon));
        iconBox.addClassNames("stat-icon", "tone-" + tone);
        top.add(labelSpan, iconBox);
        Span valueSpan = new Span(value);
        valueSpan.addClassName("stat-value");
        Span noteSpan = new Span(note);
        noteSpan.addClassName("stat-note");
        card.add(top, valueSpan, noteSpan);
        return card;
    }

    public static Div pageHead(String eyebrow, String title, String lead, Component... actions) {
        Div head = new Div();
        head.addClassName("page-head");
        Div text = new Div();
        text.addClassName("page-head-text");
        Span eyebrowSpan = new Span(eyebrow);
        eyebrowSpan.addClassName("eyebrow");
        Span titleSpan = new Span(title);
        titleSpan.addClassName("page-title");
        Span leadSpan = new Span(lead);
        leadSpan.addClassName("page-lead");
        text.add(eyebrowSpan, titleSpan, leadSpan);
        Div actionBox = new Div(actions);
        actionBox.addClassName("page-head-actions");
        head.add(text, actionBox);
        return head;
    }

    // ---------- Обложки ----------

    public static String coverClass(String category) {
        String key = category == null ? "" : category.trim().toLowerCase(Locale.ROOT);
        return switch (key) {
            case "классика" -> "cover-burgundy";
            case "фэнтези" -> "cover-indigo";
            case "фантастика" -> "cover-teal";
            case "детектив" -> "cover-charcoal";
            case "нон-фикшн", "нон-фикшен", "нонфикшн" -> "cover-ochre";
            case "философия" -> "cover-olive";
            case "антиутопия" -> "cover-slate";
            case "приключения" -> "cover-coral";
            default -> {
                String[] palettes = {"cover-plum", "cover-slate", "cover-olive", "cover-ochre"};
                yield palettes[Math.floorMod(key.hashCode(), palettes.length)];
            }
        };
    }

    /**
     * Декоративная обложка для карточки каталога и окна подробностей.
     * Рисуется средствами CSS, поэтому не зависит от внешних изображений.
     */
    public static Div cover(String title, String author, String category, String... extraClasses) {
        Div cover = new Div();
        cover.addClassNames("book-cover", coverClass(category));
        if (extraClasses.length > 0) {
            cover.addClassNames(extraClasses);
        }
        Span categoryLabel = new Span(category == null ? "Книга" : category);
        categoryLabel.addClassName("cover-category");

        Div center = new Div();
        center.addClassName("cover-center");
        Span titleLabel = new Span(title == null ? "" : title);
        titleLabel.addClassName("cover-title");
        Span authorLabel = new Span(author == null ? "" : author);
        authorLabel.addClassName("cover-author");
        center.add(titleLabel, authorLabel);

        Span mark = new Span("П");
        mark.addClassName("cover-mark");
        cover.add(categoryLabel, center, mark);
        return cover;
    }

    /**
     * Мини-обложка с монограммой для таблиц и списков.
     */
    public static Div miniCover(String title, String category) {
        Div cover = new Div();
        cover.addClassNames("mini-cover", coverClass(category));
        cover.setText(monogram(title));
        return cover;
    }

    public static Div miniCover(com.synergy.bookshop.domain.Book book) {
        return miniCover(book.getTitle(), book.getCategory());
    }

    private static String monogram(String title) {
        if (title == null) {
            return "?";
        }
        String cleaned = title.replaceAll("^[^\\p{L}\\p{N}]+", "").trim();
        if (cleaned.isEmpty()) {
            return "?";
        }
        return cleaned.substring(0, 1).toUpperCase(RU);
    }

    public static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "?";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase(RU);
        }
        return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(RU);
    }

    // ---------- Сроки аренды ----------

    public static boolean isOverdue(OrderView order, LocalDateTime now) {
        return order.isOpenRental() && order.dueAt() != null && !now.isBefore(order.dueAt());
    }

    public static long overdueDays(LocalDateTime dueAt, LocalDateTime now) {
        long seconds = Math.max(1, Duration.between(dueAt, now).getSeconds());
        return (seconds + 86_399) / 86_400;
    }

    /**
     * Текст о сроке возврата для карточек и таблиц.
     */
    public static String dueInfo(OrderView order, LocalDateTime now) {
        if (order.type() == OrderType.PURCHASE) {
            return "—";
        }
        if (order.status() == OrderStatus.RETURNED) {
            return "Возвращена " + formatDateTime(order.returnedAt());
        }
        if (order.dueAt() == null) {
            return "—";
        }
        if (!now.isBefore(order.dueAt())) {
            long days = overdueDays(order.dueAt(), now);
            return "Просрочено на " + days(days);
        }
        Duration left = Duration.between(now, order.dueAt());
        if (left.toMinutes() < 60) {
            return "Осталось менее часа";
        }
        if (left.toHours() < 24) {
            return "Осталось " + hours(left.toHours());
        }
        return "Осталось " + days(left.toDays());
    }

    public static Span dueBadge(OrderView order, LocalDateTime now) {
        if (order.type() == OrderType.PURCHASE) {
            return badge("Покупка завершена", "badge-muted");
        }
        if (order.status() == OrderStatus.RETURNED) {
            return badge("Возвращена", "badge-muted");
        }
        if (order.dueAt() == null) {
            return badge("—", "badge-muted");
        }
        if (!now.isBefore(order.dueAt())) {
            long days = overdueDays(order.dueAt(), now);
            return badge("Просрочено на " + days(days), "badge-danger");
        }
        Duration left = Duration.between(now, order.dueAt());
        if (left.toHours() < 24) {
            return badge("Менее суток", "badge-warning");
        }
        if (left.toDays() <= 3) {
            return badge("Осталось " + days(left.toDays()), "badge-warning");
        }
        return badge("Осталось " + days(left.toDays()), "badge-blue");
    }

    // ---------- Уведомления ----------

    public static void notifySuccess(String message) {
        notify(message, NotificationVariant.SUCCESS);
    }

    public static void notifyError(String message) {
        notify(message, NotificationVariant.ERROR);
    }

    public static void notifyWarning(String message) {
        notify(message, NotificationVariant.WARNING);
    }

    public static void notifyInfo(String message) {
        notify(message, NotificationVariant.INFO);
    }

    private static void notify(String message, NotificationVariant variant) {
        Notification notification = new Notification(message == null ? "" : message, 5000);
        notification.addThemeVariants(variant);
        notification.setPosition(Notification.Position.BOTTOM_END);
        notification.open();
    }

    public static Component spacer() {
        Div spacer = new Div();
        spacer.addClassName("spacer");
        return spacer;
    }
}
