package dev.NoCoPa.SpriteAdder;


import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class SpriteAdderPlugin extends JavaPlugin {
    private volatile YamlConfiguration config = new YamlConfiguration();
    private volatile Map<String, SpriteMenu.Entry> custom = Map.of();
    private volatile TextReplacementConfig fallback;
    private final List<SpriteMenu.Entry> main = new ArrayList<>();
    private boolean nativeSupported;
    private TextReplacementConfig modern;
    private TextReplacementConfig legacyAtlas;
    private SpriteExpansion expansion;
    private SpritePackets packets;
    private SpriteMenu menu;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "custom.yml").exists()) saveResource("custom.yml", false);
        nativeSupported = !List.of("1.21.8").contains(getServer().getMinecraftVersion());
        if (nativeSupported) {
            modern = SpriteText.sprites(atlas -> atlas);
            legacyAtlas = SpriteText.sprites(atlas ->
                    atlas != null && (atlas.equals("items") || atlas.equals("minecraft:items")) ? "blocks" : atlas);
        } else {
            getLogger().warning("Minecraft 1.21.8 has no sprite components; only the fallback text is shown.");
        }
        try {
            loadSprites();
            reload();
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("Could not load files: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        expansion = new SpriteExpansion(name -> {
            SpriteMenu.Entry e = custom.get(name);
            return e == null ? null : e.atlas() + "|" + e.sprite();
        });
        expansion.register();
        packets = new SpritePackets(this::rendering);
        PacketEvents.getAPI().getEventManager().registerListener(packets);
        menu = new SpriteMenu(this);
    }

    @Override
    public void onDisable() {
        if (packets != null) PacketEvents.getAPI().getEventManager().unregisterListener(packets);
        if (expansion != null) expansion.unregister();
    }

    boolean nativeSupported() { return nativeSupported; }

    private TextReplacementConfig rendering(ClientVersion client) {
        if (!nativeSupported || (client != null && client.isOlderThan(ClientVersion.V_1_21_9))) return fallback;
        return client != null && client.isOlderThan(ClientVersion.V_1_21_11) ? legacyAtlas : modern;
    }

    Component message(String key) {
        return MiniMessage.miniMessage().deserialize(config.getString("messages." + key, key));
    }

    private void loadSprites() throws IOException {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(getResource("sprites.txt"), StandardCharsets.UTF_8))) {
            reader.lines().filter(l -> !l.isBlank()).forEach(line -> {
                String[] p = line.split("\\|", 2);
                main.add(new SpriteMenu.Entry(p[1], p[0], p[1], "%spriteadder_" + line + "%"));
            });
        }
    }

    private void reload() throws IOException, InvalidConfigurationException {
        YamlConfiguration next = new YamlConfiguration();
        next.load(new File(getDataFolder(), "config.yml"));
        YamlConfiguration list = new YamlConfiguration();
        list.load(new File(getDataFolder(), "custom.yml"));
        Map<String, SpriteMenu.Entry> entries = new LinkedHashMap<>();
        ConfigurationSection section = list.getConfigurationSection("sprites");
        if (section != null) {
            for (String name : section.getKeys(false)) {
                String value = section.getString(name, "");
                if (!name.matches("[a-z0-9_-]+") || !SpriteText.ARGUMENTS.matcher(value).matches()) {
                    getLogger().warning("Skipping invalid custom sprite: " + name);
                    continue;
                }
                String[] p = value.contains("|") ? value.split("\\|", 2) : new String[] {"blocks", value};
                entries.put(name, new SpriteMenu.Entry(name, p[0], p[1], "%spriteadder_custom_" + name + "%"));
            }
        }
        fallback = SpriteText.fallback(next.getString("older-client-fallback", ""));
        try (var stream = getResource("config.yml");
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            next.setDefaults(YamlConfiguration.loadConfiguration(reader));
        }
        config = next;
        custom = Map.copyOf(entries);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                if (!allowed(sender, "reload")) return true;
                try {
                    reload();
                    sender.sendMessage(message("reloaded"));
                } catch (IOException | InvalidConfigurationException e) {
                    getLogger().warning("Reload failed: " + e.getMessage());
                    sender.sendMessage(message("reload-failed"));
                }
            }
            case "menu" -> {
                if (!allowed(sender, "menu")) return true;
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(message("players-only"));
                    return true;
                }
                String type = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "main";
                if (!type.equals("main") && !type.equals("custom")) {
                    sender.sendMessage(message("usage"));
                    return true;
                }
                String search = args.length > 2 ? args[2].toLowerCase(Locale.ROOT) : "";
                List<SpriteMenu.Entry> source = type.equals("main") ? main
                        : custom.values().stream().sorted((a, b) -> a.name().compareTo(b.name())).toList();
                menu.open(player, source.stream().filter(e -> e.name().contains(search)).toList(), 0,
                        "SpriteAdder " + type);
            }
            case "placeholder" -> {
                if (!allowed(sender, "menu")) return true;
                if (sender instanceof Player player) {
                    menu.open(player, help(), 0, "SpriteAdder placeholders");
                } else {
                    help().forEach(e -> sender.sendMessage(Component.text(e.name() + ": " + e.placeholder())));
                }
            }
            case "converter" -> {
                if (!allowed(sender, "converter")) return true;
                if (args.length != 4 || !args[1].equalsIgnoreCase("get") || !args[2].equalsIgnoreCase("base64")) {
                    sender.sendMessage(message("usage"));
                    return true;
                }
                convert(sender, args[3]);
            }
            default -> sender.sendMessage(message("usage"));
        }
        return true;
    }

    private List<SpriteMenu.Entry> help() {
        return List.of(
                entry("Any sprite", "items", "item/writable_book", "%spriteadder_<atlas>|<sprite>%"),
                entry("Block (default atlas)", "blocks", "block/grass_block_side", "%spriteadder_block/stone%"),
                entry("Item", "items", "item/diamond", "%spriteadder_items|item/diamond%"),
                entry("GUI icon", "gui", "icon/ping_5", "%spriteadder_gui|icon/ping_5%"),
                entry("Effect", "gui", "mob_effect/speed", "%spriteadder_gui|mob_effect/speed%"),
                entry("Custom sprite", "items", "item/nether_star", "%spriteadder_custom_<name>%"));
    }

    private static SpriteMenu.Entry entry(String name, String atlas, String sprite, String placeholder) {
        return new SpriteMenu.Entry(name, atlas, sprite, placeholder);
    }

    private boolean allowed(CommandSender sender, String node) {
        if (sender.hasPermission("spriteadder." + node)) return true;
        sender.sendMessage(message("no-permission"));
        return false;
    }

    private void convert(CommandSender sender, String url) {
        int max = Math.max(1, config.getInt("converter.max-size-kb", 1024)) * 1024;
        Path folder = getDataFolder().toPath().resolve("output");
        sender.sendMessage(message("converting"));
        getServer().getAsyncScheduler().runNow(this, task -> {
            try {
                String result = ImageConverter.toBase64(url, max);
                Files.createDirectories(folder);
                Path file = Files.createTempFile(folder, "image-", ".txt");
                Files.writeString(file, result);
                getServer().getScheduler().runTask(this, () -> {
                    sender.sendMessage(message("saved")
                            .append(Component.text(" plugins/SpriteAdder/output/" + file.getFileName())));
                    if (result.length() <= 30000) {
                        sender.sendMessage(message("click-to-copy")
                                .clickEvent(ClickEvent.copyToClipboard(result)));
                    }
                });
            } catch (IOException | IllegalArgumentException e) {
                getServer().getScheduler().runTask(this, () -> sender.sendMessage(
                        message("convert-failed").append(Component.text(" " + e.getMessage()))));
            }
        });
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = switch (args.length) {
            case 1 -> List.of("reload", "menu", "placeholder", "converter");
            case 2 -> args[0].equalsIgnoreCase("menu") ? List.of("main", "custom")
                    : args[0].equalsIgnoreCase("converter") ? List.of("get") : List.of();
            case 3 -> args[0].equalsIgnoreCase("converter") ? List.of("base64") : List.of();
            default -> List.of();
        };
        return options.stream().filter(o -> o.startsWith(args[args.length - 1].toLowerCase(Locale.ROOT))).toList();
    }
}
