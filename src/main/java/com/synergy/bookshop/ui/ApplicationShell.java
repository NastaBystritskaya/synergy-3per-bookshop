package com.synergy.bookshop.ui;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.theme.lumo.Lumo;

/**
 * Глобальная конфигурация оболочки Vaadin: светлая тема Lumo.
 * <p>
 * Тема подключается готовыми таблицами стилей {@link Lumo#STYLESHEET} и
 * {@link Lumo#UTILITY_STYLESHEET}, а не аннотацией {@code @Theme}: так Vaadin
 * не запускает сборку фронтенда (Node/npm) в dev-режиме.
 * Собственные стили магазина подключены через @StyleSheet("context://styles.css")
 * на каждом экране.
 */
@StyleSheet(Lumo.STYLESHEET)
@StyleSheet(Lumo.UTILITY_STYLESHEET)
public class ApplicationShell implements AppShellConfigurator {
}
