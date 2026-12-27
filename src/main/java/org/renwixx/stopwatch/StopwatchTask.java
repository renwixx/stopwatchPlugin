package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

public class StopwatchTask implements Runnable {

	static final String START_STOP_SOUND = "minecraft:block.note_block.hat";
	static final String BREAK_SOUND = "minecraft:entity.item.break";

	private final Set<UUID> activeTimers = new HashSet<>();
	private final Map<UUID, Integer> playerTicks = new HashMap<>();
	private final StopwatchSoundManager soundManager;
	private final LocaleManager localeManager;
	private final StopwatchItem stopwatchItem;
	private final PlayerPreferences preferences;

	private PluginConfig config;

	public StopwatchTask(
		StopwatchSoundManager soundManager,
		LocaleManager localeManager,
		StopwatchItem stopwatchItem,
		PlayerPreferences preferences,
		PluginConfig config
	) {
		this.soundManager = soundManager;
		this.localeManager = localeManager;
		this.stopwatchItem = stopwatchItem;
		this.preferences = preferences;
		this.config = config;
	}

	public void updateConfig(PluginConfig config) {
		this.config = config;
	}

	public boolean isDestroyOnBreak() {
		return config.destroyOnBreak();
	}

	@Override
	public void run() {
		for (Player player : Bukkit.getOnlinePlayers()) {
			UUID playerId = player.getUniqueId();
			ItemStack mainHand = player.getInventory().getItemInMainHand();
			boolean hasActiveTimer = activeTimers.contains(playerId);

			if (hasActiveTimer) {
				if (!stopwatchItem.isActive(mainHand)) {
					handleExtraFinish(player);
					continue;
				}
				Block blockBelow = player.getLocation().subtract(0, config.blockOffsetY(), 0).getBlock();
				if (config.finishBlocks().contains(blockBelow.getType()))
					handleFinish(player, mainHand);
			} else if (stopwatchItem.isStopwatch(mainHand) && !stopwatchItem.isActive(mainHand)) {
				if (!player.hasPermission("stopwatch.use"))
					continue;
				Block blockBelow = player.getLocation().subtract(0, config.blockOffsetY(), 0).getBlock();
				if (config.startBlocks().contains(blockBelow.getType()))
					handleStart(player, mainHand);
			}
		}

		if (activeTimers.isEmpty())
			return;

		Iterator<UUID> iterator = activeTimers.iterator();
		while (iterator.hasNext()) {
			UUID uuid = iterator.next();
			Player player = Bukkit.getPlayer(uuid);
			if (player == null || !player.isOnline()) {
				iterator.remove();
				playerTicks.remove(uuid);
				soundManager.stopTicking(uuid);
				continue;
			}
			tick(player);
		}
	}

	public void breakStopwatch(Player player) {
		if (stopTimerAndBroadcast(player, "stopwatch.broke"))
			playBreakEffects(player);
	}

	public void cancelStopwatch(Player player) {
		stopTimerAndBroadcast(player, "stopwatch.cancelled");
	}

	public void refreshSound(Player player) {
		if (!activeTimers.contains(player.getUniqueId()))
			return;

		soundManager.startTicking(
			player,
			preferences.isTickSoundEnabled(player, config),
			preferences.getTickSoundVolume(player, config)
		);
	}

	public void resetPlayer(Player player) {
		boolean wasActive = activeTimers.remove(player.getUniqueId());
		playerTicks.remove(player.getUniqueId());
		soundManager.stopTicking(player);
		resetActiveItemsInInventory(player);
		if (wasActive && player.isOnline())
			player.sendActionBar(Component.empty());
	}

	public void stopAll() {
		for (UUID uuid : new ArrayList<>(activeTimers)) {
			Player player = Bukkit.getPlayer(uuid);
			if (player != null)
				resetPlayer(player);
		}

		activeTimers.clear();
		playerTicks.clear();
		soundManager.stopAll();
	}

	static String formatTime(int ticks) {
		return PluginConfig.TimeFormat.FULL.format(ticks);
	}

	private boolean stopTimerAndBroadcast(Player player, String messageKey) {
		if (!activeTimers.remove(player.getUniqueId()))
			return false;

		playerTicks.remove(player.getUniqueId());
		soundManager.stopTicking(player);
		player.sendActionBar(Component.empty());

		Map<String, Component> placeholders = Map.of("%player_name%", player.displayName());
		broadcastMessage(player, recipient -> localeManager.getComponent(recipient, messageKey, placeholders));

		return true;
	}

