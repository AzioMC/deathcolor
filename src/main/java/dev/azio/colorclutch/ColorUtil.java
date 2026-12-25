package dev.azio.colorclutch;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

/** Works out which of the 16 dye colors a block counts as, and how to show a color name. */
public final class ColorUtil {
	/** Color words that can appear in a block id, longest first so "light_blue" wins over "blue". */
	private static final String[] NAMES = {"light_blue", "light_gray", "magenta", "orange", "yellow", "lime", "pink", "gray",
			"cyan", "purple", "blue", "brown", "green", "red", "black", "white"};

	/** Map colors of the 16 dyes (same values Minecraft uses for dyed blocks on maps), indexed by DyeColor id. */
	private static final int[] DYE_MAP_RGB = new int[16];
	/** Nice readable colors for the on-screen text, indexed by DyeColor id. */
	private static final int[] TEXT_RGB = new int[16];

	/** BlockState -> DyeColor id, or -1 for blocks that must never be removed (bedrock, barriers, ...). */
	private static final Map<BlockState, Integer> CACHE = new HashMap<>();

	static {
		set(DyeColor.WHITE, 0xFFFFFF, 0xFFFFFF);
		set(DyeColor.ORANGE, 0xD87F33, 0xFF9A1F);
		set(DyeColor.MAGENTA, 0xB24CD8, 0xE05CE0);
		set(DyeColor.LIGHT_BLUE, 0x6699D8, 0x4DC3FF);
		set(DyeColor.YELLOW, 0xE5E533, 0xFFE83D);
		set(DyeColor.LIME, 0x7FCC19, 0x8CFF1F);
		set(DyeColor.PINK, 0xF27FA5, 0xFF8FB5);
		set(DyeColor.GRAY, 0x4C4C4C, 0x7A8288);
		set(DyeColor.LIGHT_GRAY, 0x999999, 0xC4C4C4);
		set(DyeColor.CYAN, 0x4C7F99, 0x1EC8C8);
		set(DyeColor.PURPLE, 0x7F3FB2, 0xA64DE8);
		set(DyeColor.BLUE, 0x334CB2, 0x4A5FFF);
		set(DyeColor.BROWN, 0x664C33, 0x9C6A3F);
		set(DyeColor.GREEN, 0x667F33, 0x4FA020);
		set(DyeColor.RED, 0x993333, 0xE03C32);
		set(DyeColor.BLACK, 0x191919, 0x1A1A1A);
	}

	private static void set(DyeColor color, int mapRgb, int textRgb) {
		DYE_MAP_RGB[color.getId()] = mapRgb;
		TEXT_RGB[color.getId()] = textRgb;
	}

	/** -1 = never remove, otherwise the DyeColor id this block counts as. */
	public static int classify(BlockState state, ServerLevel level, BlockPos pos) {
		Integer cached = CACHE.get(state);
		if (cached != null) {
			return cached;
		}
		int result;
		if (state.getDestroySpeed(level, pos) < 0.0F || state.hasBlockEntity()) {
			result = -1;
		} else {
			String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
			DyeColor byName = fromName(path);
			result = byName != null ? byName.getId() : nearest(state.getMapColor(level, pos).col).getId();
		}
		CACHE.put(state, result);
		return result;
	}

	private static DyeColor fromName(String path) {
		if (path.equals("blue_ice")) {
			return DyeColor.LIGHT_BLUE;
		}
		String padded = "_" + path + "_";
		for (String name : NAMES) {
			if (padded.contains("_" + name + "_")) {
				return DyeColor.byName(name, null);
			}
		}
		return null;
	}

	private static DyeColor nearest(int rgb) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		DyeColor best = DyeColor.WHITE;
		long bestDistance = Long.MAX_VALUE;
		for (DyeColor color : DyeColor.values()) {
			int c = DYE_MAP_RGB[color.getId()];
			long dr = r - ((c >> 16) & 0xFF);
			long dg = g - ((c >> 8) & 0xFF);
			long db = b - (c & 0xFF);
			long distance = dr * dr + dg * dg + db * db;
			if (distance < bestDistance) {
				bestDistance = distance;
				best = color;
			}
		}
		return best;
	}

	/** "light_blue" -> "Light Blue" */
	public static String displayName(DyeColor color) {
		StringBuilder out = new StringBuilder();
		for (String word : color.getName().split("_")) {
			if (out.length() > 0) {
				out.append(' ');
			}
			out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return out.toString();
	}

	/** The color's name written in that color. */
	public static MutableComponent coloredName(DyeColor color) {
		return Component.literal(displayName(color)).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(TEXT_RGB[color.getId()])).withBold(true));
	}

	private ColorUtil() {}
}
