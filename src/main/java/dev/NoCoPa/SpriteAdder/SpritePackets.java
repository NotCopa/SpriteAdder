package dev.NoCoPa.SpriteAdder;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.score.FixedScoreFormat;
import com.github.retrooper.packetevents.protocol.score.ScoreFormat;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerActionBar;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBossBar;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDisguisedChat;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerListHeaderAndFooter;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerScoreboardObjective;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetTitleSubtitle;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetTitleText;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateScore;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;

final class SpritePackets extends PacketListenerAbstract {
    private static final Map<PacketTypeCommon, PacketRewrite> REWRITES = Map.ofEntries(
            Map.entry(Server.PLAYER_LIST_HEADER_AND_FOOTER, SpritePackets::tabHeaderAndFooter),
            Map.entry(Server.PLAYER_INFO_UPDATE, SpritePackets::tabNames),
            Map.entry(Server.SCOREBOARD_OBJECTIVE, SpritePackets::objective),
            Map.entry(Server.UPDATE_SCORE, SpritePackets::score),
            Map.entry(Server.TEAMS, SpritePackets::team),
            Map.entry(Server.ENTITY_METADATA, SpritePackets::entityMetadata),
            Map.entry(Server.SYSTEM_CHAT_MESSAGE, field(WrapperPlayServerSystemChatMessage::new,
                    WrapperPlayServerSystemChatMessage::getMessage, WrapperPlayServerSystemChatMessage::setMessage)),
            Map.entry(Server.DISGUISED_CHAT, field(WrapperPlayServerDisguisedChat::new,
                    WrapperPlayServerDisguisedChat::getMessage, WrapperPlayServerDisguisedChat::setMessage)),
            Map.entry(Server.ACTION_BAR, field(WrapperPlayServerActionBar::new,
                    WrapperPlayServerActionBar::getActionBarText, WrapperPlayServerActionBar::setActionBarText)),
            Map.entry(Server.SET_TITLE_TEXT, field(WrapperPlayServerSetTitleText::new,
                    WrapperPlayServerSetTitleText::getTitle, WrapperPlayServerSetTitleText::setTitle)),
            Map.entry(Server.SET_TITLE_SUBTITLE, field(WrapperPlayServerSetTitleSubtitle::new,
                    WrapperPlayServerSetTitleSubtitle::getSubtitle, WrapperPlayServerSetTitleSubtitle::setSubtitle)),
            Map.entry(Server.BOSS_BAR, field(WrapperPlayServerBossBar::new,
                    WrapperPlayServerBossBar::getTitle, WrapperPlayServerBossBar::setTitle)),
            Map.entry(Server.OPEN_WINDOW, field(WrapperPlayServerOpenWindow::new,
                    WrapperPlayServerOpenWindow::getTitle, WrapperPlayServerOpenWindow::setTitle))
    );

    private final Function<ClientVersion, TextReplacementConfig> renderer;

    SpritePackets(Function<ClientVersion, TextReplacementConfig> renderer) {
        super(PacketListenerPriority.HIGH);
        this.renderer = renderer;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        PacketRewrite rewrite = REWRITES.get(event.getPacketType());
        if (rewrite == null || event.isCancelled()) {
            return;
        }

        PacketWrapper<?> previous = event.getLastUsedWrapper();
        if (previous == null && event.getByteBuf() instanceof ByteBuf buffer && !SpriteText.hasMarker(buffer)) {
            return;
        }

        TextReplacementConfig rendering = renderer.apply(event.getUser().getClientVersion());
        boolean changed = false;
        try {
            changed = rewrite.apply(event, rendering);
        } finally {
            if (changed) {
                event.markForReEncode(true);
            } else {
                event.setLastUsedWrapper(previous);
            }
        }
    }

