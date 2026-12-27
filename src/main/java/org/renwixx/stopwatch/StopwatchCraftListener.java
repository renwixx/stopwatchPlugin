package org.renwixx.stopwatch;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

public class StopwatchCraftListener implements Listener {

	private final StopwatchItem stopwatchItem;
	private final LocaleManager localeManager;
	private final NamespacedKey recipeKey;
	private PluginConfig config;
	private NamespacedKey modelKey;

	public StopwatchCraftListener(
		StopwatchItem stopwatchItem,
		LocaleManager localeManager,
		NamespacedKey recipeKey,
		PluginConfig config,
		NamespacedKey modelKey
	) {
		this.stopwatchItem = stopwatchItem;
		this.localeManager = localeManager;
		this.recipeKey = recipeKey;
		this.config = config;
		this.modelKey = modelKey;
	}

	public void updateConfig(PluginConfig config, NamespacedKey modelKey) {
		this.config = config;
		this.modelKey = modelKey;
	}

	@EventHandler
	public void onPlayerJoin(PlayerJoinEvent event) {
		Player player = event.getPlayer();
		if (config.recipeEnabled() && player.hasPermission("stopwatch.craft") && !player.hasDiscoveredRecipe(recipeKey))
			player.discoverRecipe(recipeKey);

		stopwatchItem.refreshInventory(player.getInventory(), localeManager, config, modelKey);
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onInventoryOpen(InventoryOpenEvent event) {
		stopwatchItem.refreshInventory(event.getInventory(), localeManager, config, modelKey);
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onEntityPickupItem(EntityPickupItemEvent event) {
		if (!(event.getEntity() instanceof Player))
			return;

		stopwatchItem.refreshIfOutdated(event.getItem().getItemStack(), localeManager, config, modelKey);
	}

	@EventHandler
	public void onPrepareCraft(PrepareItemCraftEvent event) {
		if (event.getRecipe() == null)
			return;

		ItemStack result = event.getRecipe().getResult();
		if (!stopwatchItem.isStopwatch(result))
			return;

		if (!config.recipeEnabled() || !event.getView().getPlayer().hasPermission("stopwatch.craft")) {
			event.getInventory().setResult(null);
			return;
		}

		stopwatchItem.assignUniqueId(result);
		event.getInventory().setResult(result);
	}
}
