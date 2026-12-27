package org.renwixx.stopwatch;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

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
		syncRecipeDiscovery(player);
		stopwatchItem.refreshInventory(player.getInventory(), localeManager, config, modelKey);
	}

	void syncRecipeDiscovery(Player player) {
		if (canUseRecipe(player))
			discoverIfAllowed(player);
		else
			undiscoverIfDisallowed(player);
	}

	void discoverIfAllowed(Player player) {
		if (canUseRecipe(player) && !player.hasDiscoveredRecipe(recipeKey))
			player.discoverRecipe(recipeKey);
	}

	void undiscoverIfDisallowed(Player player) {
		if (!canUseRecipe(player) && player.hasDiscoveredRecipe(recipeKey))
			player.undiscoverRecipe(recipeKey);
	}

	private boolean canUseRecipe(Player player) {
		return config.recipeEnabled() && player.hasPermission("stopwatch.craft");
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onInventoryOpen(InventoryOpenEvent event) {
		Inventory inventory = event.getInventory();
		if (isRefreshableStorage(inventory))
			stopwatchItem.refreshInventory(inventory, localeManager, config, modelKey);
	}

	static boolean isRefreshableStorage(Inventory inventory) {
		if (inventory == null)
			return false;
		if (inventory.getType() == InventoryType.ENDER_CHEST) {
			InventoryHolder holder = inventory.getHolder(false);
			return holder == null || holder instanceof Player;
		}

		return inventory.getLocation() != null;
	}

	void registerCrafterGuard(Plugin plugin) {
		registerCrafterGuard(plugin, "org.bukkit.event.block.CrafterCraftEvent");
	}

	@SuppressWarnings("unchecked")
	void registerCrafterGuard(Plugin plugin, String eventClassName) {
		try {
			Class<?> rawClass = Class.forName(eventClassName);
			if (!Event.class.isAssignableFrom(rawClass))
				return;

			Class<? extends Event> eventClass = (Class<? extends Event>) rawClass;
			Method getResult = eventClass.getMethod("getResult");

			plugin.getServer().getPluginManager().registerEvent(
				eventClass,
				this,
				EventPriority.HIGHEST,
				(listener, event) -> handleCrafterCraft(event, getResult),
				plugin,
				true
			);
		} catch (ClassNotFoundException ignored) {
			// Minecraft < 1.21 does not include CrafterCraftEvent.
		} catch (ReflectiveOperationException e) {
			plugin.getLogger().warning("Failed to register CrafterCraftEvent guard: " + e.getMessage());
		}
	}

	void handleCrafterCraft(Event event, Method getResult) {
		if (!(event instanceof Cancellable cancellable))
			return;

		try {
			Object result = getResult.invoke(event);
			if (result instanceof ItemStack stack && stopwatchItem.isStopwatch(stack))
				cancellable.setCancelled(true);
		} catch (ReflectiveOperationException ignored) {
		}
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onEntityPickupItem(EntityPickupItemEvent event) {
		if (!(event.getEntity() instanceof Player))
			return;

		// Item#getItemStack() returns a copy, so refreshed metadata must be written back to the entity.
		ItemStack stack = event.getItem().getItemStack();
		if (stopwatchItem.refreshIfOutdated(stack, localeManager, config, modelKey))
			event.getItem().setItemStack(stack);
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

	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
	public void onCraftItem(CraftItemEvent event) {
		if (event.getRecipe() == null)
			return;

		ItemStack recipeResult = event.getRecipe().getResult();
		if (!stopwatchItem.isStopwatch(recipeResult))
			return;

		if (!config.recipeEnabled() || !event.getWhoClicked().hasPermission("stopwatch.craft")) {
			event.setCancelled(true);
			return;
		}

		if (event.getAction() == InventoryAction.NOTHING)
			return;

		if (!event.isShiftClick() || !(event.getWhoClicked() instanceof Player player))
			return;

		// Shift-craft copies one PrepareItemCraftEvent result multiple times, which would share one UUID and stack clocks.
		CraftingInventory craftingInventory = event.getInventory();
		ItemStack preparedResult = craftingInventory.getResult();
		if (preparedResult == null || !stopwatchItem.isStopwatch(preparedResult))
			return;

		ItemStack[] matrix = craftingInventory.getMatrix();
		int maxCrafts = countMaxCrafts(matrix);
		if (maxCrafts <= 1)
			return;

		int emptySlots = countEmptySlots(player.getInventory().getStorageContents());
		int crafts = Math.min(maxCrafts, emptySlots);
		event.setCancelled(true);
		if (crafts <= 0)
			return;

		consumeMatrix(matrix, crafts);
		craftingInventory.setMatrix(matrix);
		if (crafts >= maxCrafts) {
			craftingInventory.setResult(null);
		} else {
			ItemStack nextResult = preparedResult.clone();
			stopwatchItem.assignUniqueId(nextResult);
			craftingInventory.setResult(nextResult);
		}
		for (int i = 0; i < crafts; i++) {
			ItemStack copy = preparedResult.clone();
			stopwatchItem.assignUniqueId(copy);
			player.getInventory().addItem(copy);
		}
	}

	private static int countMaxCrafts(ItemStack[] matrix) {
		int maxCrafts = Integer.MAX_VALUE;
		for (ItemStack slot : matrix) {
			if (slot == null || slot.getType().isAir())
				continue;
			maxCrafts = Math.min(maxCrafts, slot.getAmount());
		}

		return maxCrafts == Integer.MAX_VALUE ? 0 : maxCrafts;
	}

	private static int countEmptySlots(ItemStack[] storage) {
		int empty = 0;
		for (ItemStack slot : storage) {
			if (slot == null || slot.getType().isAir())
				empty++;
		}

		return empty;
	}

	private static void consumeMatrix(ItemStack[] matrix, int crafts) {
		for (int i = 0; i < matrix.length; i++) {
			ItemStack slot = matrix[i];
			if (slot == null || slot.getType().isAir())
				continue;
			int remaining = slot.getAmount() - crafts;
			if (remaining <= 0)
				matrix[i] = null;
			else
				slot.setAmount(remaining);
		}
	}
}
