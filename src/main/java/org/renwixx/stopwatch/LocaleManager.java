package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

public class LocaleManager {

	private static final String DEFAULT_LOCALE = "en";
	private static final String COLOR_CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx";

	private final JavaPlugin plugin;
	private FileConfiguration messagesConfig;

	public LocaleManager(JavaPlugin plugin) {
		this.plugin = plugin;
		loadMessages();
	}

	public void loadMessages() {
		String locale = plugin.getConfig().getString("locale", DEFAULT_LOCALE);
		if (locale == null || locale.isBlank())
			locale = DEFAULT_LOCALE;

		String resourcePath = "lang/" + locale + ".yml";
		File langFile = new File(plugin.getDataFolder(), resourcePath);

		if (!langFile.exists()) {
			if (hasResource(resourcePath)) {
				plugin.getLogger().warning("Language file '" + resourcePath + "' not found. Creating from defaults...");
				plugin.saveResource(resourcePath, false);
			} else {
				plugin.getLogger().warning("Unknown locale '" + locale + "'. Falling back to '" + DEFAULT_LOCALE + "'.");
				resourcePath = "lang/" + DEFAULT_LOCALE + ".yml";
				langFile = new File(plugin.getDataFolder(), resourcePath);
				if (!langFile.exists() && hasResource(resourcePath))
					plugin.saveResource(resourcePath, false);
			}
		}

		messagesConfig = YamlConfiguration.loadConfiguration(langFile);
		applyDefaults(resourcePath);
	}

	public String getString(String key) {
		String message = messagesConfig.getString(key);
		if (message == null)
			return "§cMissing translation for key: " + key;

		return translateColorCodes(message);
	}

	public String getString(String key, String... placeholders) {
		String message = getString(key);
		if (placeholders.length % 2 != 0)
			return message;

		for (int i = 0; i < placeholders.length; i += 2) {
			if (placeholders[i] != null && placeholders[i + 1] != null)
				message = message.replace(placeholders[i], placeholders[i + 1]);
		}

		return message;
	}

	public Component getComponent(String key, String... placeholders) {
		String text = placeholders.length == 0 ? getString(key) : getString(key, placeholders);

		return LegacyComponentSerializer.legacySection().deserialize(text);
	}

	private void applyDefaults(String resourcePath) {
		String defaultPath = "lang/" + DEFAULT_LOCALE + ".yml";
		try (InputStream stream = openResourceOrFallback(resourcePath, defaultPath)) {
			if (stream == null)
				return;

			try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				messagesConfig.setDefaults(YamlConfiguration.loadConfiguration(reader));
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
