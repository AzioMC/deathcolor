package dev.azio.colorclutch;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** Color Clutch: pick a color, stand on it, or fall. Structure based on the DeathLetter mod by KooBrs (CC BY 4.0). */
public class ColorClutchMod implements ModInitializer {
	public static final String MODID = "colorclutch";

	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> ColorCommands.register(dispatcher));
		ServerTickEvents.END_SERVER_TICK.register(ColorRound::tick);
	}
}