	private void tick(Player player) {
		int ticks = playerTicks.getOrDefault(player.getUniqueId(), 0) + 1;
		playerTicks.put(player.getUniqueId(), ticks);

		if (ticks % config.updateFrequency() == 0 && preferences.isActionBarEnabled(player, config))
			sendTimerActionBar(player, ticks);
	}

	private void sendTimerActionBar(Player player, int ticks) {
		PluginConfig.TimeFormat format = preferences.getActionBarFormat(player, config);
		PluginConfig.ActionBarColor color = preferences.getActionBarColor(player, config);
		player.sendActionBar(Component.text(format.format(ticks), color.textColor()));
	}

	private void broadcastMessage(Player centerPlayer, Function<Player, Component> messageForRecipient) {
		centerPlayer.sendMessage(messageForRecipient.apply(centerPlayer));
		int messageRadius = config.messageRadius();
		if (messageRadius <= 0)
			return;

		double radiusSquared = (double) messageRadius * messageRadius;
		Location center = centerPlayer.getLocation();
		for (Player other : centerPlayer.getWorld().getPlayers()) {
			if (!other.equals(centerPlayer) && other.getLocation().distanceSquared(center) <= radiusSquared)
				other.sendMessage(messageForRecipient.apply(other));
		}
	}

	private void handleStart(Player player, ItemStack item) {
		activeTimers.add(player.getUniqueId());
		playerTicks.put(player.getUniqueId(), 0);
		soundManager.startTicking(
			player,
			preferences.isTickSoundEnabled(player, config),
			preferences.getTickSoundVolume(player, config)
		);
		stopwatchItem.setActive(item, true);

		player.playSound(player.getLocation(), START_STOP_SOUND, SoundCategory.MASTER, 1f, 2f);

		Map<String, Component> placeholders = Map.of("%player_name%", player.displayName());
		broadcastMessage(player, recipient -> localeManager.getComponent(recipient, "stopwatch.start", placeholders));
	}

	private void handleFinish(Player player, ItemStack item) {
		int finalTicks = playerTicks.getOrDefault(player.getUniqueId(), 0);
		activeTimers.remove(player.getUniqueId());
		playerTicks.remove(player.getUniqueId());
		soundManager.stopTicking(player);
		stopwatchItem.setActive(item, false);

		player.playSound(player.getLocation(), START_STOP_SOUND, SoundCategory.MASTER, 1f, 2f);
		if (preferences.isActionBarEnabled(player, config))
			sendTimerActionBar(player, finalTicks);

		Map<String, Component> placeholders = Map.of(
			"%player_name%", player.displayName(),
			"%time%", Component.text(formatTime(finalTicks)),
			"%ticks%", Component.text(finalTicks)
		);
		broadcastMessage(player, recipient -> localeManager.getComponent(recipient, "stopwatch.stop", placeholders));
	}

	private void handleExtraFinish(Player player) {
		if (!config.destroyOnBreak()) {
			resetActiveItemsInInventory(player);
			cancelStopwatch(player);
			return;
		}

		PlayerInventory inventory = player.getInventory();
		ItemStack[] contents = inventory.getContents();
		for (int i = 0; i < contents.length; i++) {
			if (stopwatchItem.isActive(contents[i]))
				inventory.setItem(i, null);
		}

		if (stopwatchItem.isActive(inventory.getItemInOffHand()))
			inventory.setItemInOffHand(null);

		if (stopwatchItem.isActive(player.getItemOnCursor()))
			player.setItemOnCursor(null);

		breakStopwatch(player);
	}

	private void resetActiveItemsInInventory(Player player) {
		PlayerInventory inventory = player.getInventory();
		ItemStack[] contents = inventory.getContents();
		for (int i = 0; i < contents.length; i++) {
			if (stopwatchItem.isActive(contents[i])) {
				stopwatchItem.setActive(contents[i], false);
				inventory.setItem(i, contents[i]);
			}
		}

		ItemStack offHand = inventory.getItemInOffHand();
		if (stopwatchItem.isActive(offHand)) {
			stopwatchItem.setActive(offHand, false);
			inventory.setItemInOffHand(offHand);
		}

		ItemStack cursor = player.getItemOnCursor();
		if (stopwatchItem.isActive(cursor)) {
			stopwatchItem.setActive(cursor, false);
			player.setItemOnCursor(cursor);
		}
	}

	private void playBreakEffects(Player player) {
		player.getWorld().playSound(player.getLocation(), BREAK_SOUND, SoundCategory.PLAYERS, 1f, 1f);
		player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1, 0), 30, 0.3, 0.3, 0.3, 0.05);
	}
}
