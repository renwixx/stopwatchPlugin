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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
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
		writeLangFile("en", "command:\n  reload: \"Reloaded\"\n");
		writeLangFile("ru", "command:\n  reload: \"Перезагружено\"\n");
		writeLangFile("uk", "command:\n  reload: \"Перезавантажено\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "uk"));
		CommandSender console = mock(CommandSender.class);

		// When
		String actual = localeManager.getString(console, "command.reload");

		// Then
		assertThat(actual).isEqualTo("Перезавантажено");
	}

	@Test
	void reload_customLocaleFileOnDisk_autoDiscoversAndMatchesFullRegionalTag() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"Reloaded\"\n");
		writeLangFile("ru", "command:\n  reload: \"Перезагружено\"\n");
		writeLangFile("uk", "command:\n  reload: \"Перезавантажено\"\n");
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
	void getString_keyMissingInPlayerLocale_fallsBackToEnglishDefault() throws IOException {
		// Given
		writeLangFile("en", "command:\n  usage: \"&cUsage: /stopwatch reload\"\n");
		writeLangFile("ru", "command:\n  reload: \"ok\"\n");
		writeLangFile("uk", "command:\n  reload: \"ok\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.AUTO, "en"));
		Player ruPlayer = mockPlayerWithLocale(new Locale("ru", "RU"));

		// When
		String actual = localeManager.getString(ruPlayer, "command.usage");

		// Then
		assertThat(actual).isEqualTo("§cUsage: /stopwatch reload");
	}

	@Test
	void getString_missingKeyEverywhere_returnsRedMissingTranslationMessage() throws IOException {
		// Given
		writeLangFile("en", "command:\n  reload: \"ok\"\n");
		writeLangFile("ru", "command:\n  reload: \"ok\"\n");
		writeLangFile("uk", "command:\n  reload: \"ok\"\n");
		when(plugin.getDataFolder()).thenReturn(tempDir.toFile());
		LocaleManager localeManager = new LocaleManager(plugin, configWith(PluginConfig.LocaleMode.FIXED, "en"));

		// When
		String actual = localeManager.getString("stopwatch.unknown");

		// Then
		assertThat(actual).isEqualTo("§cMissing translation for key: stopwatch.unknown");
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

	private PluginConfig configWith(PluginConfig.LocaleMode mode, String defaultLocale) {
		return new PluginConfig(
			mode,
			defaultLocale,
			java.util.Set.of(Material.DIAMOND_BLOCK),
			java.util.Set.of(Material.EMERALD_BLOCK),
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
