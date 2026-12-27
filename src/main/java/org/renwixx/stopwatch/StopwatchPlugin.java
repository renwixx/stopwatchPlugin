package org.renwixx.stopwatch;

import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.Arrays;
import java.util.List;

public final class StopwatchPlugin extends JavaPlugin {

	private static final List<String> BUILT_IN_LOCALES = Arrays.asList("en", "uk", "ru");

	private BukkitAudiences audiences;
	private StopwatchSoundManager soundManager;
	private LocaleManager localeManager;
	private StopwatchItem stopwatchItem;
	private StopwatchTask stopwatchTask;
	private BukkitTask scheduledTask;
	private NamespacedKey stopwatchRecipeKey;

	@Override
	public void onEnable() {
		saveDefaultConfig();
		saveDefaultLangFiles();

		this.stopwatchRecipeKey = new NamespacedKey(this, "stopwatch_recipe");
		this.stopwatchItem = new StopwatchItem(
			new NamespacedKey(this, "is_stopwatch"),
			new NamespacedKey(this, "is_active"),
			new NamespacedKey(this, "stopwatch_unique_id")
		);

		this.audiences = BukkitAudiences.create(this);
		this.localeManager = new LocaleManager(this);

		int updateFrequency = Math.max(1, getConfig().getInt("update-frequency-ticks", 2));
		int messageRadius = Math.max(0, getConfig().getInt("message-distance", 32));
		String rpManager = getConfig().getString("resource-pack-manager", "minecraft");

		this.soundManager = new StopwatchSoundManager(this, rpManager);
		this.stopwatchTask = new StopwatchTask(
			audiences,
			soundManager,
			localeManager,
			stopwatchItem,
			updateFrequency,
			messageRadius
		);

		getServer().getPluginManager().registerEvents(new InventoryListener(stopwatchItem, stopwatchTask), this);
		getServer().getPluginManager().registerEvents(new StopwatchCraftListener(stopwatchItem, stopwatchRecipeKey), this);

		PluginCommand command = getCommand("stopwatch");
		if (command != null) {
			StopwatchCommand handler = new StopwatchCommand(localeManager, this::reloadPlugin);
			command.setExecutor(handler);
			command.setTabCompleter(handler);
		}

		createStopwatchRecipe(rpManager);
		this.scheduledTask = getServer().getScheduler().runTaskTimer(this, stopwatchTask, 0L, 1L);

		getLogger().info("Stopwatch plugin by Renwixx & Vahgard has been enabled!");
	}

	@Override
	public void onDisable() {
		if (stopwatchTask != null)
			stopwatchTask.stopAll();
		if (scheduledTask != null && !scheduledTask.isCancelled())
			scheduledTask.cancel();
		if (stopwatchRecipeKey != null)
			Bukkit.removeRecipe(stopwatchRecipeKey);
		if (audiences != null) {
			audiences.close();
			audiences = null;
		}
		getLogger().info("Stopwatch plugin has been disabled.");
	}

	private void reloadPlugin() {
		stopwatchTask.stopAll();
		Bukkit.removeRecipe(stopwatchRecipeKey);

		reloadConfig();
		saveDefaultLangFiles();
		localeManager.loadMessages();

		int updateFrequency = Math.max(1, getConfig().getInt("update-frequency-ticks", 2));
		int messageRadius = Math.max(0, getConfig().getInt("message-distance", 32));
		String rpManager = getConfig().getString("resource-pack-manager", "minecraft");

		soundManager.setRpManager(rpManager);
		stopwatchTask.updateSettings(updateFrequency, messageRadius);
		createStopwatchRecipe(rpManager);
	}

	private void saveDefaultLangFiles() {
		for (String langCode : BUILT_IN_LOCALES) {
			String fileName = "lang/" + langCode + ".yml";
			if (!new File(getDataFolder(), fileName).exists())
				saveResource(fileName, false);
		}
	}

	private void createStopwatchRecipe(String rpManager) {
		if (Bukkit.getRecipe(stopwatchRecipeKey) != null)
			return;

		NamespacedKey modelKey = StopwatchItem.resolveModelKey(rpManager, getLogger());
		ItemStack item = stopwatchItem.create(localeManager, modelKey);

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
