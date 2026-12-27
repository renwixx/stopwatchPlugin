package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LocaleManagerTest {

	@Mock
	private JavaPlugin plugin;

	@Mock
	private Logger logger;

	@TempDir
	private Path tempDir;

	@Test
	void loadMessages_existingLangFile_loadsValuesWithoutSavingResource() throws IOException {
		// Given
		writeLangFile("ru", "command:\n  reload: \"&2Перезагружено\"\n");
		stubLocaleConfig("ru");

		// When
		LocaleManager localeManager = new LocaleManager(plugin);
		String actualMessage = localeManager.getString("command.reload");

		// Then
		String expectedMessage = "§2Перезагружено";
		assertThat(actualMessage).isEqualTo(expectedMessage);
		verify(plugin, never()).saveResource(anyString(), anyBoolean());
	}

	@Test
	void loadMessages_missingBuiltInLangFile_logsWarningSavesResourceAndReadsUtf8Defaults() {
		// Given
		stubLocaleConfig("ru");
		when(plugin.getLogger()).thenReturn(logger);
		when(plugin.getResource("lang/ru.yml"))
			.thenAnswer(inv -> streamOf("command:\n  reload: \"§2Перезагружено!\"\n"));

		// When
		LocaleManager localeManager = new LocaleManager(plugin);
		String actualMessage = localeManager.getString("command.reload");

		// Then
		verify(logger).warning("Language file 'lang/ru.yml' not found. Creating from defaults...");
		verify(plugin).saveResource("lang/ru.yml", false);
		assertThat(actualMessage).isEqualTo("§2Перезагружено!");
	}

	@Test
	void loadMessages_unknownLocaleNotOnDiskAndNotInJar_fallsBackToEnglishWithoutCrashing() {
		// Given
		stubLocaleConfig("de");
		when(plugin.getLogger()).thenReturn(logger);
		when(plugin.getResource("lang/de.yml")).thenReturn(null);
		when(plugin.getResource("lang/en.yml"))
			.thenAnswer(inv -> streamOf("command:\n  reload: \"&2Reloaded!\"\n"));

		// When
		LocaleManager localeManager = new LocaleManager(plugin);
		String actualMessage = localeManager.getString("command.reload");

		// Then
		verify(logger).warning("Unknown locale 'de'. Falling back to 'en'.");
		verify(plugin).saveResource("lang/en.yml", false);
		verify(plugin, never()).saveResource("lang/de.yml", false);
		assertThat(actualMessage).isEqualTo("§2Reloaded!");
	}

	@Test
	void loadMessages_customLocaleOnDiskMissingKey_fallsBackToEnglishDefaults() throws IOException {
		// Given
		writeLangFile("de", "command:\n  reload: \"&2Neu geladen\"\n");
		stubLocaleConfig("de");
		when(plugin.getResource("lang/de.yml")).thenReturn(null);
		when(plugin.getResource("lang/en.yml"))
			.thenAnswer(inv -> streamOf("command:\n  usage: \"&cUsage: /stopwatch reload\"\n"));
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		String actualReload = localeManager.getString("command.reload");
		String actualUsage = localeManager.getString("command.usage");

		// Then
		assertThat(actualReload).isEqualTo("§2Neu geladen");
		assertThat(actualUsage).isEqualTo("§cUsage: /stopwatch reload");
	}

	@Test
	void getString_keyMissingInDiskFile_fallsBackToLocaleDefaultResource() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"Custom reload\"\n");
		stubLocaleConfig("en");
		when(plugin.getResource("lang/en.yml"))
			.thenAnswer(inv -> streamOf("command:\n  usage: \"&cUsage: /stopwatch reload\"\n"));
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		String actualUsage = localeManager.getString("command.usage");

		// Then
		String expectedUsage = "§cUsage: /stopwatch reload";
		assertThat(actualUsage).isEqualTo(expectedUsage);
	}

	@Test
	void getString_existingKeyWithAmpersandCodes_translatesToSectionColorCodes() throws IOException {
		// Given
		writeLangFile("en", "lore:\n  name: \"&bStopwatch &2Active\"\n");
		stubLocaleConfig("en");
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		String actualMessage = localeManager.getString("lore.name");

		// Then
		String expectedMessage = "§bStopwatch §2Active";
		assertThat(actualMessage).isEqualTo(expectedMessage);
	}

	@Test
	void getString_missingKey_returnsRedMissingTranslationMessage() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"ok\"\n");
		stubLocaleConfig("en");
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		String actualMessage = localeManager.getString("stopwatch.unknown");

		// Then
		String expectedMessage = "§cMissing translation for key: stopwatch.unknown";
		assertThat(actualMessage).isEqualTo(expectedMessage);
	}

	@Test
	void getString_singlePlaceholder_replacesPlaceholder() throws IOException {
		// Given
		writeLangFile("en", "stopwatch:\n  start: \"%player_name%&2 started the stopwatch.\"\n");
		stubLocaleConfig("en");
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		String actualMessage = localeManager.getString("stopwatch.start", "%player_name%", "Steve");

		// Then
		String expectedMessage = "Steve§2 started the stopwatch.";
		assertThat(actualMessage).isEqualTo(expectedMessage);
	}

	@Test
	void getString_multiplePlaceholders_replacesAllPlaceholders() throws IOException {
		// Given
		writeLangFile("en", "stopwatch:\n  stop: \"%player_name% stopped at %time% (%ticks% ticks)\"\n");
		stubLocaleConfig("en");
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		String actualMessage = localeManager.getString(
			"stopwatch.stop",
			"%player_name%", "Alex",
			"%time%", "00:00:01.000",
			"%ticks%", "20"
		);

		// Then
		String expectedMessage = "Alex stopped at 00:00:01.000 (20 ticks)";
		assertThat(actualMessage).isEqualTo(expectedMessage);
	}

	@Test
	void getString_oddPlaceholderCount_returnsMessageWithoutReplacement() throws IOException {
		// Given
		writeLangFile("en", "stopwatch:\n  start: \"%player_name% started\"\n");
		stubLocaleConfig("en");
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		String actualMessage = localeManager.getString("stopwatch.start", "%player_name%");

		// Then
		String expectedMessage = "%player_name% started";
		assertThat(actualMessage).isEqualTo(expectedMessage);
	}

	@Test
	void getString_nullPlaceholderValue_skipsReplacementWithoutThrowing() throws IOException {
		// Given
		writeLangFile("en", "stopwatch:\n  start: \"%player_name% started\"\n");
		stubLocaleConfig("en");
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		String actualMessage = localeManager.getString("stopwatch.start", "%player_name%", null);

		// Then
		assertThat(actualMessage).isEqualTo("%player_name% started");
	}

	@Test
	void getComponent_withPlaceholders_deserializesLegacyColorsAndSubstitutions() throws IOException {
		// Given
		writeLangFile("en", "stopwatch:\n  start: \"%player_name%&2 started\"\n");
		stubLocaleConfig("en");
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		Component actualComponent = localeManager.getComponent("stopwatch.start", "%player_name%", "Steve");

		// Then
		String actualSerialized = LegacyComponentSerializer.legacySection().serialize(actualComponent);
		assertThat(actualSerialized).isEqualTo("Steve§2 started");
	}

	@Test
	void loadMessages_localeChangedInConfig_loadsNewLocaleFile() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"Reloaded\"\n");
		writeLangFile("ru", "command:\n  reload: \"Перезагружено\"\n");
		YamlConfiguration config = new YamlConfiguration();
		config.set("locale", "en");
		when(plugin.getConfig()).thenReturn(config);
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin);

		// When
		config.set("locale", "ru");
		localeManager.loadMessages();
		String actualMessage = localeManager.getString("command.reload");

		// Then
		String expectedMessage = "Перезагружено";
		assertThat(actualMessage).isEqualTo(expectedMessage);
	}

	private void stubLocaleConfig(String locale) {
		YamlConfiguration config = new YamlConfiguration();
		config.set("locale", locale);
		when(plugin.getConfig()).thenReturn(config);
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
	}

	private void writeLangFile(String locale, String content) throws IOException {
		Path langDir = tempDir.resolve("lang");
		Files.createDirectories(langDir);
		Files.writeString(langDir.resolve(locale + ".yml"), content, StandardCharsets.UTF_8);
	}

	private ByteArrayInputStream streamOf(String yaml) {
		return new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8));
	}
}
