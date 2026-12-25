package dev.azio.colorclutch;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

/**
 * /colorclutch start            - random color
 * /colorclutch start light_blue - the color you choose
 * /colorclutch stop             - cancel the current countdown
 * /colorclutch radius <blocks> - size of the round pit (default 25)
 * /colorclutch auto on|off      - a new round every 2 minutes (off by default)
 */
public final class ColorCommands {
	private static final List<String> COLOR_NAMES = new ArrayList<>();

	static {
		for (DyeColor color : DyeColor.values()) {
			COLOR_NAMES.add(color.getName());
		}
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("colorclutch")
				.requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
				.then(Commands.literal("start")
						.executes(ctx -> start(ctx.getSource(), null))
						.then(Commands.argument("color", StringArgumentType.word())
								.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(COLOR_NAMES, builder))
								.executes(ctx -> {
									String text = StringArgumentType.getString(ctx, "color").toLowerCase(Locale.ROOT);
									DyeColor color = DyeColor.byName(text, null);
									if (color == null) {
										ctx.getSource().sendFailure(Component.literal("Unknown color. Use one of: " + String.join(", ", COLOR_NAMES)));
										return 0;
									}
									return start(ctx.getSource(), color);
								})))
				.then(Commands.literal("stop").executes(ctx -> {
					ColorRound.stop();
					ctx.getSource().sendSuccess(() -> Component.literal("Color Clutch round cancelled."), true);
					return 1;
				}))
				.then(Commands.literal("radius")
						.executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal("The pit radius is " + ColorCollapse.getRadius() + " blocks."), false);
							return 1;
						})
						.then(Commands.argument("blocks", IntegerArgumentType.integer(3, 150)).executes(ctx -> {
							ColorCollapse.setRadius(IntegerArgumentType.getInteger(ctx, "blocks"));
							ctx.getSource().sendSuccess(() -> Component.literal("The pit radius is now " + ColorCollapse.getRadius() + " blocks."), true);
							return 1;
						})))
				.then(Commands.literal("auto")
						.then(Commands.literal("on").executes(ctx -> {
							ColorRound.setAutoStart(true);
							ctx.getSource().sendSuccess(() -> Component.literal("Automatic rounds are ON (every 2 minutes)."), true);
							return 1;
						}))
						.then(Commands.literal("off").executes(ctx -> {
							ColorRound.setAutoStart(false);
							ctx.getSource().sendSuccess(() -> Component.literal("Automatic rounds are OFF."), true);
							return 1;
						}))));
	}

	private static int start(CommandSourceStack source, DyeColor color) {
		if (ColorRound.isActive()) {
			source.sendFailure(Component.literal("A round is already running!"));
			return 0;
		}
		if (!ColorRound.start(source.getServer(), color)) {
			source.sendFailure(Component.literal("Can't start yet: no players online, or the world is still restoring."));
			return 0;
		}
		String message = color == null ? "Color Clutch started!" : "Color Clutch started with " + ColorUtil.displayName(color) + "!";
		source.sendSuccess(() -> Component.literal(message), true);
		return 1;
	}

	private ColorCommands() {}
}
