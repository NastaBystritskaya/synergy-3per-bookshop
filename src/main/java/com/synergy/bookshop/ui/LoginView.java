package com.synergy.bookshop.ui;

import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.security.AuthContext;
import com.synergy.bookshop.service.AuthService;
import com.synergy.bookshop.service.BusinessException;
import com.synergy.bookshop.ui.admin.AdminDashboardView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Route(value = "login", autoLayout = false)
@PageTitle("Вход — Книжный дом «Переплёт»")
@StyleSheet("context://styles.css")
public class LoginView extends HorizontalLayout implements BeforeEnterObserver {

    private static final Logger log = LoggerFactory.getLogger(LoginView.class);

    private final AuthService authService;

    private final TextField loginField = new TextField("Логин или e-mail");
    private final PasswordField passwordField = new PasswordField("Пароль");
    private final Div errorBox = new Div();

    public LoginView(AuthService authService) {
        this.authService = authService;

        addClassName("login-page");
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        add(buildHero(), buildPanel());
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (!AuthContext.isAuthenticated()) {
            return;
        }
        try {
            User user = authService.getCurrentUser();
            event.rerouteTo(authService.isAdmin(user) ? AdminDashboardView.class : CatalogView.class);
        } catch (BusinessException ex) {
            AuthContext.logout();
        }
    }

    // ---------- Левая часть: бренд и цитата ----------

    private Div buildHero() {
        Div hero = new Div();
        hero.addClassName("login-hero");

        Div brand = new Div();
        brand.addClassName("login-brand");
        Div brandMark = new Div(new Span("П"));
        brandMark.addClassName("brand-mark");
        Div brandText = new Div();
        brandText.add(Ui.text("Переплёт", "brand-name"), Ui.text("книжный дом", "brand-tag"));
        brand.add(brandMark, brandText);

        Div content = new Div();
        content.addClassName("login-hero-content");
        Span eyebrow = Ui.text("Онлайн-книжный магазин", "eyebrow-light");
        H1 title = new H1("Истории, которые остаются с вами");
        title.addClassName("login-title");
        Paragraph lead = new Paragraph("Покупайте любимые книги или берите их в аренду на удобный срок. "
                + "Мы подскажем, что почитать, и вовремя напомним, когда придёт время вернуть книгу.");
        lead.addClassName("login-lead");

        Div features = new Div();
        features.addClassName("login-features");
        features.add(feature(VaadinIcon.BOOK, "18 любимых книг", "от классики до нон-фикшна"));
        features.add(feature(VaadinIcon.CLOCK, "Аренда на 2 недели, месяц или 3 месяца", "прозрачная цена без сюрпризов"));
        features.add(feature(VaadinIcon.BELL, "Автоматические напоминания", "за 3 дня, за 1 день и при просрочке"));
        content.add(eyebrow, title, lead, features);

        Div art = new Div();
        art.addClassName("login-art");
        art.add(artCover("Мастер и Маргарита", "М. Булгаков", "cover-burgundy", "art-1"));
        art.add(artCover("Дюна", "Ф. Герберт", "cover-teal", "art-2"));
        art.add(artCover("1984", "Дж. Оруэлл", "cover-slate", "art-3"));

        Div quote = new Div();
        quote.addClassName("login-quote");
        quote.add(Ui.text("«Книги — корабли мысли, странствующие по волнам времени "
                + "и бережно несущие свой драгоценный груз от поколения к поколению»", "login-quote-text"));
        quote.add(Ui.text("Фрэнсис Бэкон", "login-quote-author"));

        hero.add(brand, content, art, quote);
        return hero;
    }

    private Div feature(VaadinIcon icon, String title, String subtitle) {
        Div item = new Div();
        item.addClassName("login-feature");
        Div iconBox = new Div(Ui.icon(icon));
        iconBox.addClassName("login-feature-icon");
        Div text = new Div();
        text.add(Ui.text(title, "login-feature-title"), Ui.text(subtitle, "login-feature-subtitle"));
        item.add(iconBox, text);
        return item;
    }

    private Div artCover(String title, String author, String palette, String positionClass) {
        Div cover = new Div();
        cover.addClassNames("art-cover", palette, positionClass);
        cover.add(Ui.text(title, "art-cover-title"), Ui.text(author, "art-cover-author"));
        return cover;
    }

    // ---------- Правая часть: форма входа ----------