    private static boolean tabHeaderAndFooter(PacketSendEvent event, TextReplacementConfig rendering) {
        var packet = new WrapperPlayServerPlayerListHeaderAndFooter(event);
        boolean changed = replace(packet.getHeader(), rendering, packet::setHeader);
        changed |= replace(packet.getFooter(), rendering, packet::setFooter);
        return changed;
    }

    private static boolean tabNames(PacketSendEvent event, TextReplacementConfig rendering) {
        var packet = new WrapperPlayServerPlayerInfoUpdate(event);
        if (!packet.getActions().contains(WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_DISPLAY_NAME)) {
            return false;
        }
        boolean changed = false;
        for (var entry : packet.getEntries()) {
            changed |= replace(entry.getDisplayName(), rendering, entry::setDisplayName);
        }
        return changed;
    }

    private static boolean objective(PacketSendEvent event, TextReplacementConfig rendering) {
        var packet = new WrapperPlayServerScoreboardObjective(event);
        boolean changed = replace(packet.getDisplayName(), rendering, packet::setDisplayName);
        changed |= replaceScoreFormat(packet.getScoreFormat(), rendering, packet::setScoreFormat);
        return changed;
    }

    private static boolean score(PacketSendEvent event, TextReplacementConfig rendering) {
        var packet = new WrapperPlayServerUpdateScore(event);
        Component displayName = packet.getEntityDisplayName();
        if (displayName == null) {
            displayName = Component.text(packet.getEntityName());
        }
        boolean changed = replace(displayName, rendering, packet::setEntityDisplayName);
        changed |= replaceScoreFormat(packet.getScoreFormat(), rendering, packet::setScoreFormat);
        return changed;
    }

    private static boolean replaceScoreFormat(
            ScoreFormat format, TextReplacementConfig rendering, Consumer<ScoreFormat> setter
    ) {
        return format instanceof FixedScoreFormat fixed
                && replace(fixed.getValue(), rendering, value -> setter.accept(new FixedScoreFormat(value)));
    }

    private static boolean team(PacketSendEvent event, TextReplacementConfig rendering) {
        var info = new WrapperPlayServerTeams(event).getTeamInfo().orElse(null);
        if (info == null) {
            return false;
        }
        boolean changed = replace(info.getDisplayName(), rendering, info::setDisplayName);
        changed |= replace(info.getPrefix(), rendering, info::setPrefix);
        changed |= replace(info.getSuffix(), rendering, info::setSuffix);
        return changed;
    }

    @SuppressWarnings("unchecked")
    private static boolean entityMetadata(PacketSendEvent event, TextReplacementConfig rendering) {
        var packet = new WrapperPlayServerEntityMetadata(event);
        boolean changed = false;
        for (EntityData<?> entry : packet.getEntityMetadata()) {
            if (entry.getType() == EntityDataTypes.ADV_COMPONENT) {
                var text = (EntityData<Component>) entry;
                changed |= replace(text.getValue(), rendering, text::setValue);
            } else if (entry.getType() == EntityDataTypes.OPTIONAL_ADV_COMPONENT) {
                var text = (EntityData<Optional<Component>>) entry;
                changed |= replace(text.getValue().orElse(null), rendering, value -> text.setValue(Optional.of(value)));
            }
        }
        return changed;
    }

    private static boolean replace(Component input, TextReplacementConfig rendering, Consumer<Component> setter) {
        if (input == null) {
            return false;
        }
        Component result = input.replaceText(rendering);
        if (input == result) {
            return false;
        }
        setter.accept(result);
        return true;
    }

    private static <W extends PacketWrapper<W>> PacketRewrite field(
            Function<PacketSendEvent, W> create, Function<W, Component> get, BiConsumer<W, Component> set
    ) {
        return (event, rendering) -> {
            W packet = create.apply(event);
            return replace(get.apply(packet), rendering, value -> set.accept(packet, value));
        };
    }

    @FunctionalInterface
    private interface PacketRewrite {
        boolean apply(PacketSendEvent event, TextReplacementConfig rendering);
    }
}
