package com.synergy.bookshop.ui.admin;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.BookStatus;
import com.synergy.bookshop.service.BookService;
import com.synergy.bookshop.service.BusinessException;
import com.synergy.bookshop.ui.AdminOnlyView;
import com.synergy.bookshop.ui.MainLayout;
import com.synergy.bookshop.ui.Ui;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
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
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextArea;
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
import java.time.Year;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Управление каталогом: добавление, редактирование и удаление книг,
 * изменение цен, остатков, статусов и доступности для покупки/аренды.
 */
@Route(value = "admin/books", layout = MainLayout.class)
@PageTitle("Управление книгами — Книжный дом «Переплёт»")
@StyleSheet("context://styles.css")
public class AdminBooksView extends VerticalLayout implements AdminOnlyView, BeforeEnterObserver {

    private static final Logger log = LoggerFactory.getLogger(AdminBooksView.class);

    private final BookService bookService;
    private final Clock clock;

    private final Div summaryBox = new Div();
    private final TextField searchField = new TextField();
    private final Grid<Book> grid = new Grid<>(Book.class, false);
    private List<Book> allBooks = List.of();

    public AdminBooksView(BookService bookService, Clock clock) {
        this.bookService = bookService;
        this.clock = clock;

        addClassName("view-stack");
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Button add = Ui.button("Добавить книгу", VaadinIcon.PLUS, "btn-primary");
        add.addClickListener(event -> openBookDialog(null));

        add(Ui.pageHead("Каталог", "Управление книгами",
                "Добавляйте новинки, меняйте цены, статусы, остатки и доступность книг для покупки и аренды.", add));

        summaryBox.addClassName("mini-stats");
        add(summaryBox);

        searchField.setPlaceholder("Поиск по названию, автору или категории");
        searchField.setPrefixComponent(Ui.icon(VaadinIcon.SEARCH, "field-prefix-icon"));
        searchField.setClearButtonVisible(true);
        searchField.setValueChangeMode(ValueChangeMode.LAZY);
        searchField.setValueChangeTimeout(300);
        searchField.setWidth("380px");
        searchField.addValueChangeListener(event -> updateGrid());

        Div toolbar = new Div(searchField);
        Div toolbarHint = new Div(Ui.icon(VaadinIcon.INFO_CIRCLE), new Span("Изменения сразу отображаются в витрине читателей."));
        toolbarHint.addClassName("table-toolbar-hint");
        toolbar.addClassName("table-toolbar");
        toolbar.add(toolbarHint);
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
        grid.addClassName("admin-books-grid");
        grid.setWidthFull();
        grid.setAllRowsVisible(true);
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);

