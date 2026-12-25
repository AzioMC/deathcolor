package dev.azio.colorclutch;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.DyeColor;

/**
 * One round: colors flicker for 3 seconds, one is picked, everyone has 10 seconds to stand on a block of that color,
 * then everything that isn't that color collapses around each player.
 */
public final class ColorRound {
	private static final int SPIN_TICKS = 60;
	private static final int CLUTCH_TICKS = 200;
	private static final int AFTER_TICKS = 40;
	private static final int AUTO_INTERVAL_TICKS = 2400;

	private static boolean active = false;
	private static int phase = 0;
	private static int ticks = 0;
	private static int lastSpin = 0;
	private static DyeColor chosen = null;
	private static DyeColor current = DyeColor.WHITE;

	private static boolean autoStart = false;
	private static int autoTicks = 0;

	public static boolean isActive() {
		return active;
	}

	public static boolean isAutoStart() {
		return autoStart;
	}

	public static void setAutoStart(boolean value) {
		autoStart = value;
		autoTicks = 0;
	}

	/** @param forced the color to land on, or null for a random one */
	public static boolean start(MinecraftServer server, DyeColor forced) {
		if (active || ColorCollapse.isBusy() || server.getPlayerList().getPlayers().isEmpty()) {
			return false;
		}
		active = true;
		phase = 0;
		ticks = 0;
		lastSpin = 0;
		chosen = forced;
		current = randomColor();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			title(player, ColorUtil.coloredName(current), Component.literal("Choosing a color...").withStyle(ChatFormatting.WHITE), 0, 40, 0);
		}
		return true;
	}

	public static void stop() {
		active = false;
		phase = 3;
	}

	public static void tick(MinecraftServer server) {
		ColorCollapse.tick();

		if (!active) {
			if (autoStart && !server.getPlayerList().getPlayers().isEmpty() && !ColorCollapse.isBusy()) {
				if (++autoTicks >= AUTO_INTERVAL_TICKS) {
					autoTicks = 0;
					start(server, null);
				}
			} else {
				autoTicks = 0;
			}
			return;
		}
		if (server.getPlayerList().getPlayers().isEmpty()) {
			stop();
			return;
		}
		ticks++;

		if (phase == 0) {
			if (ticks - lastSpin >= 2 && ticks <= SPIN_TICKS) {
				lastSpin = ticks;
				current = randomColor();
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					title(player, ColorUtil.coloredName(current), Component.literal("Choosing a color...").withStyle(ChatFormatting.WHITE), 0, 40, 0);
					ServerLevel level = (ServerLevel) player.level();
					level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 0.5F, 1.0F);
				}
			}
			if (ticks > SPIN_TICKS) {
				current = chosen != null ? chosen : randomColor();
				phase = 1;
				ticks = 0;
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					title(player, ColorUtil.coloredName(current), Component.literal("You have 10s").withStyle(ChatFormatting.WHITE), 0, CLUTCH_TICKS, 10);
					ServerLevel level = (ServerLevel) player.level();
					level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 1.0F, 1.0F);
				}
			}
		} else if (phase == 1) {
			if (ticks % 20 == 0 && ticks < CLUTCH_TICKS) {
				int secondsLeft = (CLUTCH_TICKS - ticks) / 20;
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					Component bar = Component.literal("Stand on a ").withStyle(ChatFormatting.WHITE)
							.append(ColorUtil.coloredName(current))
							.append(Component.literal(" block - " + secondsLeft + "s").withStyle(ChatFormatting.WHITE));
					player.displayClientMessage(bar, true);
					if (secondsLeft <= 3) {
						ServerLevel level = (ServerLevel) player.level();
						level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 1.0F, 2.0F);
					}
				}
			}
			if (ticks >= CLUTCH_TICKS) {
				phase = 2;
				ticks = 0;
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					title(player, Component.literal("Time's up!").withStyle(ChatFormatting.RED), Component.empty(), 0, 30, 10);
					ColorCollapse.execute(player, current);
				}
			}
		} else if (phase == 2 && ticks >= AFTER_TICKS) {
			phase = 3;
			active = false;
		}
	}

	private static void title(ServerPlayer player, Component title, Component subtitle, int fadeIn, int stay, int fadeOut) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(fadeIn, stay, fadeOut));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
	}

	private static DyeColor randomColor() {
		DyeColor[] all = DyeColor.values();
		return all[ThreadLocalRandom.current().nextInt(all.length)];
	}

	private ColorRound() {}
}
