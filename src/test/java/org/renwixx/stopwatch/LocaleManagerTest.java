package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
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
	void reload_autoMode_resolvesPlayerClientLanguageAndFallsBackToDefault() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"&2Reloaded!\"\n");
		writeLangFile("ru", "command:\n  reload: \"&2Перезагружено!\"\n");
		writeLangFile("uk", "command:\n  reload: \"&2Перезавантажено!\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "en"));

		Player ruPlayer = mockPlayerWithLocale(new Locale("ru", "RU"));
		Player ukPlayer = mockPlayerWithLocale(new Locale("uk", "UA"));
		Player frPlayer = mockPlayerWithLocale(Locale.FRANCE);

		// When
		String actualRu = localeManager.getString(ruPlayer, "command.reload");
		String actualUk = localeManager.getString(ukPlayer, "command.reload");
		String actualFr = localeManager.getString(frPlayer, "command.reload");

		// Then
		assertThat(actualRu).isEqualTo("§2Перезагружено!");
		assertThat(actualUk).isEqualTo("§2Перезавантажено!");
		assertThat(actualFr).isEqualTo("§2Reloaded!");
	}

	@Test
	void reload_fixedMode_ignoresPlayerClientLocaleAndUsesConfiguredDefault() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"Reloaded\"\n");
		writeLangFile("ru", "command:\n  reload: \"Перезагружено\"\n");
		writeLangFile("uk", "command:\n  reload: \"Перезавантажено\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "ru"));
		Player enPlayer = mock(Player.class);

		// When
		String actual = localeManager.getString(enPlayer, "command.reload");

		// Then
		assertThat(actual).isEqualTo("Перезагружено");
	}

	@Test
	void resolveLocale_nonPlayerCommandSender_usesDefaultLocale() throws IOException {
		// Given
		writeBuiltInLangs("command:\n  reload: \"ok\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "uk"));
		CommandSender console = mock(CommandSender.class);

		// When
		String actual = localeManager.resolveLocale(console);

		// Then
		assertThat(actual).isEqualTo("uk");
	}

	@Test
	void resolveLocale_playerWithNullClientLocale_fallsBackToDefaultLocale() throws IOException {
		// Given
		writeBuiltInLangs("command:\n  reload: \"ok\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "ru"));
		Player player = mockPlayerWithLocale(null);

		// When
		String actual = localeManager.resolveLocale(player);

		// Then
		assertThat(actual).isEqualTo("ru");
	}

	@Test
	void reload_customLocaleFileOnDisk_autoDiscoversAndMatchesFullRegionalTag() throws IOException {
		// Given
		writeBuiltInLangs("command:\n  reload: \"BuiltIn\"\n");
		writeLangFile("pt_br", "command:\n  reload: \"Recarregado!\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "en"));
		Player brPlayer = mockPlayerWithLocale(new Locale("pt", "BR"));

		// When
		String actual = localeManager.getString(brPlayer, "command.reload");

		// Then
		assertThat(actual).isEqualTo("Recarregado!");
	}

	@Test
	void reload_mixedCaseCustomLocaleAndInvalidEntries_loadsFileAndIgnoresDirectoriesAndEmptyNames() throws IOException {
		// Given
		writeBuiltInLangs("command:\n  reload: \"BuiltIn\"\n");
		Path langDir = tempDir.resolve("lang");
		Files.writeString(langDir.resolve("pt_BR.yml"), "command:\n  reload: \"Recarregado!\"\n", StandardCharsets.UTF_8);
		Files.writeString(langDir.resolve(".yml"), "command:\n  reload: \"Ignored\"\n", StandardCharsets.UTF_8);
		Files.createDirectories(langDir.resolve("folder.yml"));
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "en"));
		Player brPlayer = mockPlayerWithLocale(new Locale("pt", "BR"));

		// When
		String actual = localeManager.getString(brPlayer, "command.reload");

		// Then
		assertThat(actual).isEqualTo("Recarregado!");
	}

	@Test
	void getString_customLocaleMissingKeyWithNonEnglishDefaultAndJarEnglishResource_fallsBackToDefaultLocaleNotJarEnglish() throws IOException {
		// Given
		writeLangFile("en", "menu:\n  title: \"English Disk\"\n");
		writeLangFile("ru", "menu:\n  title: \"Русский заголовок\"\n");
		writeLangFile("uk", "menu:\n  title: \"Український\"\n");
		writeLangFile("de", "command:\n  reload: \"Neu geladen\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		when(plugin.getResource("lang/en.yml"))
			.thenAnswer(inv -> streamOf("menu:\n  title: \"English JAR\"\n"));
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "ru"));
		Player dePlayer = mockPlayerWithLocale(Locale.GERMANY);

		// When
		String actual = localeManager.getString(dePlayer, "menu.title");

		// Then
		assertThat(actual).isEqualTo("Русский заголовок");
	}

	@Test
	void reload_afterRemovingCustomLocale_clearsStaleLocales() throws IOException {
		// Given
		writeBuiltInLangs("command:\n  reload: \"Default\"\n");
		Path customFile = tempDir.resolve("lang").resolve("de.yml");
		writeLangFile("de", "command:\n  reload: \"Neu geladen\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "en"));
		Player dePlayer = mockPlayerWithLocale(Locale.GERMANY);
		assertThat(localeManager.getString(dePlayer, "command.reload")).isEqualTo("Neu geladen");

		// When
		Files.delete(customFile);
		localeManager.reload(configWith(PluginConfig.LocaleMode.AUTO, "en"));
		String actual = localeManager.getString(dePlayer, "command.reload");

		// Then
		assertThat(actual).isEqualTo("Default");
	}

	@Test
	void reload_unknownDefaultLocale_logsWarningAndFallsBackToEnglish() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"&2Reloaded!\"\n");
		writeLangFile("ru", "command:\n  reload: \"&2Перезагружено!\"\n");
		writeLangFile("uk", "command:\n  reload: \"&2Перезавантажено!\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		when(plugin.getLogger()).thenReturn(logger);

		// When
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "jp"));
		String actual = localeManager.getString("command.reload");

		// Then
		verify(logger).warning(contains("Unknown default locale 'jp'"));
		assertThat(actual).isEqualTo("§2Reloaded!");
	}

	@Test
	void reload_missingBuiltInFile_savesResourceAndReadsUtf8Defaults() {
		// Given
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		when(plugin.getResource(anyString())).thenReturn(null);
		when(plugin.getResource("lang/ru.yml"))
			.thenAnswer(inv -> streamOf("command:\n  reload: \"§2Перезагружено!\"\n"));

		// When
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "ru"));
		String actual = localeManager.getString("command.reload");

		// Then
		verify(plugin).saveResource("lang/ru.yml", false);
		assertThat(actual).isEqualTo("§2Перезагружено!");
	}

	@Test
	void reload_ioExceptionWhileReadingDefaultResource_logsWarningAndContinues() throws IOException {
		// Given
		writeBuiltInLangs("command:\n  reload: \"DiskValue\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		when(plugin.getLogger()).thenReturn(logger);
		InputStream failingStream = new InputStream() {
			private int closeCalls;

			@Override
			public int read() {
				return -1;
			}

			@Override
			public void close() throws IOException {
				closeCalls++;
				if (closeCalls >= 2)
					throw new IOException("broken stream");
			}
		};
		when(plugin.getResource("lang/en.yml")).thenReturn(failingStream);

		// When
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "en"));
		String actual = localeManager.getString("command.reload");

		// Then
		verify(logger).warning(contains("Failed to load default locale resource"));
		assertThat(actual).isEqualTo("DiskValue");
	}

	@Test
	void getString_keyMissingInPlayerLocale_fallsBackToConfiguredDefaultLocaleFirst() throws IOException {
		// Given
		writeLangFile("en", "command:\n  usage: \"English usage\"\n");
		writeLangFile("ru", "command:\n  reload: \"ok\"\n");
		writeLangFile("uk", "command:\n  usage: \"Ukrainian usage\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "uk"));
		Player ruPlayer = mockPlayerWithLocale(new Locale("ru", "RU"));

		// When
		String actual = localeManager.getString(ruPlayer, "command.usage");

		// Then
		assertThat(actual).isEqualTo("Ukrainian usage");
	}

	@Test
	void getString_keyMissingInPlayerAndDefaultLocale_fallsBackToEnglish() throws IOException {
		// Given
		writeLangFile("en", "command:\n  usage: \"&cUsage: /stopwatch reload\"\n");
		writeLangFile("ru", "command:\n  reload: \"ok\"\n");
		writeLangFile("uk", "command:\n  reload: \"ok\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "uk"));
		Player ruPlayer = mockPlayerWithLocale(new Locale("ru", "RU"));

		// When
		String actual = localeManager.getString(ruPlayer, "command.usage");

		// Then
		assertThat(actual).isEqualTo("§cUsage: /stopwatch reload");
	}

	@Test
	void getString_missingKeyEverywhere_returnsRedMissingTranslationMessage() throws IOException {
		// Given
		writeBuiltInLangs("command:\n  reload: \"ok\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "en"));

		// When
		String actual = localeManager.getString("stopwatch.unknown");

		// Then
		assertThat(actual).isEqualTo("§cMissing translation for key: stopwatch.unknown");
	}

	@Test
	void getString_colorCodeEdgeCases_translatesValidAndKeepsInvalidAmpersands() throws IOException {
		// Given
		writeBuiltInLangs("msg: \"&A&LHello &zWorld &X&F&0 trailing &\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "en"));

		// When
		String actual = localeManager.getString("msg");

		// Then
		assertThat(actual).isEqualTo("§a§lHello &zWorld §x§f§0 trailing &");
	}

	@Test
	void reload_builtInLangFileIsDirectory_fallsBackToJarDefaultsWithoutThrowing() throws IOException {
		// Given
		Files.createDirectories(tempDir.resolve("lang").resolve("en.yml"));
		writeLangFile("ru", "command:\n  reload: \"ru\"\n");
		writeLangFile("uk", "command:\n  reload: \"uk\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		when(plugin.getResource("lang/en.yml"))
			.thenAnswer(inv -> streamOf("command:\n  reload: \"FromJar\"\n"));
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "en"));

		// When
		String actual = localeManager.getString("command.reload");

		// Then
		assertThat(actual).isEqualTo("FromJar");
	}

	@Test
	void reload_hasResourceThrowsIoExceptionOnClose_skipsSaveResourceAndContinues() {
		// Given
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		when(plugin.getResource(anyString())).thenReturn(null);
		InputStream throwingOnClose = new InputStream() {
			@Override
			public int read() {
				return -1;
			}

			@Override
			public void close() throws IOException {
				throw new IOException("close failure");
			}
		};
		when(plugin.getResource("lang/en.yml")).thenReturn(throwingOnClose, (InputStream) null);

		// When
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "en"));

		// Then
		verify(plugin, never()).saveResource(anyString(), anyBoolean());
		assertThat(localeManager.getString("command.reload"))
			.isEqualTo("§cMissing translation for key: command.reload");
	}

	@Test
	void getString_englishClientMissingKeyWithNonEnglishDefault_checksDefaultThenReturnsMissing() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"en\"\n");
		writeLangFile("ru", "command:\n  reload: \"ru\"\n");
		writeLangFile("uk", "command:\n  reload: \"uk\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "ru"));
		Player enPlayer = mockPlayerWithLocale(Locale.ENGLISH);

		// When
		String actual = localeManager.getString(enPlayer, "command.absent");

		// Then
		assertThat(actual).isEqualTo("§cMissing translation for key: command.absent");
	}

	@Test
	void resolveLocale_bothRegionalAndLanguageFilesExist_prefersRegionalOverLanguage() throws IOException {
		// Given
		writeBuiltInLangs("command:\n  reload: \"BuiltIn\"\n");
		writeLangFile("pt", "command:\n  reload: \"PT Generic\"\n");
		writeLangFile("pt_br", "command:\n  reload: \"PT Brazil\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "en"));
		Player brPlayer = mockPlayerWithLocale(new Locale("pt", "BR"));
		Player ptPlayer = mockPlayerWithLocale(new Locale("pt", "PT"));

		// When
		String actualBr = localeManager.getString(brPlayer, "command.reload");
		String actualPt = localeManager.getString(ptPlayer, "command.reload");

		// Then
		assertThat(actualBr).isEqualTo("PT Brazil");
		assertThat(actualPt).isEqualTo("PT Generic");
	}

	@Test
	void reload_diskOverridesKeyWhileMissingKeyUsesJarDefault() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"Custom Disk\"\n");
		writeLangFile("ru", "command:\n  reload: \"ru\"\n");
		writeLangFile("uk", "command:\n  reload: \"uk\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		when(plugin.getResource("lang/en.yml"))
			.thenAnswer(inv -> streamOf("command:\n  reload: \"Jar Reload\"\n  usage: \"Jar Usage\"\n"));
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "en"));

		// When
		String actualOverridden = localeManager.getString("command.reload");
		String actualDefaulted = localeManager.getString("command.usage");

		// Then
		assertThat(actualOverridden).isEqualTo("Custom Disk");
		assertThat(actualDefaulted).isEqualTo("Jar Usage");
	}

	@Test
	void reload_nonYmlFilesIgnoredAndUppercaseYmlExtensionLoaded() throws IOException {
		// Given
		writeBuiltInLangs("command:\n  reload: \"Default\"\n");
		Path langDir = tempDir.resolve("lang");
		Files.writeString(langDir.resolve("notes.txt"), "command:\n  reload: \"Ignored\"\n", StandardCharsets.UTF_8);
		Files.writeString(langDir.resolve("DE.YML"), "command:\n  reload: \"Deutsch\"\n", StandardCharsets.UTF_8);
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "en"));
		Player dePlayer = mockPlayerWithLocale(Locale.GERMANY);

		// When
		String actual = localeManager.getString(dePlayer, "command.reload");

		// Then
		assertThat(actual).isEqualTo("Deutsch");
	}

	@Test
	void getComponent_defaultLocaleWithoutPlaceholders_returnsTranslatedComponent() throws IOException {
		// Given
		writeLangFile("en", "lore:\n  name: \"&bStopwatch\"\n");
		writeLangFile("ru", "lore:\n  name: \"&bСекундомер\"\n");
		writeLangFile("uk", "lore:\n  name: \"&bСекундомір\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "ru"));

		// When
		Component actual = localeManager.getComponent("lore.name");

		// Then
		assertThat(LegacyComponentSerializer.legacySection().serialize(actual)).isEqualTo("§bСекундомер");
	}

	@Test
	void getComponent_forReceiverWithoutPlaceholders_returnsLocalizedComponent() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"&2Reloaded\"\n");
		writeLangFile("ru", "command:\n  reload: \"&2Перезагружено\"\n");
		writeLangFile("uk", "command:\n  reload: \"&2Перезавантажено\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "en"));
		Player ruPlayer = mockPlayerWithLocale(new Locale("ru", "RU"));

		// When
		Component actual = localeManager.getComponent(ruPlayer, "command.reload");

		// Then
		assertThat(LegacyComponentSerializer.legacySection().serialize(actual)).isEqualTo("§2Перезагружено");
	}

	@Test
	void getComponent_forReceiverWithPlaceholders_replacesPlaceholdersInReceiverLocale() throws IOException {
		// Given
		writeLangFile("en", "stopwatch:\n  start: \"%player_name%&2 started\"\n");
		writeLangFile("ru", "stopwatch:\n  start: \"%player_name%&2 запустил\"\n");
		writeLangFile("uk", "stopwatch:\n  start: \"%player_name%&2 запустив\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "en"));
		Player ukPlayer = mockPlayerWithLocale(new Locale("uk", "UA"));

		// When
		Component actual = localeManager.getComponent(ukPlayer, "stopwatch.start", Map.of("%player_name%", Component.text("Steve")));

		// Then
		assertThat(LegacyComponentSerializer.legacySection().serialize(actual)).isEqualTo("Steve§2 запустив");
	}

	@Test
	void getComponent_componentPlaceholders_preservesTranslatableAndLegacyColors() throws IOException {
		// Given
		writeLangFile("en", "lore:\n  text-2: \"&b%start_block% &2&o- Start\"\n");
		writeLangFile("ru", "lore:\n  text-2: \"&b%start_block% &2&o- Старт\"\n");
		writeLangFile("uk", "lore:\n  text-2: \"&b%start_block% &2&o- Старт\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "ru"));

		// When
		Component actual = localeManager.getComponent(
			"lore.text-2",
			Map.of("%start_block%", Component.translatable("block.minecraft.gold_block"))
		);

		// Then
		assertThat(containsTranslationKey(actual, "block.minecraft.gold_block")).isTrue();
		assertThat(LegacyComponentSerializer.legacySection().serialize(actual)).contains("Старт");
	}

	@Test
	void getComponent_nullEmptyOrBlankKeyPlaceholders_ignoresInvalidEntriesAndReturnsBase() throws IOException {
		// Given
		writeBuiltInLangs("msg: \"&2Hello %name%\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "en"));
		Map<String, Component> withInvalidEntries = new HashMap<>();
		withInvalidEntries.put(null, Component.text("ignored"));
		withInvalidEntries.put("", Component.text("empty-key-ignored"));
		withInvalidEntries.put("%name%", null);

		// When
		Component actualNullMap = localeManager.getComponent("msg", null);
		Component actualEmptyMap = localeManager.getComponent("msg", Collections.emptyMap());
		Component actualInvalidEntries = localeManager.getComponent("msg", withInvalidEntries);

		// Then
		assertThat(LegacyComponentSerializer.legacySection().serialize(actualNullMap)).isEqualTo("§2Hello %name%");
		assertThat(LegacyComponentSerializer.legacySection().serialize(actualEmptyMap)).isEqualTo("§2Hello %name%");
		assertThat(LegacyComponentSerializer.legacySection().serialize(actualInvalidEntries)).isEqualTo("§2Hello %name%");
	}

	@Test
	void getComponent_placeholderValueContainsAnotherPlaceholder_doesNotDoubleSubstitute() throws IOException {
		// Given
		writeBuiltInLangs("stop: \"%player_name% stopped at %time%\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "en"));
		Map<String, Component> placeholders = Map.of(
			"%player_name%", Component.text("%time%"),
			"%time%", Component.text("00:01:00.000")
		);

		// When
		Component actual = localeManager.getComponent("stop", placeholders);

		// Then
		assertThat(LegacyComponentSerializer.legacySection().serialize(actual))
			.isEqualTo("%time% stopped at 00:01:00.000");
	}

	private PluginConfig configWith(PluginConfig.LocaleMode mode, String defaultLocale) {
		return new PluginConfig(
			mode,
			defaultLocale,
			Set.of(Material.DIAMOND_BLOCK),
			Set.of(Material.EMERALD_BLOCK),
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
			PluginConfig.TimeFormat.FULL,
			PluginConfig.ActionBarColor.GREEN
		);
	}

	private Player mockPlayerWithLocale(Locale locale) {
		Player player = mock(Player.class);
		when(player.locale()).thenReturn(locale);

		return player;
	}

	private void writeBuiltInLangs(String content) throws IOException {
		writeLangFile("en", content);
		writeLangFile("ru", content);
		writeLangFile("uk", content);
	}

	private void writeLangFile(String locale, String content) throws IOException {
		Path langDir = tempDir.resolve("lang");
		Files.createDirectories(langDir);
		Files.writeString(langDir.resolve(locale + ".yml"), content, StandardCharsets.UTF_8);
	}

	private ByteArrayInputStream streamOf(String yaml) {
		return new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8));
	}

	private boolean containsTranslationKey(Component component, String key) {
		if (component instanceof TranslatableComponent translatable && key.equals(translatable.key()))
			return true;

		for (Component child : component.children()) {
			if (containsTranslationKey(child, key))
				return true;
		}

		return false;
	}
}
