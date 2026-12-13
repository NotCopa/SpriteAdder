package dev.NoCoPa.SpriteAdder;


import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.object.ObjectContents;

final class SpriteText {
    private static final String KEY = "(?:[a-z0-9_.-]++:)?[a-z0-9/._-]++";
    private static final String ARGS = "(?:(" + KEY + ")\\|)?(" + KEY + ")";
    static final Pattern ARGUMENTS = Pattern.compile(ARGS);
    private static final Pattern MARKER = Pattern.compile("\\[\\[sa:" + ARGS + "\\]\\]");
    private static final byte[] PREFIX = "[[sa:".getBytes(StandardCharsets.US_ASCII);

    static String marker(String sprite) {
        return ARGUMENTS.matcher(sprite).matches() ? "[[sa:" + sprite + "]]" : null;
    }

    static boolean hasMarker(ByteBuf buffer) {
        for (int i = buffer.readerIndex(); i <= buffer.writerIndex() - PREFIX.length; i++) {
            int n = 0;
            while (n < PREFIX.length && buffer.getByte(i + n) == PREFIX[n]) n++;
            if (n == PREFIX.length) return true;
        }
        return false;
    }

    static Component component(String atlas, String sprite) {
        return Component.object(ObjectContents.sprite(
                Key.key(atlas == null ? "blocks" : atlas), Key.key(sprite)));
    }

    static TextReplacementConfig sprites(UnaryOperator<String> atlasMapper) {
        return TextReplacementConfig.builder().match(MARKER)
                .replacement((match, original) ->
                        component(atlasMapper.apply(match.group(1)), match.group(2)))
                .build();
    }

    static TextReplacementConfig fallback(String text) {
        return TextReplacementConfig.builder().match(MARKER).replacement(Component.text(text)).build();
    }
}
