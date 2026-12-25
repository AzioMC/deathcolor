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
 * Removes every block around a player that is NOT the chosen color (top layer first, so it caves in),
 * waits a bit, then puts everything back from the bottom up.
 * Blocks that must never go (bedrock, barriers, chests and other block entities) are left alone.
 */
public final class ColorCollapse {
	private static final int AREA_SIZE = 64;
	private static final int LAYERS_PER_TICK = 8;
	private static final int RESTORE_BLOCKS_PER_TICK = 4096;
	private static final int RESTORE_DELAY_TICKS = 300;
	/** send to clients, but don't cause neighbour updates */
	private static final int FLAGS = 2 | 16;
	private static final List<Effect> EFFECTS = new ArrayList<>();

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
		for (Effect e : EFFECTS) {
			if (e.level == level && e.startX == startX && e.startZ == startZ) {
				return;
			}
		}
		EFFECTS.add(new Effect(level, startX, startZ, keep));
	}

	public static void tick() {
		EFFECTS.removeIf(Effect::tick);
	}

	private record Saved(BlockPos pos, BlockState state) {}

	private static final class Effect {
		final ServerLevel level;
		final int startX;
		final int startZ;
		final int minY;
		final int maxY;
		final int keepId;
		final Map<Integer, List<Saved>> layers = new HashMap<>();
		int scanY;
		int phase = 0;
		int timer = RESTORE_DELAY_TICKS;
		int restoreY;
		int restoreIndex = 0;

		Effect(ServerLevel level, int startX, int startZ, DyeColor keep) {
			this.level = level;
			this.startX = startX;
			this.startZ = startZ;
			this.minY = level.getMinY();
			this.maxY = level.getMaxY();
			this.keepId = keep.getId();
			this.scanY = this.maxY - 1;
		}

		/** @return true when this effect is completely finished */
		boolean tick() {
			if (this.phase == 0) {
				for (int i = 0; i < LAYERS_PER_TICK && this.scanY >= this.minY; i++) {
					this.collapseLayer(this.scanY--);
				}
				if (this.scanY < this.minY) {
					this.phase = 1;
				}
				return false;
			}
			if (this.phase == 1) {
				if (--this.timer <= 0) {
					this.phase = 2;
					this.restoreY = this.minY;
				}
				return false;
			}
			int done = 0;
			while (done < RESTORE_BLOCKS_PER_TICK && this.restoreY < this.maxY) {
				List<Saved> layer = this.layers.get(this.restoreY);
				if (layer != null && this.restoreIndex < layer.size()) {
					Saved saved = layer.get(this.restoreIndex++);
					this.level.setBlock(saved.pos(), saved.state(), FLAGS);
					done++;
				} else {
					this.restoreY++;
					this.restoreIndex = 0;
				}
			}
			return this.restoreY >= this.maxY;
		}

		private void collapseLayer(int y) {
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			List<Saved> removed = null;
			for (int x = this.startX; x < this.startX + AREA_SIZE; x++) {
				for (int z = this.startZ; z < this.startZ + AREA_SIZE; z++) {
					pos.set(x, y, z);
					BlockState state = this.level.getBlockState(pos);
					if (state.isAir()) {
						continue;
					}
					int color = ColorUtil.classify(state, this.level, pos);
					if (color < 0 || color == this.keepId) {
						continue;
					}
					if (removed == null) {
						removed = new ArrayList<>();
					}
					removed.add(new Saved(pos.immutable(), state));
					this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
				}
			}
			if (removed != null) {
				this.layers.put(y, removed);
			}
		}
	}

	private ColorCollapse() {}
}
