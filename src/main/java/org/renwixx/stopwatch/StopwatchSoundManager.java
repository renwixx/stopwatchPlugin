package org.renwixx.stopwatch;

import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class StopwatchSoundManager {

	private static final SoundCategory SOUND_CATEGORY = SoundCategory.MASTER;
	private static final float PITCH = 1.0f;

	private final JavaPlugin plugin;
	private final Map<UUID, BukkitTask> activeTasks = new HashMap<>();
	private String tickSound;
	private boolean defaultEnabled = true;
	private float defaultVolume = 0.25f;
	private long intervalTicks = 8L;

	public StopwatchSoundManager(JavaPlugin plugin, String rpManager) {
		this.plugin = plugin;
		setRpManager(rpManager);
	}

	public StopwatchSoundManager(JavaPlugin plugin, PluginConfig config) {
		this.plugin = plugin;
		updateConfig(config);
	}

	public void updateConfig(PluginConfig config) {
		setRpManager(config.rpManager());
		this.defaultEnabled = config.defaultTickSoundEnabled();
		this.defaultVolume = config.defaultTickSoundVolume();
		this.intervalTicks = config.tickSoundIntervalTicks();
	}

	public void setRpManager(String rpManager) {
		String namespace = rpManager == null ? "" : rpManager.trim().toLowerCase(Locale.ROOT);
		while (namespace.endsWith(":"))
			namespace = namespace.substring(0, namespace.length() - 1);

		if (namespace.isEmpty())
			namespace = "minecraft";

		this.tickSound = namespace + ":stopwatch";
	}

	public void startTicking(Player player) {
		startTicking(player, defaultEnabled, defaultVolume);
	}

	public void startTicking(Player player, boolean enabled, float volume) {
		stopTicking(player);
		if (!enabled || volume <= 0f || !player.isOnline())
			return;

		BukkitTask[] taskRef = new BukkitTask[1];
		BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
			if (player.isOnline()) {
				player.playSound(player.getLocation(), tickSound, SOUND_CATEGORY, volume, PITCH);
			} else {
				BukkitTask removed = activeTasks.remove(player.getUniqueId());
				BukkitTask toCancel = removed != null ? removed : taskRef[0];
				if (toCancel != null)
					toCancel.cancel();
			}
		}, 0L, intervalTicks);

		taskRef[0] = task;
		activeTasks.put(player.getUniqueId(), task);
	}

	public void stopTicking(Player player) {
		BukkitTask task = activeTasks.remove(player.getUniqueId());
		if (task != null)
			task.cancel();
	}

	public void stopAll() {
		for (BukkitTask task : activeTasks.values())
			task.cancel();

		activeTasks.clear();
	}
}
