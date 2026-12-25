package dev.azio.colorclutch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Same collapse as the DeathLetter mod: the area around the player is scanned, then the blocks that are not allowed
 * to stay disappear from the top layer down (spread evenly over about 2.5 seconds), and after 10 seconds everything
 * is put back from the bottom up. Only the rule for what stays is different: here it is the chosen color.
 * Bedrock, barriers and blocks with inventories (chests, ...) are never removed.
 */
public final class ColorCollapse {
	private static final int AREA_SIZE = 50;
	private static final int TARGET_COLLAPSE_TICKS = 50;
	private static final int RESTORE_BLOCKS_PER_TICK = 1024;
	private static final int RESTORE_DELAY = 200;
	private static final int COLLAPSE_UPDATE_FLAGS = 2;
	private static final int RESTORE_UPDATE_FLAGS = 3;
	private static final List<TerrainEffect> EFFECTS = new ArrayList<>();

	public static boolean isBusy() {
		return !EFFECTS.isEmpty();
	}

	public static void execute(ServerPlayer player, DyeColor keep) {
		if (player == null || !player.isAlive()) {
			return;
		}
		ServerLevel level = (ServerLevel) player.level();
		BlockPos center = player.blockPosition();
		int startX = center.getX() - AREA_SIZE / 2;
		int startZ = center.getZ() - AREA_SIZE / 2;
		for (TerrainEffect effect : EFFECTS) {
			if (effect.level == level && effect.startX == startX && effect.startZ == startZ) {
				return;
			}
		}
		EFFECTS.add(new TerrainEffect(level, center, keep));
	}

	private static void removeBlockDirectly(ServerLevel level, BlockPos pos) {
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), COLLAPSE_UPDATE_FLAGS);
	}

	public static void tick() {
		EFFECTS.removeIf(effect -> {
			if (effect.phase == 0) {
				int processed = 0;
				int blocksPerTick = effect.getBlocksPerTick();
				while (processed < blocksPerTick && effect.currentY >= effect.minY) {
					List<SavedBlock> layer = effect.layers.get(effect.currentY);
					if (layer != null && effect.blockIndex < layer.size()) {
						SavedBlock saved = layer.get(effect.blockIndex);
						removeBlockDirectly(effect.level, saved.pos);
						effect.blockIndex++;
						processed++;
					} else {
						effect.currentY--;
						effect.blockIndex = 0;
					}
				}
				if (effect.currentY < effect.minY) {
					effect.phase = 1;
					effect.restoreTimer = RESTORE_DELAY;
				}
				return false;
			} else if (effect.phase == 1) {
				effect.restoreTimer--;
				if (effect.restoreTimer <= 0) {
					effect.phase = 2;
					effect.currentY = effect.minY;
					effect.blockIndex = 0;
				}
				return false;
			} else {
				int processed = 0;
				while (processed < RESTORE_BLOCKS_PER_TICK && effect.currentY < effect.maxY) {
					List<SavedBlock> layer = effect.layers.get(effect.currentY);
					if (layer != null && effect.blockIndex < layer.size()) {
						SavedBlock saved = layer.get(effect.blockIndex);
						effect.level.setBlock(saved.pos, saved.state, RESTORE_UPDATE_FLAGS);
						effect.blockIndex++;
						processed++;
					} else {
						effect.currentY++;
						effect.blockIndex = 0;
					}
				}
				return effect.currentY >= effect.maxY;
			}
		});
	}

	private static class SavedBlock {
		final BlockPos pos;
		final BlockState state;

		SavedBlock(BlockPos pos, BlockState state) {
			this.pos = pos;
			this.state = state;
		}
	}

	private static class TerrainEffect {
		final ServerLevel level;
		final Map<Integer, List<SavedBlock>> layers = new HashMap<>();
		final int minY;
		final int maxY;
		final int startX;
		final int startZ;
		int currentY;
		int blockIndex = 0;
		int phase = 0;
		int restoreTimer = 0;
		int totalBlocks = 0;

		TerrainEffect(ServerLevel level, BlockPos center, DyeColor keep) {
			this.level = level;
			this.startX = center.getX() - AREA_SIZE / 2;
			this.startZ = center.getZ() - AREA_SIZE / 2;
			this.minY = level.getMinY();
			this.maxY = level.getMaxY();
			int keepId = keep.getId();
			for (int y = minY; y < maxY; y++) {
				List<SavedBlock> layer = new ArrayList<>();
				for (int x = startX; x < startX + AREA_SIZE; x++) {
					for (int z = startZ; z < startZ + AREA_SIZE; z++) {
						BlockPos pos = new BlockPos(x, y, z);
						BlockState state = level.getBlockState(pos);
						if (state.isAir()) {
							continue;
						}
						int color = ColorUtil.classify(state, level, pos);
						if (color >= 0 && color != keepId) {
							layer.add(new SavedBlock(pos.immutable(), state));
							totalBlocks++;
						}
					}
				}
				if (!layer.isEmpty()) {
					layers.put(y, layer);
				}
			}
			this.currentY = maxY - 1;
		}

		int getBlocksPerTick() {
			return totalBlocks <= 0 ? 1 : Math.max(1, (int) Math.ceil(totalBlocks / (double) TARGET_COLLAPSE_TICKS));
		}
	}

	private ColorCollapse() {}
}
