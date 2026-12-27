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
