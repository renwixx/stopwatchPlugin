package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class LocaleManager {

	private static final String FALLBACK_LOCALE = "en";
	private static final List<String> BUILT_IN_LOCALES = List.of("en", "ru", "uk");
	private static final String COLOR_CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx";

	private final JavaPlugin plugin;
	private final Map<String, FileConfiguration> locales = new HashMap<>();
	private PluginConfig.LocaleMode mode = PluginConfig.LocaleMode.AUTO;
	private String defaultLocale = FALLBACK_LOCALE;

	public LocaleManager(JavaPlugin plugin, PluginConfig config) {
		this.plugin = plugin;
		reload(config);
	}

	public void reload(PluginConfig config) {
		locales.clear();
		this.mode = config.localeMode();
		this.defaultLocale = config.defaultLocale();

		for (String code : BUILT_IN_LOCALES)
			loadLocale(code);

		File langDir = new File(plugin.getDataFolder(), "lang");
		File[] files = langDir.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
		if (files != null) {
			for (File file : files) {
				String fileName = file.getName();
				String code = fileName.substring(0, fileName.length() - 4).toLowerCase(Locale.ROOT);
				if (!locales.containsKey(code))
					loadLocale(code);
			}
		}

		if (!locales.containsKey(defaultLocale)) {
			plugin.getLogger().warning("Unknown default locale '" + defaultLocale + "'. Falling back to '" + FALLBACK_LOCALE + "'.");
			this.defaultLocale = FALLBACK_LOCALE;
		}
	}

	public String resolveLocale(CommandSender receiver) {
		if (mode == PluginConfig.LocaleMode.FIXED || !(receiver instanceof Player player))
			return defaultLocale;

		Locale clientLocale = player.locale();
		if (clientLocale == null)
			return defaultLocale;

		String fullTag = clientLocale.toString().toLowerCase(Locale.ROOT);
		if (locales.containsKey(fullTag))
			return fullTag;

		String language = clientLocale.getLanguage().toLowerCase(Locale.ROOT);
		if (locales.containsKey(language))
			return language;

		return defaultLocale;
	}

	public String getString(String key) {
		return getStringForLocale(defaultLocale, key);
	}

	public String getString(CommandSender receiver, String key) {
		return getStringForLocale(resolveLocale(receiver), key);
	}

	public Component getComponent(String key) {
		return LegacyComponentSerializer.legacySection().deserialize(getString(key));
	}

	public Component getComponent(String key, Map<String, Component> placeholders) {
		return applyPlaceholders(getComponent(key), placeholders);
	}

	public Component getComponent(CommandSender receiver, String key) {
		return LegacyComponentSerializer.legacySection().deserialize(getString(receiver, key));
	}

	public Component getComponent(CommandSender receiver, String key, Map<String, Component> placeholders) {
		return applyPlaceholders(getComponent(receiver, key), placeholders);
	}

	private String getStringForLocale(String localeCode, String key) {
		String raw = lookup(localeCode, key);
		if (raw == null && !localeCode.equals(defaultLocale))
			raw = lookup(defaultLocale, key);
		if (raw == null && !FALLBACK_LOCALE.equals(defaultLocale) && !FALLBACK_LOCALE.equals(localeCode))
			raw = lookup(FALLBACK_LOCALE, key);
		if (raw == null)
			return "§cMissing translation for key: " + key;

		return translateColorCodes(raw);
	}

	private String lookup(String localeCode, String key) {
		FileConfiguration config = locales.get(localeCode);
		if (config == null)
			return null;

		return config.getString(key);
	}

	private void loadLocale(String localeCode) {
		String resourcePath = "lang/" + localeCode + ".yml";
		File langFile = new File(plugin.getDataFolder(), resourcePath);

		if (!langFile.exists() && hasResource(resourcePath))
			plugin.saveResource(resourcePath, false);

		FileConfiguration config = langFile.exists()
			? YamlConfiguration.loadConfiguration(langFile)
			: new YamlConfiguration();

		applyDefaults(config, resourcePath);
		locales.put(localeCode, config);
	}

	private void applyDefaults(FileConfiguration config, String resourcePath) {
		String fallbackPath = "lang/" + FALLBACK_LOCALE + ".yml";
		try (InputStream stream = openResourceOrFallback(resourcePath, fallbackPath)) {
			if (stream == null)
				return;

			try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				config.setDefaults(YamlConfiguration.loadConfiguration(reader));
			}
		} catch (IOException e) {
			plugin.getLogger().warning("Failed to load default locale resource: " + e.getMessage());
		}
	}

	private InputStream openResourceOrFallback(String primaryPath, String fallbackPath) {
		InputStream stream = plugin.getResource(primaryPath);
		if (stream != null || primaryPath.equals(fallbackPath))
			return stream;

		return plugin.getResource(fallbackPath);
	}

	private boolean hasResource(String resourcePath) {
		try (InputStream stream = plugin.getResource(resourcePath)) {
			return stream != null;
		} catch (IOException ignored) {
			return false;
		}
	}

	private static Component applyPlaceholders(Component base, Map<String, Component> placeholders) {
		if (placeholders == null || placeholders.isEmpty())
			return base;

		Component result = base;
		for (Map.Entry<String, Component> entry : placeholders.entrySet()) {
			if (entry.getKey() == null || entry.getValue() == null)
				continue;

			TextReplacementConfig replacement = TextReplacementConfig.builder()
				.matchLiteral(entry.getKey())
				.replacement(entry.getValue())
				.build();
			result = result.replaceText(replacement);
		}

		return result;
	}

	private static String translateColorCodes(String text) {
		char[] chars = text.toCharArray();
		for (int i = 0; i < chars.length - 1; i++) {
			if (chars[i] == '&' && COLOR_CODES.indexOf(chars[i + 1]) > -1) {
				chars[i] = '§';
				chars[i + 1] = Character.toLowerCase(chars[i + 1]);
			}
		}

		return new String(chars);
	}
}
