package com.synergy.bookshop.ui;

import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.security.AuthContext;
import com.synergy.bookshop.service.AuthService;
import com.synergy.bookshop.service.BusinessException;
import com.synergy.bookshop.service.ReminderService;
import com.synergy.bookshop.ui.admin.AdminBooksView;
import com.synergy.bookshop.ui.admin.AdminDashboardView;
import com.synergy.bookshop.ui.admin.AdminOrdersView;
import com.synergy.bookshop.ui.admin.AdminRemindersView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.router.RouterLink;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Общий каркас обеих частей приложения: боковое меню, верхняя панель и контент.
 * Здесь же проверяются права доступа: неавторизованный пользователь уходит на /login,
 * читатель не попадает в /admin/**, администратор — в личный кабинет читателя.
 */
@StyleSheet("context://styles.css")
public class MainLayout extends HorizontalLayout implements RouterLayout, BeforeEnterObserver {

    private static final DateTimeFormatter TOPBAR_DATE =
            DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru"));

    private final AuthService authService;
    private final ReminderService reminderService;

    private final Div sidebar = new Div();
    private final Div backdrop = new Div();
    private final Div topbar = new Div();
    private final Div content = new Div();

    public MainLayout(AuthService authService, ReminderService reminderService) {
        this.authService = authService;
        this.reminderService = reminderService;

        addClassName("app-shell");
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        sidebar.addClassName("sidebar");
        backdrop.addClassName("sidebar-backdrop");
        backdrop.addClickListener(event -> closeMobileNav());

        Div main = new Div(topbar, content);
        main.addClassName("main-area");
        topbar.addClassName("topbar");
        content.addClassName("view-content");

        add(sidebar, backdrop, main);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        User user;
        try {
            user = authService.getCurrentUser();
        } catch (BusinessException ex) {
            AuthContext.logout();
            event.rerouteTo(LoginView.class);
            return;
        }

        Class<?> target = event.getNavigationTarget();
        boolean admin = authService.isAdmin(user);

        if (AdminOnlyView.class.isAssignableFrom(target) && !admin) {
            Ui.notifyError("Раздел доступен только администратору.");
            event.rerouteTo(CatalogView.class);
            return;
        }
        if (UserOnlyView.class.isAssignableFrom(target) && admin) {
            event.rerouteTo(AdminDashboardView.class);
            return;
        }

        buildSidebar(user, target);
        buildTopbar(user);
        closeMobileNav();
    }

    @Override
    public void showRouterLayoutContent(HasElement content) {
        this.content.removeAll();
        if (content instanceof Component component) {
            this.content.add(component);
        } else if (content != null) {
            this.content.getElement().appendChild(content.getElement());
        }
    }

    // ---------- Боковое меню ----------

    private void buildSidebar(User user, Class<?> target) {
        sidebar.removeAll();
        boolean admin = authService.isAdmin(user);

        RouterLink brand = new RouterLink();
        brand.setRoute(admin ? AdminDashboardView.class : CatalogView.class);
        brand.addClassName("brand");

        Div brandMark = new Div(new Span("П"));
        brandMark.addClassName("brand-mark");
        Div brandText = new Div();
        brandText.addClassName("brand-text");
        brandText.add(Ui.text("Переплёт", "brand-name"), Ui.text("книжный дом", "brand-tag"));
        brand.add(brandMark, brandText);

        Div nav = new Div();
        nav.addClassName("nav-list");
        long unread = unreadCount(user, admin);

        if (admin) {
            addNavSection(nav, "Администрирование");
            addNavLink(nav, AdminDashboardView.class, VaadinIcon.DASHBOARD, "Обзор", target, 0);
            addNavLink(nav, AdminBooksView.class, VaadinIcon.BOOK, "Книги", target, 0);
            addNavLink(nav, AdminOrdersView.class, VaadinIcon.CART, "Заказы и аренды", target, 0);
            addNavLink(nav, AdminRemindersView.class, VaadinIcon.BELL, "Напоминания", target, unread);
            addNavSection(nav, "Витрина");
            addNavLink(nav, CatalogView.class, VaadinIcon.EYE, "Каталог книг", target, 0);
        } else {
            addNavSection(nav, "Читателю");
            addNavLink(nav, CatalogView.class, VaadinIcon.BOOK, "Библиотека", target, 0);
            addNavLink(nav, MyOrdersView.class, VaadinIcon.BOOKMARK, "Мои заказы", target, 0);
            addNavLink(nav, NotificationsView.class, VaadinIcon.BELL, "Уведомления", target, unread);
        }

        Div footer = new Div();
        footer.addClassName("sidebar-footer");

        Div userCard = new Div();
        userCard.addClassName("sidebar-user");
        Div avatar = new Div(new Span(Ui.initials(user.getFullName())));
        avatar.addClassName("avatar");
        Div userInfo = new Div();
        userInfo.addClassName("sidebar-user-info");
        userInfo.add(Ui.text(user.getFullName(), "sidebar-user-name"),
                Ui.text(user.getRole().getLabel() + " · @" + user.getUsername(), "sidebar-user-role"));
        userCard.add(avatar, userInfo);

        Button logout = Ui.button("Выйти из аккаунта", VaadinIcon.SIGN_OUT, "btn-logout");
        logout.setWidthFull();
        logout.addClickListener(event -> logout());

        footer.add(userCard, logout);

        Div spacer = new Div();
        spacer.addClassName("spacer");

        sidebar.add(brand, nav, spacer, footer);
    }

