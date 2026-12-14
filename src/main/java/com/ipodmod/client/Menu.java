package com.ipodmod.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Um nó da árvore de menus do iPod. */
final class Menu {
    enum Kind { LIST, TEXT, CLOCK, CYCLE, ACTION, NOWPLAYING }

    static final Menu NOW_PLAYING = new Menu("Now Playing", Kind.NOWPLAYING);

    final String title;
    final Kind kind;
    final List<Menu> list = new ArrayList<>();
    String[] lines = new String[0];
    Supplier<String[]> textSource;
    String[] values;
    int value;
    Supplier<List<Menu>> source; // itens calculados na hora
    boolean live;                // true = recalcula a cada quadro
    BooleanSupplier action;      // true = abrir "Now Playing"
    String emptyMsg = "No Items";

    private Menu(String title, Kind kind) {
        this.title = title;
        this.kind = kind;
    }

    List<Menu> items() { return live && source != null ? source.get() : list; }

    String[] lines() { return textSource != null ? textSource.get() : lines; }

    String valueText() { return values[value]; }

    void next() { value = (value + 1) % values.length; }

    void reload() {
        if (source != null && !live) {
            list.clear();
            list.addAll(source.get());
        }
    }

    static Menu list(String title, Menu... children) {
        Menu m = new Menu(title, Kind.LIST);
        m.list.addAll(Arrays.asList(children));
        return m;
    }

    static Menu empty(String title) { return list(title); }

    static Menu dynamic(String title, Supplier<List<Menu>> src, String emptyMsg) {
        Menu m = new Menu(title, Kind.LIST);
        m.source = src;
        m.emptyMsg = emptyMsg;
        return m;
    }

    static Menu live(String title, Supplier<List<Menu>> src) {
        Menu m = dynamic(title, src, "No Items");
        m.live = true;
        return m;
    }

    static Menu text(String title, String... lines) {
        Menu m = new Menu(title, Kind.TEXT);
        m.lines = lines;
        return m;
    }

    static Menu textLive(String title, Supplier<String[]> src) {
        Menu m = new Menu(title, Kind.TEXT);
        m.textSource = src;
        return m;
    }

    static Menu clock(String title) { return new Menu(title, Kind.CLOCK); }

    static Menu cycle(String title, int def, String... values) {
        Menu m = new Menu(title, Kind.CYCLE);
        m.values = values;
        m.value = def;
        return m;
    }

    static Menu action(String title, BooleanSupplier action) {
        Menu m = new Menu(title, Kind.ACTION);
        m.action = action;
        return m;
    }
}
