package org.renwixx.stopwatch;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public class PlayerPreferences {

	static final float[] VOLUME_STEPS = { 0.15f, 0.25f, 0.50f, 1.00f };

	private final NamespacedKey soundEnabledKey;
	private final NamespacedKey soundVolumeKey;
	private final NamespacedKey actionBarEnabledKey;
	private final NamespacedKey actionBarFormatKey;
	private final NamespacedKey actionBarColorKey;

	public PlayerPreferences(
		NamespacedKey soundEnabledKey,
		NamespacedKey soundVolumeKey,
		NamespacedKey actionBarEnabledKey,
		NamespacedKey actionBarFormatKey,
		NamespacedKey actionBarColorKey
	) {
		this.soundEnabledKey = soundEnabledKey;
		this.soundVolumeKey = soundVolumeKey;
		this.actionBarEnabledKey = actionBarEnabledKey;
		this.actionBarFormatKey = actionBarFormatKey;
		this.actionBarColorKey = actionBarColorKey;
	}

	public boolean isTickSoundEnabled(Player player, PluginConfig config) {
		Byte stored = player.getPersistentDataContainer().get(soundEnabledKey, PersistentDataType.BYTE);
		if (stored == null)
			return config.defaultTickSoundEnabled();

		return stored == 1;
	}

	public boolean toggleTickSound(Player player, PluginConfig config) {
		boolean next = !isTickSoundEnabled(player, config);
		player.getPersistentDataContainer().set(soundEnabledKey, PersistentDataType.BYTE, (byte) (next ? 1 : 0));

		return next;
	}

	public float getTickSoundVolume(Player player, PluginConfig config) {
		Float stored = player.getPersistentDataContainer().get(soundVolumeKey, PersistentDataType.FLOAT);
		if (stored == null || !Float.isFinite(stored))
			return config.defaultTickSoundVolume();

		return Math.max(0.0f, Math.min(1.0f, stored));
	}

	public float cycleTickSoundVolume(Player player, PluginConfig config) {
		float current = getTickSoundVolume(player, config);
		float next = VOLUME_STEPS[0];
		for (float step : VOLUME_STEPS) {
			if (step > current + 0.001f) {
				next = step;
				break;
			}
		}

		player.getPersistentDataContainer().set(soundVolumeKey, PersistentDataType.FLOAT, next);

		return next;
	}

	public boolean isActionBarEnabled(Player player, PluginConfig config) {
		Byte stored = player.getPersistentDataContainer().get(actionBarEnabledKey, PersistentDataType.BYTE);
		if (stored == null)
			return config.defaultActionBarEnabled();

		return stored == 1;
	}

	public boolean toggleActionBar(Player player, PluginConfig config) {
		boolean next = !isActionBarEnabled(player, config);
		player.getPersistentDataContainer().set(actionBarEnabledKey, PersistentDataType.BYTE, (byte) (next ? 1 : 0));

		return next;
	}

	public PluginConfig.TimeFormat getActionBarFormat(Player player, PluginConfig config) {
		PersistentDataContainer pdc = player.getPersistentDataContainer();
		String stored = pdc.get(actionBarFormatKey, PersistentDataType.STRING);
		PluginConfig.TimeFormat parsed = PluginConfig.TimeFormat.parse(stored);

		return parsed != null ? parsed : config.defaultActionBarFormat();
	}

	public PluginConfig.TimeFormat cycleActionBarFormat(Player player, PluginConfig config) {
		PluginConfig.TimeFormat next = getActionBarFormat(player, config).next();
		player.getPersistentDataContainer().set(actionBarFormatKey, PersistentDataType.STRING, next.name());

		return next;
	}

	public PluginConfig.ActionBarColor getActionBarColor(Player player, PluginConfig config) {
		PersistentDataContainer pdc = player.getPersistentDataContainer();
		String stored = pdc.get(actionBarColorKey, PersistentDataType.STRING);
		PluginConfig.ActionBarColor parsed = PluginConfig.ActionBarColor.parse(stored);

		return parsed != null ? parsed : config.defaultActionBarColor();
	}

	public PluginConfig.ActionBarColor cycleActionBarColor(Player player, PluginConfig config) {
		PluginConfig.ActionBarColor next = getActionBarColor(player, config).next();
		player.getPersistentDataContainer().set(actionBarColorKey, PersistentDataType.STRING, next.name());

		return next;
	}
}
