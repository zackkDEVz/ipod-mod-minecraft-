package com.ipodmod.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Um nó da árvore de menus do iPod. */
final class Menu {
    enum Kind { LIST, TEXT, CLOCK, CYCLE }

    final String title;
    final Kind kind;
    final List<Menu> items = new ArrayList<>();
    final String[] lines;
    final String[] values;
    int value;

    private Menu(String title, Kind kind, String[] lines, String[] values, int value) {
        this.title = title;
        this.kind = kind;
        this.lines = lines;
        this.values = values;
        this.value = value;
    }

    static Menu list(String title, Menu... children) {
        Menu m = new Menu(title, Kind.LIST, null, null, 0);
        m.items.addAll(Arrays.asList(children));
        return m;
    }

    /** Lista vazia (mostra "No Items"). */
    static Menu empty(String title) { return list(title); }

    static Menu text(String title, String... lines) { return new Menu(title, Kind.TEXT, lines, null, 0); }

    static Menu clock(String title) { return new Menu(title, Kind.CLOCK, null, null, 0); }

    static Menu cycle(String title, int def, String... values) { return new Menu(title, Kind.CYCLE, null, values, def); }

    String valueText() { return values[value]; }

    void next() { value = (value + 1) % values.length; }
}
