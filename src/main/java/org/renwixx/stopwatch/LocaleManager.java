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
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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
			loadLocale(code, new File(plugin.getDataFolder(), "lang/" + code + ".yml"), true);

		File langDir = new File(plugin.getDataFolder(), "lang");
		File[] files = langDir.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
		if (files != null) {
			for (File file : files) {
				if (!file.isFile())
					continue;
				String fileName = file.getName();
				String code = fileName.substring(0, fileName.length() - 4).toLowerCase(Locale.ROOT);
				if (!code.isEmpty() && !locales.containsKey(code))
					loadLocale(code, file, false);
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

	private void loadLocale(String localeCode, File langFile, boolean builtIn) {
		String resourcePath = "lang/" + localeCode + ".yml";

		if (builtIn && !langFile.exists() && hasResource(resourcePath))
			plugin.saveResource(resourcePath, false);

		FileConfiguration config = langFile.exists() && langFile.isFile()
			? YamlConfiguration.loadConfiguration(langFile)
			: new YamlConfiguration();

		if (builtIn)
			applyDefaults(config, resourcePath);

		locales.put(localeCode, config);
	}

	private void applyDefaults(FileConfiguration config, String resourcePath) {
		try (InputStream stream = plugin.getResource(resourcePath)) {
			if (stream == null)
				return;

			try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				config.setDefaults(YamlConfiguration.loadConfiguration(reader));
			}
		} catch (IOException e) {
			plugin.getLogger().warning("Failed to load default locale resource: " + e.getMessage());
		}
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

		Map<String, Component> valid = new HashMap<>();
		for (Map.Entry<String, Component> entry : placeholders.entrySet()) {
			String key = entry.getKey();
			if (key != null && !key.isEmpty() && entry.getValue() != null)
				valid.put(key, entry.getValue());
		}
		if (valid.isEmpty())
			return base;

		// Single-pass replacement prevents substituted player names from triggering other placeholders.
		String pattern = valid.keySet().stream()
			.sorted(Comparator.comparingInt(String::length).reversed())
			.map(Pattern::quote)
			.collect(Collectors.joining("|"));

		TextReplacementConfig replacement = TextReplacementConfig.builder()
			.match(Pattern.compile(pattern))
			.replacement((match, builder) -> valid.get(match.group()))
			.build();

		return base.replaceText(replacement);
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
