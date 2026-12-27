package org.renwixx.stopwatch;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Locale;
import java.util.logging.Logger;

public record PluginConfig(
	LocaleMode localeMode,
	String defaultLocale,
	Material startBlock,
	Material finishBlock,
	int blockDepth,
	int updateFrequency,
	int messageRadius,
	String rpManager
) {

	public enum LocaleMode {
		AUTO,
		FIXED
	}

	static final Material DEFAULT_START_BLOCK = Material.DIAMOND_BLOCK;
	static final Material DEFAULT_FINISH_BLOCK = Material.EMERALD_BLOCK;
	static final String DEFAULT_LOCALE = "en";

	public double blockOffsetY() {
		return blockDepth + 0.5;
	}

	public static PluginConfig load(FileConfiguration config, Logger logger) {
		LocaleMode localeMode;
		String defaultLocale;

		if (config.isConfigurationSection("locale")) {
			localeMode = parseLocaleMode(config.getString("locale.mode", "auto"), logger);
			defaultLocale = normalizeLocale(config.getString("locale.default", DEFAULT_LOCALE));
		} else if (config.isString("locale")) {
			// Legacy flat 'locale: ru' config format from v1.1.
			localeMode = LocaleMode.FIXED;
			defaultLocale = normalizeLocale(config.getString("locale", DEFAULT_LOCALE));
		} else {
			localeMode = LocaleMode.AUTO;
			defaultLocale = DEFAULT_LOCALE;
		}

		Material startBlock = parseBlock(config.getString("blocks.start"), DEFAULT_START_BLOCK, "blocks.start", logger);
		Material finishBlock = parseBlock(config.getString("blocks.finish"), DEFAULT_FINISH_BLOCK, "blocks.finish", logger);
		if (startBlock == finishBlock) {
			warn(logger, "blocks.start and blocks.finish cannot be the same (" + startBlock.name() + "). Falling back to defaults.");
			startBlock = DEFAULT_START_BLOCK;
			finishBlock = DEFAULT_FINISH_BLOCK;
		}

		int rawDepth = config.getInt("blocks.depth", 1);
		if (rawDepth < 0) {
			warn(logger, "blocks.depth cannot be negative (" + rawDepth + "). Clamping to 0.");
			rawDepth = 0;
		}

		int updateFrequency = Math.max(1, config.getInt("update-frequency-ticks", 2));
		int messageRadius = Math.max(0, config.getInt("message-distance", 32));
		String rpManager = config.getString("resource-pack-manager", "minecraft");
		if (rpManager == null || rpManager.isBlank())
			rpManager = "minecraft";

		return new PluginConfig(
			localeMode,
			defaultLocale,
			startBlock,
			finishBlock,
			rawDepth,
			updateFrequency,
			messageRadius,
			rpManager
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

	private static Material parseBlock(String raw, Material fallback, String path, Logger logger) {
		if (raw == null || raw.isBlank())
			return fallback;

		Material matched = Material.matchMaterial(raw.trim());
		if (matched == null || !matched.isBlock() || matched.isAir()) {
			warn(logger, "Invalid block '" + raw + "' for '" + path + "'. Falling back to " + fallback.name() + ".");
			return fallback;
		}

		return matched;
	}

	private static void warn(Logger logger, String message) {
		if (logger != null)
			logger.warning(message);
	}
}