        grid.addComponentColumn(this::bookCell)
                .setHeader("Книга")
                .setFlexGrow(2)
                .setSortable(true)
                .setComparator(Comparator.comparing(Book::getTitle, String.CASE_INSENSITIVE_ORDER));
        grid.addColumn(Book::getAuthor).setHeader("Автор").setFlexGrow(1).setSortable(true);
        grid.addColumn(Book::getCategory).setHeader("Категория").setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(Book::getYearWritten).setHeader("Год").setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(book -> Ui.money(book.getPrice()))
                .setHeader("Цена").setAutoWidth(true).setFlexGrow(0)
                .setSortable(true).setComparator(Comparator.comparing(Book::getPrice));
        grid.addColumn(book -> Ui.money(book.getRentalPricePerMonth()))
                .setHeader("Аренда / мес.").setAutoWidth(true).setFlexGrow(0)
                .setSortable(true).setComparator(Comparator.comparing(Book::getRentalPricePerMonth));
        grid.addComponentColumn(this::stockCell)
                .setHeader("Остаток").setAutoWidth(true).setFlexGrow(0)
                .setSortable(true).setComparator(Comparator.comparingInt(Book::getStock));
        grid.addComponentColumn(book -> Ui.bookStatusBadge(book.getStatus()))
                .setHeader("Статус").setAutoWidth(true).setFlexGrow(0)
                .setSortable(true).setComparator(Comparator.comparing(Book::getStatus));
        grid.addComponentColumn(this::availabilityCell).setHeader("Доступность").setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(this::actionsCell).setHeader("Действия").setAutoWidth(true).setFlexGrow(0);
        grid.setEmptyStateText("Книги не найдены");
    }

    private void refreshData() {
        allBooks = bookService.findAllForAdmin();
        updateSummary();
        updateGrid();
    }

    private void updateSummary() {
        summaryBox.removeAll();
        long sale = allBooks.stream().filter(Book::isPurchasable).count();
        long rent = allBooks.stream().filter(Book::isRentable).count();
        long archived = allBooks.stream().filter(book -> book.getStatus() == BookStatus.DISCONTINUED).count();
        long outOfStock = allBooks.stream().filter(book -> book.getStatus() == BookStatus.AVAILABLE && book.getStock() <= 0).count();
        summaryBox.add(miniStat("Всего книг", String.valueOf(allBooks.size()), "blue"));
        summaryBox.add(miniStat("Можно купить", String.valueOf(sale), "green"));
        summaryBox.add(miniStat("Можно арендовать", String.valueOf(rent), "purple"));
        summaryBox.add(miniStat("Нет в наличии", String.valueOf(outOfStock), outOfStock > 0 ? "red" : "gold"));
        summaryBox.add(miniStat("Снято с продажи", String.valueOf(archived), "gold"));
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
        List<Book> filtered = allBooks.stream()
                .filter(book -> query.isEmpty()
                        || contains(book.getTitle(), query)
                        || contains(book.getAuthor(), query)
                        || contains(book.getCategory(), query))
                .toList();
        grid.setItems(filtered);
    }

    private boolean contains(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    // ---------- Ячейки таблицы ----------

    private Div bookCell(Book book) {
        Div cell = new Div();
        cell.addClassName("table-book");
        cell.add(Ui.miniCover(book));
        Div text = new Div();
        text.addClassName("table-book-text");
        text.add(Ui.text(book.getTitle(), "table-book-title"),
                Ui.text(book.getAuthor() + " · " + book.getYearWritten(), "table-book-sub"));
        cell.add(text);
        return cell;
    }

    private Div stockCell(Book book) {
        Div cell = new Div();
        cell.addClassName("cell-inline");
        if (book.getStock() <= 0) {
            cell.add(Ui.badge("0 шт. · нет", "badge-danger"));
        } else if (book.getStock() <= 2) {
            cell.add(Ui.badge(book.getStock() + " шт.", "badge-warning"));
        } else {
            cell.add(Ui.badge(book.getStock() + " шт.", "badge-muted"));
        }
        return cell;
    }

    private Div availabilityCell(Book book) {
        Div cell = new Div();
        cell.addClassName("availability-cell");
        cell.add(book.isAvailableForSale() ? Ui.badge("Продажа", "chip-sale") : Ui.badge("Без продажи", "chip-off"));
        cell.add(book.isAvailableForRent() ? Ui.badge("Аренда", "chip-rent") : Ui.badge("Без аренды", "chip-off"));
        return cell;
    }

    private Div actionsCell(Book book) {
        Div cell = new Div();
        cell.addClassName("row-actions");

        Button edit = Ui.button("Изменить", VaadinIcon.EDIT, "btn-small", "btn-outline");
        edit.addClickListener(event -> openBookDialog(book));

        Button delete = Ui.button("Удалить", VaadinIcon.TRASH, "btn-small", "btn-danger-ghost");
        delete.addClickListener(event -> openDeleteDialog(book));

        cell.add(edit, delete);
        return cell;
    }

    // ---------- Диалог добавления / редактирования ----------

    private void openBookDialog(Book existing) {
        boolean isNew = existing == null;
        int currentYear = Year.now(clock).getValue();

        Dialog dialog = new Dialog();
        dialog.addClassName("app-dialog");
        dialog.addClassName("book-dialog");
        dialog.setHeaderTitle(isNew ? "Новая книга" : "Редактирование книги");
        dialog.setWidth("800px");
        dialog.setCloseOnOutsideClick(false);

        Div body = new Div();
        body.addClassName("dialog-body");

        Div error = new Div();
        error.addClassName("form-error");
        error.setVisible(false);

        TextField title = new TextField("Название книги *");
        title.setMaxLength(200);
        title.setPlaceholder("Например, Мастер и Маргарита");
        title.setWidthFull();
        title.setValue(isNew ? "" : nullToEmpty(existing.getTitle()));

        TextField author = new TextField("Автор *");
        author.setMaxLength(150);
        author.setPlaceholder("Имя и фамилия автора");
        author.setWidthFull();
        author.setValue(isNew ? "" : nullToEmpty(existing.getAuthor()));

        ComboBox<String> category = new ComboBox<>("Категория *");
        category.setItems(bookService.findCategories(true));
        category.setAllowCustomValue(true);
        category.setPlaceholder("Выберите или введите свою");
        category.setHelperText("Можно выбрать из списка или ввести новую категорию.");
        category.setWidthFull();
        if (!isNew) {
            category.setValue(existing.getCategory());
        }

        NumberField year = new NumberField("Год написания *");
        year.setMin(1);
        year.setMax(currentYear);
        year.setStep(1);
        year.setPlaceholder("например, 1967");
        year.setHelperText("От 1 до " + currentYear + " года.");
        year.setWidthFull();
        if (!isNew && existing.getYearWritten() != null) {
            year.setValue(existing.getYearWritten().doubleValue());
        }

        NumberField price = new NumberField("Цена покупки, ₽ *");
        price.setMin(0.01);
        price.setMax(1_000_000);
        price.setStep(10);
        price.setPlaceholder("например, 990");
        price.setWidthFull();
        if (!isNew && existing.getPrice() != null) {
            price.setValue(existing.getPrice().doubleValue());
        }

        NumberField rentalPrice = new NumberField("Аренда за месяц, ₽ *");
        rentalPrice.setMin(0.01);
        rentalPrice.setMax(1_000_000);
        rentalPrice.setStep(10);
        rentalPrice.setPlaceholder("например, 300");
        rentalPrice.setHelperText("2 недели — 60% от месячной цены, 1 месяц — 100%, 3 месяца — 250%.");
        rentalPrice.setWidthFull();
        if (!isNew && existing.getRentalPricePerMonth() != null) {
            rentalPrice.setValue(existing.getRentalPricePerMonth().doubleValue());
        }

        NumberField stock = new NumberField("Экземпляров в наличии *");
        stock.setMin(0);
        stock.setMax(100_000);
        stock.setStep(1);
        stock.setHelperText("Сколько книг доступно для покупки и аренды прямо сейчас.");
        stock.setWidthFull();
        stock.setValue(isNew ? 1.0 : (double) existing.getStock());

        ComboBox<BookStatus> status = new ComboBox<>("Статус книги *");
        status.setItems(BookStatus.values());
        status.setItemLabelGenerator(BookStatus::getLabel);
        status.setValue(isNew || existing.getStatus() == null ? BookStatus.AVAILABLE : existing.getStatus());
        status.setHelperText("«Снята с продажи» скрывает книгу из витрины, но сохраняет историю заказов.");
        status.setWidthFull();

        Checkbox sale = new Checkbox("Доступна для покупки");
        sale.setValue(isNew || existing.isAvailableForSale());
        Checkbox rent = new Checkbox("Доступна для аренды");
        rent.setValue(isNew || existing.isAvailableForRent());
        Div checkboxes = new Div(sale, rent);
        checkboxes.addClassName("checkbox-row");

        TextArea description = new TextArea("Описание *");
        description.setMaxLength(4000);
        description.setPlaceholder("О чём книга и почему её стоит прочитать");
        description.setHeight("130px");
        description.setWidthFull();
        description.setValue(isNew ? "" : nullToEmpty(existing.getDescription()));

        Div form = new Div();
        form.addClassName("form-grid");
        form.add(formField(title), formField(author));
        form.add(formField(category), formField(year));
        form.add(formField(price), formField(rentalPrice));
        form.add(formField(stock), formField(status));
        form.add(fullField(checkboxes));
        form.add(fullField(description));

        body.add(error, form);

        Button cancel = Ui.button("Отмена", null, "btn-ghost");
        cancel.addClickListener(event -> dialog.close());

        Button save = Ui.button(isNew ? "Добавить книгу" : "Сохранить изменения", VaadinIcon.CHECK, "btn-primary");
        save.addClickListener(event -> {
            hideError(error);
            try {
                Double stockValue = stock.getValue();
                if (stockValue == null || stockValue.isNaN() || stockValue.isInfinite()) {
                    showError(error, "Укажите количество экземпляров (0 или больше).");
                    return;
                }

                Book formBook = new Book();
                if (!isNew) {
                    formBook.setId(existing.getId());
                }
                formBook.setTitle(title.getValue());
                formBook.setAuthor(author.getValue());
                formBook.setCategory(category.getValue());
                formBook.setYearWritten(year.getValue() == null ? null : (int) Math.round(year.getValue()));
                formBook.setDescription(description.getValue());
                formBook.setPrice(toBigDecimal(price.getValue()));
                formBook.setRentalPricePerMonth(toBigDecimal(rentalPrice.getValue()));
                formBook.setStock((int) Math.round(stockValue));
                formBook.setStatus(status.getValue());
                formBook.setAvailableForSale(Boolean.TRUE.equals(sale.getValue()));
                formBook.setAvailableForRent(Boolean.TRUE.equals(rent.getValue()));

                Book saved = bookService.saveBook(formBook);
                dialog.close();
                Ui.notifySuccess(isNew
                        ? "Книга «" + saved.getTitle() + "» добавлена в каталог."
                        : "Изменения книги «" + saved.getTitle() + "» сохранены.");
                refreshData();
            } catch (BusinessException ex) {
                showError(error, ex.getMessage());
            } catch (RuntimeException ex) {
                log.error("Ошибка сохранения книги", ex);
                showError(error, "Не удалось сохранить книгу. Попробуйте ещё раз.");
            }
        });

        dialog.getFooter().add(cancel, save);
        dialog.add(body);
        dialog.open();
    }

    private Div formField(Component field) {
        Div wrapper = new Div(field);
        wrapper.addClassName("form-field");
        return wrapper;
    }

    private Div fullField(Component field) {
        Div wrapper = new Div(field);
        wrapper.addClassNames("form-field", "form-full");
        return wrapper;
    }

    private void openDeleteDialog(Book book) {
        Dialog dialog = new Dialog();
        dialog.addClassName("app-dialog");
        dialog.setHeaderTitle("Удалить книгу?");
        dialog.setWidth("560px");
        dialog.setCloseOnOutsideClick(false);

        Div body = new Div();
        body.addClassName("dialog-body");

        Div error = new Div();
        error.addClassName("form-error");
        error.setVisible(false);

        Paragraph text = new Paragraph("Книга «" + book.getTitle() + "» будет удалена из каталога без возможности восстановления. "
                + "Если по ней уже есть заказы, удаление будет отклонено: снимите книгу с продажи, "
                + "чтобы скрыть её из витрины и сохранить историю.");
        text.addClassName("dialog-text");

        body.add(error, text);

        Button cancel = Ui.button("Отмена", null, "btn-ghost");
        cancel.addClickListener(event -> dialog.close());

        Button delete = Ui.button("Удалить книгу", VaadinIcon.TRASH, "btn-danger");
        delete.addClickListener(event -> {
            hideError(error);
            try {
                bookService.deleteBook(book.getId());
                dialog.close();
                Ui.notifySuccess("Книга «" + book.getTitle() + "» удалена из каталога.");
                refreshData();
            } catch (BusinessException ex) {
                showError(error, ex.getMessage());
            } catch (RuntimeException ex) {
                log.error("Ошибка удаления книги {}", book.getId(), ex);
                showError(error, "Не удалось удалить книгу. Попробуйте ещё раз.");
            }
        });

        dialog.getFooter().add(cancel, delete);
        dialog.add(body);
        dialog.open();
    }

    private BigDecimal toBigDecimal(Double value) {
        if (value == null || value.isNaN() || value.isInfinite()) {
            return null;
        }
        return BigDecimal.valueOf(value);
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private void showError(Div box, String message) {
        box.setText(message == null ? "Произошла ошибка." : message);
        box.setVisible(true);
    }

    private void hideError(Div box) {
        box.setVisible(false);
        box.setText("");
    }
}
