package dev.NoCoPa.SpriteAdder;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;

final class SpriteMenu {
    record Entry(String name, String atlas, String sprite, String placeholder) {}

    private static final int PAGE_SIZE = 30;
    private static final TextColor GREEN = TextColor.color(0x15ff00);
    private static final TextColor BLUE = TextColor.color(0x00d5ff);

    private final SpriteAdderPlugin plugin;

    SpriteMenu(SpriteAdderPlugin plugin) { this.plugin = plugin; }

    void open(Player player, List<Entry> entries, int page, String title) {
        show(player, entries, "", page, title);
    }

    private void show(Player player, List<Entry> all, String search, int page, String title) {
        List<Entry> entries = all.stream()
                .filter(e -> e.name().toLowerCase(Locale.ROOT).contains(search)).toList();
        int pages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int current = Math.max(0, Math.min(page, pages - 1));
        List<ActionButton> buttons = new ArrayList<>();
        for (Entry e : entries.subList(current * PAGE_SIZE, Math.min(entries.size(), (current + 1) * PAGE_SIZE))) {
            Component label = Component.text(shorten(e.name()), BLUE);
            if (plugin.nativeSupported()) {
                label = Component.text()
                        .append(SpriteText.component(e.atlas(), e.sprite()).color(NamedTextColor.WHITE))
                        .append(Component.space()).append(label).build();
            }
            buttons.add(ActionButton.builder(label).width(150)
                    .tooltip(Component.text(e.placeholder(), GREEN)
                            .appendNewline().append(plugin.message("menu-click")))
                    .action(DialogAction.staticAction(ClickEvent.copyToClipboard(e.placeholder())))
                    .build());
        }
        buttons.add(button(player, "menu-previous", all, null, current - 1, search, title));
        buttons.add(button(player, "menu-search", all, "", 0, search, title));
        buttons.add(button(player, "menu-next", all, null, current + 1, search, title));
        Component heading = Component.text(title, GREEN)
                .append(Component.text(" " + (current + 1) + "/" + pages, BLUE));
        DialogBase base = DialogBase.builder(heading)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.NONE)
                .body(List.of(DialogBody.plainMessage(plugin.message("menu-info"), 300)))
                .inputs(List.of(DialogInput.text("search", plugin.message("menu-search")).initial(search).build()))
                .build();
        ActionButton close = ActionButton.builder(plugin.message("menu-close")).width(150)
                .action(DialogAction.customClick((view, audience) -> player.closeDialog(), options()))
                .build();
        player.showDialog(Dialog.create(factory -> factory.empty().base(base)
                .type(DialogType.multiAction(buttons).columns(3).exitAction(close).build())));
    }

    private ActionButton button(Player player, String key, List<Entry> all, String searching,
                                int page, String search, String title) {
        return ActionButton.builder(plugin.message(key)).width(150)
                .action(DialogAction.customClick((view, audience) -> {
                    String typed = searching == null ? search : view.getText("search");
                    String query = typed == null ? "" : typed.trim().toLowerCase(Locale.ROOT);
                    plugin.getServer().getScheduler().runTask(plugin,
                            () -> show(player, all, query, page, title));
                }, options()))
                .build();
    }

    private static ClickCallback.Options options() {
        return ClickCallback.Options.builder().uses(1).lifetime(ClickCallback.DEFAULT_LIFETIME).build();
    }

    private static String shorten(String name) {
        String last = name.substring(name.lastIndexOf('/') + 1);
        return last.length() > 20 ? last.substring(0, 19) + "…" : last;
    }
}
