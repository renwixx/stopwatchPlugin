package org.renwixx.stopwatch;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class StopwatchPlugin extends JavaPlugin {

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
		this.stopwatchMenu = new StopwatchMenu(localeManager, preferences, config, stopwatchTask::refreshSound);

		getServer().getPluginManager().registerEvents(new InventoryListener(stopwatchItem, stopwatchTask), this);
		getServer().getPluginManager().registerEvents(craftListener, this);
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
		Bukkit.removeRecipe(stopwatchRecipeKey);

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
		createStopwatchRecipe(config, modelKey);

		for (Player player : Bukkit.getOnlinePlayers())
			stopwatchItem.refreshInventory(player.getInventory(), localeManager, config, modelKey);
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
}
