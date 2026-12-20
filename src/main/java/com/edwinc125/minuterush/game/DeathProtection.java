package com.edwinc125.minuterush.game;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Keep-inventory for one player's death, instead of the world-wide game rule. The game decides just before a player
 * dies (see {@code MinuteRushGame.keepsInventoryOnDeath}); a mixin then makes vanilla treat that player's drops, XP
 * and respawn copy as if keepInventory were on. Each player is judged alone, so players on different tasks at the same
 * moment can be protected differently.
 */
public final class DeathProtection {
	/**
	 * @param kept     whether the game kept this player's items
	 * @param hadItems whether there was anything in the inventory when they died
	 */
	public record Death(boolean kept, boolean hadItems, int x, int y, int z) {}

	private static final Map<UUID, Death> deaths = new HashMap<>();

	private DeathProtection() {}

	/** Called just before the player dies, so the drops and respawn that follow can look it up. */
	public static void record(UUID player, Death death) {
		deaths.put(player, death);
	}

	/** Whether the death being handled for this player keeps their inventory and XP. */
	public static boolean keepsInventory(UUID player) {
		Death death = deaths.get(player);
		return death != null && death.kept();
	}

	/** The death just respawned from, removed so it can't protect a later one; null if none was recorded. */
	public static Death take(UUID player) {
		return deaths.remove(player);
	}

	public static void clear() {
		deaths.clear();
	}

	/** What to tell the player when they respawn, or null when there's nothing to say (an empty inventory). */
	public static String message(Death death) {
		if (death == null || !death.hadItems()) {
			return null;
		}
		if (death.kept()) {
			return "Your items were kept: keep-inventory is on for this task.";
		}
		return "Your items were dropped at " + death.x() + ", " + death.y() + ", " + death.z() + ".";
	}
}
