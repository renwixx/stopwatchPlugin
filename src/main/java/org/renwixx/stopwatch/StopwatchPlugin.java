package org.renwixx.stopwatch;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Method;

public final class StopwatchPlugin extends JavaPlugin {

	// Bukkit#updateRecipes() was introduced in Paper 1.19.4+.
	private static final Method UPDATE_RECIPES = findUpdateRecipesMethod();

	private StopwatchSoundManager soundManager;
	private LocaleManager localeManager;
	private StopwatchItem stopwatchItem;
	private PlayerPreferences preferences;
	private StopwatchTask stopwatchTask;
	private StopwatchCraftListener craftListener;
	private StopwatchMenu stopwatchMenu;
	private BukkitTask scheduledTask;
	private NamespacedKey stopwatchRecipeKey;
	private PluginConfig currentConfig;
	private NamespacedKey currentModelKey;

	@Override
	public void onEnable() {
		saveDefaultConfig();

		this.stopwatchRecipeKey = new NamespacedKey(this, "stopwatch_recipe");
		this.stopwatchItem = new StopwatchItem(
			new NamespacedKey(this, "is_stopwatch"),
			new NamespacedKey(this, "is_active"),
			new NamespacedKey(this, "stopwatch_unique_id"),
			new NamespacedKey(this, "lore_sig")
		);
		this.preferences = new PlayerPreferences(
			new NamespacedKey(this, "pref_sound_enabled"),
			new NamespacedKey(this, "pref_sound_volume"),
			new NamespacedKey(this, "pref_actionbar_enabled"),
			new NamespacedKey(this, "pref_actionbar_format"),
			new NamespacedKey(this, "pref_actionbar_color")
		);

		PluginConfig config = PluginConfig.load(getConfig(), getLogger());
		NamespacedKey modelKey = StopwatchItem.resolveModelKey(config.rpManager(), getLogger());
		this.currentConfig = config;
		this.currentModelKey = modelKey;

		this.localeManager = new LocaleManager(this, config);
		this.soundManager = new StopwatchSoundManager(this, config);
		this.stopwatchTask = new StopwatchTask(soundManager, localeManager, stopwatchItem, preferences, config);
		this.craftListener = new StopwatchCraftListener(stopwatchItem, localeManager, stopwatchRecipeKey, config, modelKey);
		this.stopwatchMenu = new StopwatchMenu(
			localeManager,
			preferences,
			config,
			stopwatchTask::refreshSound,
			stopwatchTask::refreshActionBar
		);

		getServer().getPluginManager().registerEvents(new InventoryListener(this, stopwatchItem, stopwatchTask), this);
		getServer().getPluginManager().registerEvents(craftListener, this);
		craftListener.registerCrafterGuard(this);
		getServer().getPluginManager().registerEvents(stopwatchMenu, this);

		PluginCommand command = getCommand("stopwatch");
		if (command != null) {
			StopwatchCommand handler = new StopwatchCommand(
				localeManager,
				this::reloadPlugin,
				this::giveStopwatch,
				stopwatchMenu::open
			);
			command.setExecutor(handler);
			command.setTabCompleter(handler);
		}

		createStopwatchRecipe(config, modelKey);
		this.scheduledTask = getServer().getScheduler().runTaskTimer(this, stopwatchTask, 0L, 1L);

		getLogger().info("Stopwatch plugin by Renwixx & Vahgard has been enabled!");
	}

	@Override
	public void onDisable() {
		if (stopwatchMenu != null)
			stopwatchMenu.closeAll();
		if (stopwatchTask != null)
			stopwatchTask.stopAll();
		if (scheduledTask != null && !scheduledTask.isCancelled())
			scheduledTask.cancel();
		if (stopwatchRecipeKey != null)
			Bukkit.removeRecipe(stopwatchRecipeKey);
		getLogger().info("Stopwatch plugin has been disabled.");
	}

	private void reloadPlugin() {
		stopwatchMenu.closeAll();
		stopwatchTask.stopAll();

		reloadConfig();
		PluginConfig config = PluginConfig.load(getConfig(), getLogger());
		NamespacedKey modelKey = StopwatchItem.resolveModelKey(config.rpManager(), getLogger());
		this.currentConfig = config;
		this.currentModelKey = modelKey;

		localeManager.reload(config);
		soundManager.updateConfig(config);
		stopwatchTask.updateConfig(config);
		craftListener.updateConfig(config, modelKey);
		stopwatchMenu.updateConfig(config);

		// CraftBukkit resolves undiscoverRecipe via RecipeManager, so undiscover before removing the recipe.
		for (Player player : Bukkit.getOnlinePlayers())
			craftListener.undiscoverIfDisallowed(player);

		Bukkit.removeRecipe(stopwatchRecipeKey);
		createStopwatchRecipe(config, modelKey);
		updateClientRecipes();

		for (Player player : Bukkit.getOnlinePlayers()) {
			craftListener.discoverIfAllowed(player);
			stopwatchItem.refreshInventory(player.getInventory(), localeManager, config, modelKey);

			ItemStack cursor = player.getItemOnCursor();
			if (stopwatchItem.refreshIfOutdated(cursor, localeManager, config, modelKey))
				player.setItemOnCursor(cursor);

			InventoryView view = player.getOpenInventory();
			if (view != null) {
				Inventory top = view.getTopInventory();
				if (StopwatchCraftListener.isRefreshableStorage(top))
					stopwatchItem.refreshInventory(top, localeManager, config, modelKey);
			}
		}
	}

	private void giveStopwatch(Player target) {
		ItemStack item = stopwatchItem.create(localeManager, currentConfig, currentModelKey);
		stopwatchItem.assignUniqueId(item);
		for (ItemStack overflow : target.getInventory().addItem(item).values())
			target.getWorld().dropItemNaturally(target.getLocation(), overflow);
	}

	private void createStopwatchRecipe(PluginConfig config, NamespacedKey modelKey) {
		if (!config.recipeEnabled() || Bukkit.getRecipe(stopwatchRecipeKey) != null)
			return;

		ItemStack item = stopwatchItem.create(localeManager, config, modelKey);

		ShapedRecipe recipe = new ShapedRecipe(stopwatchRecipeKey, item);
		recipe.shape(
			"Q#Q",
			"#X#",
			"Q#Q"
		);
		recipe.setIngredient('Q', Material.QUARTZ);
		recipe.setIngredient('#', Material.GOLD_INGOT);
		recipe.setIngredient('X', Material.REDSTONE);
		Bukkit.addRecipe(recipe);
	}

	private void updateClientRecipes() {
		if (UPDATE_RECIPES == null)
			return;

		try {
			UPDATE_RECIPES.invoke(null);
		} catch (ReflectiveOperationException e) {
			getLogger().warning("Failed to resend recipes to clients: " + e.getMessage());
		}
	}

	private static Method findUpdateRecipesMethod() {
		try {
			return Bukkit.class.getMethod("updateRecipes");
		} catch (NoSuchMethodException ignored) {
			return null;
		}
	}
}
