package org.renwixx.stopwatch;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

public class StopwatchCraftListener implements Listener {

	private final StopwatchItem stopwatchItem;
	private final NamespacedKey recipeKey;

	public StopwatchCraftListener(StopwatchItem stopwatchItem, NamespacedKey recipeKey) {
		this.stopwatchItem = stopwatchItem;
		this.recipeKey = recipeKey;
	}

	@EventHandler
	public void onPlayerJoin(PlayerJoinEvent event) {
		Player player = event.getPlayer();
		if (!player.hasDiscoveredRecipe(recipeKey))
			player.discoverRecipe(recipeKey);
	}

	@EventHandler
	public void onPrepareCraft(PrepareItemCraftEvent event) {
		if (event.getRecipe() == null)
			return;

		ItemStack result = event.getRecipe().getResult();
		if (!stopwatchItem.isStopwatch(result))
			return;

		stopwatchItem.assignUniqueId(result);
		event.getInventory().setResult(result);
	}
}