    private void addNavSection(Div nav, String title) {
        Div section = new Div(new Span(title));
        section.addClassName("nav-section");
        nav.add(section);
    }

    private void addNavLink(Div nav, Class<? extends Component> route, VaadinIcon icon,
                            String label, Class<?> currentTarget, long badgeCount) {
        RouterLink link = new RouterLink();
        link.setRoute(route);
        link.addClassName("nav-link");
        if (route.equals(currentTarget)) {
            link.addClassName("active");
        }
        Icon navIcon = Ui.icon(icon, "nav-icon");
        Span text = new Span(label);
        text.addClassName("nav-label");
        link.add(navIcon, text);
        if (badgeCount > 0) {
            Span badge = new Span(String.valueOf(badgeCount));
            badge.addClassName("nav-badge");
            link.add(badge);
        }
        nav.add(link);
    }

    // ---------- Верхняя панель ----------

    private void buildTopbar(User user) {
        topbar.removeAll();
        boolean admin = authService.isAdmin(user);

        Button menuButton = Ui.iconButton(VaadinIcon.MENU, "Открыть меню", "icon-btn", "mobile-menu-btn");
        menuButton.addClickListener(event -> toggleMobileNav());

        String today = TOPBAR_DATE.format(LocalDate.now());
        String capitalized = today.isEmpty() ? today : today.substring(0, 1).toUpperCase(Locale.ROOT) + today.substring(1);
        Span date = Ui.text(capitalized, "topbar-date");

        Div left = new Div(menuButton, date);
        left.addClassName("topbar-left");

        Button bell = Ui.iconButton(VaadinIcon.BELL, "Открыть уведомления", "icon-btn", "topbar-bell");
        bell.addClickListener(event -> {
            UI ui = UI.getCurrent();
            if (ui == null) {
                return;
            }
            if (admin) {
                ui.navigate(AdminRemindersView.class);
            } else {
                ui.navigate(NotificationsView.class);
            }
        });
        Div bellWrap = new Div(bell);
        bellWrap.addClassName("bell-wrap");
        long unread = unreadCount(user, admin);
        if (unread > 0) {
            Span count = new Span(unread > 99 ? "99+" : String.valueOf(unread));
            count.addClassName("bell-count");
            bellWrap.add(count);
        }

        Div modeChip = new Div(new Span(admin ? "Администратор" : "Читатель"));
        modeChip.addClassName("mode-chip");

        Div right = new Div(modeChip, bellWrap);
        right.addClassName("topbar-right");

        Div spacer = new Div();
        spacer.addClassName("spacer");

        topbar.add(left, spacer, right);
    }

    private long unreadCount(User user, boolean admin) {
        try {
            return admin ? reminderService.countUnreadAll() : reminderService.countUnreadForUser(user.getId());
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    private void toggleMobileNav() {
        boolean open = !sidebar.getElement().getClassList().contains("open");
        sidebar.getElement().getClassList().set("open", open);
        backdrop.getElement().getClassList().set("open", open);
    }

    private void closeMobileNav() {
        sidebar.getElement().getClassList().set("open", false);
        backdrop.getElement().getClassList().set("open", false);
    }

    private void logout() {
        AuthContext.logout();
        closeMobileNav();
        UI ui = UI.getCurrent();
        if (ui != null) {
            Ui.notifyInfo("Вы вышли из системы.");
            ui.navigate(LoginView.class);
        }
    }
}
