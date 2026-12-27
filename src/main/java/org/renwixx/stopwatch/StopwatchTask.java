package org.renwixx.stopwatch;

import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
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

public class StopwatchTask implements Runnable {

	private final Set<UUID> activeTimers = new HashSet<>();
	private final Map<UUID, Integer> playerTicks = new HashMap<>();
	private final BukkitAudiences audiences;
	private final StopwatchSoundManager soundManager;
	private final LocaleManager localeManager;
	private final StopwatchItem stopwatchItem;

	private int updateFrequency;
	private int messageRadius;

	public StopwatchTask(
		BukkitAudiences audiences,
		StopwatchSoundManager soundManager,
		LocaleManager localeManager,
		StopwatchItem stopwatchItem,
		int updateFrequency,
		int messageRadius
	) {
		this.audiences = audiences;
		this.soundManager = soundManager;
		this.localeManager = localeManager;
		this.stopwatchItem = stopwatchItem;
		updateSettings(updateFrequency, messageRadius);
	}

	public void updateSettings(int updateFrequency, int messageRadius) {
		this.updateFrequency = Math.max(1, updateFrequency);
		this.messageRadius = Math.max(0, messageRadius);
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
				Block blockBelow = player.getLocation().subtract(0, 1.5, 0).getBlock();
				if (blockBelow.getType() == Material.EMERALD_BLOCK)
					handleFinish(player, mainHand);
			} else if (stopwatchItem.isStopwatch(mainHand) && !stopwatchItem.isActive(mainHand)) {
				Block blockBelow = player.getLocation().subtract(0, 1.5, 0).getBlock();
				if (blockBelow.getType() == Material.DIAMOND_BLOCK)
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
				continue;
			}
			tick(player);
		}
	}

	public void breakStopwatch(Player player) {
		playBreakEffects(player);

		if (activeTimers.remove(player.getUniqueId())) {
			playerTicks.remove(player.getUniqueId());
			soundManager.stopTicking(player);

			Component breakMessage = localeManager.getComponent(
				"stopwatch.broke",
				"%player_name%", player.getDisplayName()
			);
			broadcastMessage(player, breakMessage);
		}
	}

	public void resetPlayer(Player player) {
		activeTimers.remove(player.getUniqueId());
		playerTicks.remove(player.getUniqueId());
		soundManager.stopTicking(player);

		PlayerInventory inventory = player.getInventory();
		ItemStack[] contents = inventory.getContents();
		for (int i = 0; i < contents.length; i++) {
			if (stopwatchItem.isActive(contents[i]))
				stopwatchItem.setActive(contents[i], false);
		}

		ItemStack offHand = inventory.getItemInOffHand();
		if (stopwatchItem.isActive(offHand))
			stopwatchItem.setActive(offHand, false);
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
		long totalMillis = (long) ticks * 50;
		long hours = totalMillis / 3_600_000;
		long minutes = (totalMillis % 3_600_000) / 60_000;
		long seconds = (totalMillis % 60_000) / 1_000;
		long millis = totalMillis % 1_000;

		return String.format("%02d:%02d:%02d.%03d", hours, minutes, seconds, millis);
	}

	private void tick(Player player) {
		int ticks = playerTicks.getOrDefault(player.getUniqueId(), 0) + 1;
		playerTicks.put(player.getUniqueId(), ticks);

		if (ticks % updateFrequency == 0) {
			Component timeComponent = Component.text(formatTime(ticks), NamedTextColor.GREEN);
			audiences.player(player).sendActionBar(timeComponent);
		}
	}

	private void broadcastMessage(Player centerPlayer, Component message) {
		audiences.player(centerPlayer).sendMessage(message);
		if (messageRadius <= 0)
			return;

		double radiusSquared = (double) messageRadius * messageRadius;
		Location center = centerPlayer.getLocation();
		for (Player other : centerPlayer.getWorld().getPlayers()) {
			if (!other.equals(centerPlayer) && other.getLocation().distanceSquared(center) <= radiusSquared)
				audiences.player(other).sendMessage(message);
		}
	}

	private void handleStart(Player player, ItemStack item) {
		activeTimers.add(player.getUniqueId());
		playerTicks.put(player.getUniqueId(), 0);
		soundManager.startTicking(player);
		stopwatchItem.setActive(item, true);

		player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.MASTER, 1f, 2f);

		Component startMessage = localeManager.getComponent(
			"stopwatch.start",
			"%player_name%", player.getDisplayName()
		);
		broadcastMessage(player, startMessage);
	}

	private void handleFinish(Player player, ItemStack item) {
		int finalTicks = playerTicks.getOrDefault(player.getUniqueId(), 0);
		activeTimers.remove(player.getUniqueId());
		playerTicks.remove(player.getUniqueId());
		soundManager.stopTicking(player);
		stopwatchItem.setActive(item, false);

		player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.MASTER, 1f, 2f);

		Component finishMessage = localeManager.getComponent(
			"stopwatch.stop",
			"%player_name%", player.getDisplayName(),
			"%time%", formatTime(finalTicks),
			"%ticks%", Integer.toString(finalTicks)
		);
		broadcastMessage(player, finishMessage);
	}

	private void handleExtraFinish(Player player) {
		PlayerInventory inventory = player.getInventory();
		ItemStack[] contents = inventory.getContents();
		for (int i = 0; i < contents.length; i++) {
			if (stopwatchItem.isActive(contents[i]))
				inventory.setItem(i, null);
		}

		if (stopwatchItem.isActive(inventory.getItemInOffHand()))
			inventory.setItemInOffHand(null);

		breakStopwatch(player);
	}

	private void playBreakEffects(Player player) {
		player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 1f, 1f);
		player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1, 0), 30, 0.3, 0.3, 0.3, 0.05);
	}
}