    private Div buildPanel() {
        Div panel = new Div();
        panel.addClassName("login-panel");

        Div card = new Div();
        card.addClassName("login-card");

        Span eyebrow = Ui.text("Личный кабинет", "eyebrow");
        H2 title = new H2("С возвращением");
        title.addClassName("login-card-title");
        Paragraph lead = new Paragraph("Войдите, чтобы продолжить чтение, покупать и арендовать книги.");
        lead.addClassName("login-card-lead");

        errorBox.addClassName("form-error");
        errorBox.setVisible(false);

        loginField.setPlaceholder("reader или reader@pereplet.ru");
        loginField.setPrefixComponent(Ui.icon(VaadinIcon.USER, "field-prefix-icon"));
        loginField.setWidthFull();
        loginField.setAutofocus(true);
        loginField.setClearButtonVisible(true);

        passwordField.setPlaceholder("Ваш пароль");
        passwordField.setPrefixComponent(Ui.icon(VaadinIcon.LOCK, "field-prefix-icon"));
        passwordField.setWidthFull();

        Button submit = Ui.button("Войти", VaadinIcon.SIGN_IN, "btn-primary", "btn-block", "btn-lg");
        submit.addClickListener(event -> submit());
        submit.setWidthFull();

        Div divider = new Div();
        divider.addClassName("login-divider");
        divider.add(new Span("или войдите в демо-режиме"));

        Button readerDemo = demoButton("Читатель", "reader / reader123", VaadinIcon.USER);
        readerDemo.addClickListener(event -> quickLogin("reader", "reader123"));
        Button adminDemo = demoButton("Администратор", "admin / admin123", VaadinIcon.COG);
        adminDemo.addClickListener(event -> quickLogin("admin", "admin123"));
        Div demoGrid = new Div(readerDemo, adminDemo);
        demoGrid.addClassName("demo-grid");

        Div registerRow = new Div();
        registerRow.addClassName("login-register-row");
        registerRow.add(new Span("Впервые у нас?"));
        Button register = new Button("Создать аккаунт читателя");
        register.addClassName("btn-link");
        register.addClickListener(event -> openRegisterDialog());
        registerRow.add(register);

        card.add(eyebrow, title, lead, errorBox, loginField, passwordField, submit, divider, demoGrid, registerRow);
        panel.add(card);
        return panel;
    }

    private Button demoButton(String role, String credentials, VaadinIcon icon) {
        Div iconBox = new Div(Ui.icon(icon));
        iconBox.addClassName("demo-icon");
        Div text = new Div();
        text.add(Ui.text(role, "demo-role"), Ui.text(credentials, "demo-creds"));
        Div content = new Div(iconBox, text);
        content.addClassName("demo-btn-content");
        Button button = new Button(content);
        button.addClassName("demo-btn");
        return button;
    }

    private void quickLogin(String login, String password) {
        loginField.setValue(login);
        passwordField.setValue(password);
        submit();
    }

    private void submit() {
        hideError(errorBox);
        try {
            User user = authService.authenticate(loginField.getValue(), passwordField.getValue());
            AuthContext.login(user.getId());
            UI ui = UI.getCurrent();
            if (ui != null) {
                if (authService.isAdmin(user)) {
                    ui.navigate(AdminDashboardView.class);
                } else {
                    ui.navigate(CatalogView.class);
                }
            }
        } catch (BusinessException ex) {
            showError(errorBox, ex.getMessage());
            passwordField.clear();
        } catch (RuntimeException ex) {
            log.error("Ошибка входа", ex);
            showError(errorBox, "Не удалось выполнить вход. Попробуйте ещё раз.");
        }
    }

    // ---------- Регистрация ----------

    private void openRegisterDialog() {
        Dialog dialog = new Dialog();
        dialog.addClassName("app-dialog");
        dialog.setHeaderTitle("Регистрация читателя");
        dialog.setWidth("500px");
        dialog.setCloseOnOutsideClick(false);

        Div body = new Div();
        body.addClassName("dialog-body");

        Div error = new Div();
        error.addClassName("form-error");
        error.setVisible(false);

        TextField fullName = new TextField("Имя и фамилия");
        fullName.setPlaceholder("Например, Мария Иванова");
        fullName.setWidthFull();
        fullName.setMaxLength(120);

        TextField username = new TextField("Логин");
        username.setPlaceholder("латинские буквы, цифры, 3–30 символов");
        username.setWidthFull();
        username.setMaxLength(30);

        TextField email = new TextField("E-mail");
        email.setPlaceholder("name@example.com");
        email.setWidthFull();
        email.setMaxLength(160);

        PasswordField password = new PasswordField("Пароль");
        password.setPlaceholder("не менее 6 символов");
        password.setWidthFull();

        PasswordField confirm = new PasswordField("Повторите пароль");
        confirm.setWidthFull();

        Div hint = new Div("После регистрации вы сразу попадёте в каталог и сможете покупать и арендовать книги.");
        hint.addClassName("dialog-hint");

        body.add(error, fullName, username, email, password, confirm, hint);

        Button cancel = Ui.button("Отмена", null, "btn-ghost");
        cancel.addClickListener(event -> dialog.close());

        Button create = Ui.button("Зарегистрироваться", VaadinIcon.USER_CHECK, "btn-primary");
        create.addClickListener(event -> {
            hideError(error);
            if (!password.getValue().equals(confirm.getValue())) {
                showError(error, "Пароли не совпадают.");
                return;
            }
            try {
                User user = authService.register(fullName.getValue(), username.getValue(),
                        email.getValue(), password.getValue());
                dialog.close();
                AuthContext.login(user.getId());
                Ui.notifySuccess("Добро пожаловать в «Переплёт», " + user.getFullName() + "!");
                UI ui = UI.getCurrent();
                if (ui != null) {
                    ui.navigate(CatalogView.class);
                }
            } catch (BusinessException ex) {
                showError(error, ex.getMessage());
            } catch (RuntimeException ex) {
                log.error("Ошибка регистрации", ex);
                showError(error, "Не удалось создать аккаунт. Попробуйте ещё раз.");
            }
        });

        dialog.getFooter().add(cancel, create);
        dialog.add(body);
        dialog.open();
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
