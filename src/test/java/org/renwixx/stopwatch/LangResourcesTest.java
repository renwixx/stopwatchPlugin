package org.renwixx.stopwatch;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class LangResourcesTest {

	private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("%[a-z0-9_]+%");
	private static final List<String> BUILT_IN_LOCALES = List.of("en", "ru", "uk");

	@Mock
	private Logger logger;

	@Test
	void builtInLocaleFiles_haveIdenticalKeysNonBlankValuesAndMatchingPlaceholders() throws IOException {
		YamlConfiguration english = loadYamlResource("lang/en.yml");
		Set<String> expectedKeys = leafKeys(english);
		assertThat(expectedKeys).isNotEmpty();

		for (String code : BUILT_IN_LOCALES) {
			YamlConfiguration locale = loadYamlResource("lang/" + code + ".yml");
			Set<String> actualKeys = leafKeys(locale);

			assertThat(actualKeys)
				.as("keys in lang/%s.yml", code)
				.containsExactlyInAnyOrderElementsOf(expectedKeys);

			for (String key : expectedKeys) {
				String value = locale.getString(key);
				assertThat(value)
					.as("value for '%s' in lang/%s.yml", key, code)
					.isNotNull()
					.isNotBlank();

				Set<String> expectedPlaceholders = extractPlaceholders(english.getString(key));
				Set<String> actualPlaceholders = extractPlaceholders(value);
				assertThat(actualPlaceholders)
					.as("placeholders for '%s' in lang/%s.yml", key, code)
					.containsExactlyInAnyOrderElementsOf(expectedPlaceholders);
			}
		}
	}

	@Test
	void defaultConfigResource_loadsCleanlyAndMatchesPluginConfigDefaults() throws IOException {
		YamlConfiguration defaultConfig = loadYamlResource("config.yml");

		PluginConfig actual = PluginConfig.load(defaultConfig, logger);

		assertThat(actual).isEqualTo(PluginConfig.defaults());
		verifyNoInteractions(logger);
	}

	@Test
	void pluginYml_declaresExpectedMainCommandAndPermissions() throws IOException {
		YamlConfiguration pluginYml = loadYamlResource("plugin.yml");

		assertThat(pluginYml.getString("main")).isEqualTo("org.renwixx.stopwatch.StopwatchPlugin");
		assertThat(pluginYml.isConfigurationSection("commands.stopwatch")).isTrue();
		assertThat(pluginYml.isConfigurationSection("permissions.stopwatch.use")).isTrue();
		assertThat(pluginYml.isConfigurationSection("permissions.stopwatch.craft")).isTrue();
		assertThat(pluginYml.isConfigurationSection("permissions.stopwatch.admin")).isTrue();
	}

	@Test
	void builtInEnglishLocale_containsAllKeysReferencedByPluginCode() throws IOException {
		YamlConfiguration english = loadYamlResource("lang/en.yml");
		List<String> requiredKeys = List.of(
			"command.reload",
			"command.no-permission",
			"command.usage",
			"command.player-only",
			"command.player-not-found",
			"command.player-dead",
			"command.give-self",
			"command.give-other",
			"command.received",
			"lore.name",
			"lore.text-1",
			"lore.text-1-direct",
			"lore.text-2",
			"lore.text-3",
			"lore.text-4",
			"stopwatch.start",
			"stopwatch.stop",
			"stopwatch.broke",
			"stopwatch.cancelled",
			"menu.title",
			"menu.enabled",
			"menu.disabled",
			"menu.info.start-title",
			"menu.info.finish-title",
			"menu.info.depth",
			"menu.info.depth-direct",
			"menu.info.break-destroy",
			"menu.info.break-reset",
			"menu.sound.title",
			"menu.sound.status",
			"menu.sound.volume",
			"menu.sound.hint-toggle",
			"menu.sound.hint-volume",
			"menu.actionbar.title",
			"menu.actionbar.status",
			"menu.actionbar.hint",
			"menu.format.title",
			"menu.format.current",
			"menu.format.preview",
			"menu.format.hint",
			"menu.color.title",
			"menu.color.current",
			"menu.color.hint"
		);

		assertThat(leafKeys(english)).containsExactlyInAnyOrderElementsOf(requiredKeys);
	}

	private YamlConfiguration loadYamlResource(String path) throws IOException {
		try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
			assertThat(stream).as("resource %s", path).isNotNull();
			try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				return YamlConfiguration.loadConfiguration(reader);
			}
		}
	}

	private Set<String> leafKeys(YamlConfiguration yaml) {
		Set<String> keys = new HashSet<>();
		for (String key : yaml.getKeys(true)) {
			if (!yaml.isConfigurationSection(key))
				keys.add(key);
		}

		return keys;
	}

	private Set<String> extractPlaceholders(String text) {
		Set<String> placeholders = new HashSet<>();
		Matcher matcher = PLACEHOLDER_PATTERN.matcher(text);
		while (matcher.find())
			placeholders.add(matcher.group());

		return placeholders;
	}
}
