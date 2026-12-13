package dev.NoCoPa.SpriteAdder;


import java.util.function.Function;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

final class SpriteExpansion extends PlaceholderExpansion {
    private final Function<String, String> custom;

    SpriteExpansion(Function<String, String> custom) { this.custom = custom; }

    @Override public @NotNull String getIdentifier() { return "spriteadder"; }
    @Override public @NotNull String getAuthor() { return "NoCoPa"; }
    @Override public @NotNull String getVersion() { return "1.0.0"; }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (params.startsWith("custom_")) {
            String sprite = custom.apply(params.substring(7));
            return sprite == null ? null : SpriteText.marker(sprite);
        }
        return SpriteText.marker(params);
    }
}
