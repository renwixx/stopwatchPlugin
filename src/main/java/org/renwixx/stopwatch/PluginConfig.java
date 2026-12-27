package org.renwixx.stopwatch;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

public record PluginConfig(
	LocaleMode localeMode,
	String defaultLocale,
	Set<Material> startBlocks,
	Set<Material> finishBlocks,
	int blockDepth,
	boolean recipeEnabled,
	boolean destroyOnBreak,
	int updateFrequency,
	int messageRadius,
	String rpManager,
	boolean defaultTickSoundEnabled,
	float defaultTickSoundVolume,
	long tickSoundIntervalTicks,
	boolean defaultActionBarEnabled,
	TimeFormat defaultActionBarFormat,
	ActionBarColor defaultActionBarColor
) {

	public enum LocaleMode {
		AUTO,
		FIXED
	}

	public enum TimeFormat {
		FULL,
		COMPACT,
		SECONDS,
		TICKS;

		public String format(int ticks) {
			int safeTicks = Math.max(0, ticks);
			long totalMillis = (long) safeTicks * 50;
			long hours = totalMillis / 3_600_000;
			long minutes = (totalMillis % 3_600_000) / 60_000;
			long seconds = (totalMillis % 60_000) / 1_000;
			long millis = totalMillis % 1_000;

			return switch (this) {
				case FULL -> String.format(Locale.ROOT, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis);
				case COMPACT -> hours > 0
					? String.format(Locale.ROOT, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis)
					: String.format(Locale.ROOT, "%02d:%02d.%03d", minutes, seconds, millis);
				case SECONDS -> String.format(Locale.ROOT, "%.3fs", totalMillis / 1000.0);
				case TICKS -> safeTicks + "t";
			};
		}

		public TimeFormat next() {
			TimeFormat[] values = values();

			return values[(ordinal() + 1) % values.length];
		}

		public static TimeFormat parse(String raw) {
			if (raw == null || raw.isBlank())
				return null;

			try {
				return valueOf(raw.trim().toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException ignored) {
				return null;
			}
		}
	}

	public enum ActionBarColor {
		GREEN(NamedTextColor.GREEN, Material.LIME_WOOL),
		AQUA(NamedTextColor.AQUA, Material.LIGHT_BLUE_WOOL),
		YELLOW(NamedTextColor.YELLOW, Material.YELLOW_WOOL),
		GOLD(NamedTextColor.GOLD, Material.ORANGE_WOOL),
		WHITE(NamedTextColor.WHITE, Material.WHITE_WOOL),
		RED(NamedTextColor.RED, Material.RED_WOOL);

		private final NamedTextColor textColor;
		private final Material icon;

		ActionBarColor(NamedTextColor textColor, Material icon) {
			this.textColor = textColor;
			this.icon = icon;
		}

		public NamedTextColor textColor() {
			return textColor;
		}

		public Material icon() {
			return icon;
		}

		public ActionBarColor next() {
			ActionBarColor[] values = values();

			return values[(ordinal() + 1) % values.length];
		}

		public static ActionBarColor parse(String raw) {
			if (raw == null || raw.isBlank())
				return null;

			try {
				return valueOf(raw.trim().toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException ignored) {
				return null;
			}
		}
	}

	static final Material DEFAULT_START_BLOCK = Material.DIAMOND_BLOCK;
	static final Material DEFAULT_FINISH_BLOCK = Material.EMERALD_BLOCK;
	static final String DEFAULT_LOCALE = "en";

	public double blockOffsetY() {
		return blockDepth + 0.5;
	}

	public static PluginConfig defaults() {
		return new PluginConfig(
			LocaleMode.AUTO,
			DEFAULT_LOCALE,
			Set.of(DEFAULT_START_BLOCK),
			Set.of(DEFAULT_FINISH_BLOCK),
			1,
			true,
			true,
			2,
			32,
			"minecraft",
			true,
			0.25f,
			8L,
			true,
			TimeFormat.FULL,
			ActionBarColor.GREEN
		);
	}

	public static PluginConfig load(FileConfiguration config, Logger logger) {
		LocaleMode localeMode;
		String defaultLocale;

		if (config.isConfigurationSection("locale")) {
			localeMode = parseLocaleMode(config.getString("locale.mode", "auto"), logger);
			defaultLocale = normalizeLocale(config.getString("locale.default", DEFAULT_LOCALE));
		} else if (config.isString("locale")) {
			localeMode = LocaleMode.FIXED;
			defaultLocale = normalizeLocale(config.getString("locale", DEFAULT_LOCALE));
		} else {
			localeMode = LocaleMode.AUTO;
			defaultLocale = DEFAULT_LOCALE;
		}

		Set<Material> startBlocks = parseBlocks(config, "blocks.start", DEFAULT_START_BLOCK, logger);
		Set<Material> finishBlocks = parseBlocks(config, "blocks.finish", DEFAULT_FINISH_BLOCK, logger);

		Set<Material> overlap = new LinkedHashSet<>(startBlocks);
		overlap.retainAll(finishBlocks);
		if (!overlap.isEmpty()) {
			finishBlocks.removeAll(overlap);
			if (finishBlocks.isEmpty()) {
				warn(logger, "blocks.start and blocks.finish overlap completely on " + overlap + ". Falling back to default blocks.");
				startBlocks = new LinkedHashSet<>(List.of(DEFAULT_START_BLOCK));
				finishBlocks = new LinkedHashSet<>(List.of(DEFAULT_FINISH_BLOCK));
			} else {
				warn(logger, "blocks.start and blocks.finish overlap on " + overlap + ". Removing overlaps from finish blocks.");
			}
		}

		int rawDepth = config.getInt("blocks.depth", 1);
		if (rawDepth < 0) {
			warn(logger, "blocks.depth cannot be negative (" + rawDepth + "). Clamping to 0.");
			rawDepth = 0;
		}

		boolean recipeEnabled = config.getBoolean("recipe.enabled", true);
		boolean destroyOnBreak = config.getBoolean("destroy-on-break", true);
		int updateFrequency = Math.max(1, config.getInt("update-frequency-ticks", 2));
		int messageRadius = Math.max(0, config.getInt("message-distance", 32));
		String rpManager = config.getString("resource-pack-manager", "minecraft");
		if (rpManager == null || rpManager.isBlank())
			rpManager = "minecraft";

		boolean tickEnabled = config.getBoolean("sound.tick-enabled", true);
		double rawVolume = config.getDouble("sound.tick-volume", 0.25);
		if (!Double.isFinite(rawVolume)) {
			warn(logger, "Invalid sound.tick-volume '" + rawVolume + "'. Falling back to 0.25.");
			rawVolume = 0.25;
		}
		float tickVolume = (float) Math.max(0.0, Math.min(1.0, rawVolume));
		long tickInterval = Math.max(1L, config.getLong("sound.tick-interval-ticks", 8L));

		boolean actionBarEnabled = config.getBoolean("actionbar.enabled", true);
		String rawFormat = config.getString("actionbar.format", "FULL");
		TimeFormat format = TimeFormat.parse(rawFormat);
		if (format == null) {
			warn(logger, "Unknown actionbar.format '" + rawFormat + "'. Falling back to FULL.");
			format = TimeFormat.FULL;
		}

		String rawColor = config.getString("actionbar.color", "GREEN");
		ActionBarColor color = ActionBarColor.parse(rawColor);
		if (color == null) {
			warn(logger, "Unknown actionbar.color '" + rawColor + "'. Falling back to GREEN.");
			color = ActionBarColor.GREEN;
		}

		return new PluginConfig(
			localeMode,
			defaultLocale,
			Collections.unmodifiableSet(startBlocks),
			Collections.unmodifiableSet(finishBlocks),
			rawDepth,
			recipeEnabled,
			destroyOnBreak,
			updateFrequency,
			messageRadius,
			rpManager,
			tickEnabled,
			tickVolume,
			tickInterval,
			actionBarEnabled,
			format,
			color
		);
	}

	private static LocaleMode parseLocaleMode(String raw, Logger logger) {
		if (raw == null || raw.isBlank())
			return LocaleMode.AUTO;

		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		if ("auto".equals(normalized))
			return LocaleMode.AUTO;
		if ("fixed".equals(normalized))
			return LocaleMode.FIXED;

		warn(logger, "Unknown locale.mode '" + raw + "'. Falling back to 'auto'.");

		return LocaleMode.AUTO;
	}

	private static String normalizeLocale(String raw) {
		if (raw == null || raw.isBlank())
			return DEFAULT_LOCALE;

		return raw.trim().toLowerCase(Locale.ROOT);
	}

	private static Set<Material> parseBlocks(FileConfiguration config, String path, Material fallback, Logger logger) {
		Set<Material> result = new LinkedHashSet<>();

		if (config.isList(path)) {
			for (String entry : config.getStringList(path))
				addValidBlock(entry, path, result, logger);
		} else if (config.isString(path)) {
			addValidBlock(config.getString(path), path, result, logger);
		}

		if (result.isEmpty())
			result.add(fallback);

		return result;
	}

	@SuppressWarnings("deprecation")
	private static void addValidBlock(String raw, String path, Set<Material> target, Logger logger) {
		if (raw == null || raw.isBlank())
			return;

		Material matched = Material.matchMaterial(raw.trim());
		if (matched == null || matched.isLegacy() || !matched.isBlock() || matched.isAir()) {
			warn(logger, "Invalid block '" + raw + "' for '" + path + "'. Ignoring entry.");
			return;
		}

		target.add(matched);
	}

	private static void warn(Logger logger, String message) {
		if (logger != null)
			logger.warning(message);
	}
}
