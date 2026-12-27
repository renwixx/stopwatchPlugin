package org.renwixx.stopwatch;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PluginConfigTest {

	@Mock
	private Logger logger;

	@Test
	void defaults_returnsExpectedDefaultValues() {
		PluginConfig actual = PluginConfig.defaults();

		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.AUTO);
		assertThat(actual.defaultLocale()).isEqualTo("en");
		assertThat(actual.startBlocks()).containsExactly(Material.DIAMOND_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.EMERALD_BLOCK);
		assertThat(actual.blockDepth()).isEqualTo(1);
		assertThat(actual.blockOffsetY()).isEqualTo(1.5);
		assertThat(actual.recipeEnabled()).isTrue();
		assertThat(actual.destroyOnBreak()).isTrue();
		assertThat(actual.updateFrequency()).isEqualTo(2);
		assertThat(actual.messageRadius()).isEqualTo(32);
		assertThat(actual.rpManager()).isEqualTo("minecraft");
		assertThat(actual.defaultTickSoundEnabled()).isTrue();
		assertThat(actual.defaultTickSoundVolume()).isEqualTo(0.25f);
		assertThat(actual.tickSoundIntervalTicks()).isEqualTo(8L);
		assertThat(actual.defaultActionBarEnabled()).isTrue();
		assertThat(actual.defaultActionBarFormat()).isEqualTo(PluginConfig.TimeFormat.FULL);
		assertThat(actual.defaultActionBarColor()).isEqualTo(PluginConfig.ActionBarColor.GREEN);
	}

	@Test
	void load_emptyConfig_returnsDefaultsWithoutWarnings() {
		YamlConfiguration yaml = new YamlConfiguration();

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual).isEqualTo(PluginConfig.defaults());
		verifyNoInteractions(logger);
	}

	@Test
	void load_blockListsAndCustomOptions_loadsAllValuesInOrder() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale.mode", "fixed");
		yaml.set("locale.default", "  RU  ");
		yaml.set("blocks.start", List.of("gold_block", "lapis_block"));
		yaml.set("blocks.finish", List.of("iron_block", "copper_block"));
		yaml.set("blocks.depth", 0);
		yaml.set("recipe.enabled", false);
		yaml.set("destroy-on-break", false);
		yaml.set("update-frequency-ticks", 4);
		yaml.set("message-distance", 16);
		yaml.set("resource-pack-manager", "itemsadder");
		yaml.set("sound.tick-enabled", false);
		yaml.set("sound.tick-volume", 0.5);
		yaml.set("sound.tick-interval-ticks", 4);
		yaml.set("actionbar.enabled", false);
		yaml.set("actionbar.format", "compact");
		yaml.set("actionbar.color", "aqua");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.FIXED);
		assertThat(actual.defaultLocale()).isEqualTo("ru");
		assertThat(actual.startBlocks()).containsExactly(Material.GOLD_BLOCK, Material.LAPIS_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.IRON_BLOCK, Material.COPPER_BLOCK);
		assertThat(actual.blockDepth()).isEqualTo(0);
		assertThat(actual.blockOffsetY()).isEqualTo(0.5);
		assertThat(actual.recipeEnabled()).isFalse();
		assertThat(actual.destroyOnBreak()).isFalse();
		assertThat(actual.updateFrequency()).isEqualTo(4);
		assertThat(actual.messageRadius()).isEqualTo(16);
		assertThat(actual.rpManager()).isEqualTo("itemsadder");
		assertThat(actual.defaultTickSoundEnabled()).isFalse();
		assertThat(actual.defaultTickSoundVolume()).isEqualTo(0.5f);
		assertThat(actual.tickSoundIntervalTicks()).isEqualTo(4L);
		assertThat(actual.defaultActionBarEnabled()).isFalse();
		assertThat(actual.defaultActionBarFormat()).isEqualTo(PluginConfig.TimeFormat.COMPACT);
		assertThat(actual.defaultActionBarColor()).isEqualTo(PluginConfig.ActionBarColor.AQUA);
		verifyNoInteractions(logger);
	}

	@Test
	void load_returnedBlockSets_areUnmodifiable() {
		YamlConfiguration yaml = new YamlConfiguration();

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThatThrownBy(() -> actual.startBlocks().add(Material.GOLD_BLOCK))
			.isInstanceOf(UnsupportedOperationException.class);
		assertThatThrownBy(() -> actual.finishBlocks().add(Material.IRON_BLOCK))
			.isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void load_singleStringBlocks_remainsBackwardsCompatible() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", "gold_block");
		yaml.set("blocks.finish", "iron_block");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.GOLD_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.IRON_BLOCK);
	}

	@Test
	void load_legacyFlatLocaleString_mapsToFixedModeWithNormalizedLocale() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale", "  UK ");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.FIXED);
		assertThat(actual.defaultLocale()).isEqualTo("uk");
	}

	@Test
	void load_unknownLocaleMode_warnsAndFallsBackToAuto() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale.mode", "manual");
		yaml.set("locale.default", "ru");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.AUTO);
		assertThat(actual.defaultLocale()).isEqualTo("ru");
		verify(logger).warning(contains("Unknown locale.mode 'manual'"));
	}

	@Test
	void load_blankLocaleModeAndDefault_fallsBackToAutoAndEnglishWithoutWarnings() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale.mode", "   ");
		yaml.set("locale.default", "   ");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.AUTO);
		assertThat(actual.defaultLocale()).isEqualTo("en");
		verifyNoInteractions(logger);
	}

	@Test
	void load_airNonBlockBlankAndUnknownInList_ignoresInvalidEntriesAndKeepsValidOnes() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", Arrays.asList("AIR", "DIAMOND", "NOT_A_BLOCK", "   ", null, "GOLD_BLOCK"));

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.GOLD_BLOCK);
		verify(logger).warning(contains("Invalid block 'AIR'"));
		verify(logger).warning(contains("Invalid block 'DIAMOND'"));
		verify(logger).warning(contains("Invalid block 'NOT_A_BLOCK'"));
	}

	@Test
	void load_allBlocksInvalidOrEmptyList_fallsBackToDefaultBlocks() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", List.of());
		yaml.set("blocks.finish", List.of("INVALID_BLOCK"));

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.DIAMOND_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.EMERALD_BLOCK);
		verify(logger).warning(contains("Invalid block 'INVALID_BLOCK'"));
	}

	@Test
	void load_legacyMaterialNames_ignoresLegacyEntriesWarnsAndFallsBackSafely() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", List.of("LEGACY_DIAMOND_BLOCK"));
		yaml.set("blocks.finish", List.of("LEGACY_GOLD_BLOCK", "IRON_BLOCK"));

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.DIAMOND_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.IRON_BLOCK);
		verify(logger).warning(contains("Invalid block 'LEGACY_DIAMOND_BLOCK'"));
		verify(logger).warning(contains("Invalid block 'LEGACY_GOLD_BLOCK'"));
		for (Material block : actual.startBlocks())
			assertThat(StopwatchItem.blockTranslation(block)).isNotNull();
		for (Material block : actual.finishBlocks())
			assertThat(StopwatchItem.blockTranslation(block)).isNotNull();
	}

	@Test
	void load_partialOverlapBetweenStartAndFinish_removesOverlapFromFinishOnly() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", List.of("GOLD_BLOCK", "IRON_BLOCK"));
		yaml.set("blocks.finish", List.of("IRON_BLOCK", "EMERALD_BLOCK"));

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.GOLD_BLOCK, Material.IRON_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.EMERALD_BLOCK);
		verify(logger).warning(contains("overlap"));
	}

	@Test
	void load_completeOverlapBetweenStartAndFinish_fallsBackToDefaultsWithClearWarning() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", "GOLD_BLOCK");
		yaml.set("blocks.finish", "GOLD_BLOCK");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.DIAMOND_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.EMERALD_BLOCK);
		verify(logger).warning(contains("Falling back to default blocks"));
	}

	@Test
	void load_invalidActionBarFormatAndColor_warnsAndFallsBackToDefaults() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("actionbar.format", "WEIRD");
		yaml.set("actionbar.color", "PURPLE");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.defaultActionBarFormat()).isEqualTo(PluginConfig.TimeFormat.FULL);
		assertThat(actual.defaultActionBarColor()).isEqualTo(PluginConfig.ActionBarColor.GREEN);
		verify(logger).warning(contains("Unknown actionbar.format 'WEIRD'"));
		verify(logger).warning(contains("Unknown actionbar.color 'PURPLE'"));
	}

	@Test
	void load_outOfRangeHighAndLowNumericSettings_clampsToValidBounds() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.depth", -3);
		yaml.set("update-frequency-ticks", 0);
		yaml.set("message-distance", -10);
		yaml.set("sound.tick-volume", 2.5);
		yaml.set("sound.tick-interval-ticks", 0);

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.blockDepth()).isEqualTo(0);
		assertThat(actual.updateFrequency()).isEqualTo(1);
		assertThat(actual.messageRadius()).isEqualTo(0);
		assertThat(actual.defaultTickSoundVolume()).isEqualTo(1.0f);
		assertThat(actual.tickSoundIntervalTicks()).isEqualTo(1L);
		verify(logger).warning(contains("blocks.depth cannot be negative (-3)"));
	}

	@Test
	void load_negativeTickVolume_clampsToZero() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("sound.tick-volume", -0.5);

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.defaultTickSoundVolume()).isEqualTo(0.0f);
	}

	@Test
	void load_nanAndInfiniteTickVolume_warnsAndFallsBackToDefault() {
		YamlConfiguration nanYaml = new YamlConfiguration();
		nanYaml.set("sound.tick-volume", Double.NaN);
		YamlConfiguration infYaml = new YamlConfiguration();
		infYaml.set("sound.tick-volume", Double.POSITIVE_INFINITY);

		PluginConfig actualNan = PluginConfig.load(nanYaml, logger);
		PluginConfig actualInf = PluginConfig.load(infYaml, logger);

		assertThat(actualNan.defaultTickSoundVolume()).isEqualTo(0.25f);
		assertThat(actualInf.defaultTickSoundVolume()).isEqualTo(0.25f);
		verify(logger).warning(contains("Invalid sound.tick-volume 'NaN'"));
		verify(logger).warning(contains("Invalid sound.tick-volume 'Infinity'"));
	}

	@Test
	void load_blankRpManager_fallsBackToMinecraft() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("resource-pack-manager", "   ");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.rpManager()).isEqualTo("minecraft");
	}

	@Test
	void load_nullLoggerWithInvalidValues_doesNotThrow() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale.mode", "invalid");
		yaml.set("blocks.start", "AIR");
		yaml.set("blocks.depth", -1);
		yaml.set("actionbar.format", "BAD");
		yaml.set("actionbar.color", "BAD");

		PluginConfig actual = PluginConfig.load(yaml, null);

		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.AUTO);
		assertThat(actual.blockDepth()).isEqualTo(0);
		assertThat(actual.defaultActionBarFormat()).isEqualTo(PluginConfig.TimeFormat.FULL);
		assertThat(actual.defaultActionBarColor()).isEqualTo(PluginConfig.ActionBarColor.GREEN);
	}

	@Test
	void timeFormat_format_formatsZeroAndMultiHourTicksAcrossAllModes() {
		// 1m 23s 450ms = 83,450ms = 1,669 ticks
		assertThat(PluginConfig.TimeFormat.FULL.format(0)).isEqualTo("00:00:00.000");
		assertThat(PluginConfig.TimeFormat.FULL.format(1_669)).isEqualTo("00:01:23.450");
		assertThat(PluginConfig.TimeFormat.COMPACT.format(0)).isEqualTo("00:00.000");
		assertThat(PluginConfig.TimeFormat.COMPACT.format(1_669)).isEqualTo("01:23.450");
		assertThat(PluginConfig.TimeFormat.COMPACT.format(74_469)).isEqualTo("01:02:03.450");
		assertThat(PluginConfig.TimeFormat.SECONDS.format(0)).isEqualTo("0.000s");
		assertThat(PluginConfig.TimeFormat.SECONDS.format(1_669)).isEqualTo("83.450s");
		assertThat(PluginConfig.TimeFormat.TICKS.format(0)).isEqualTo("0t");
		assertThat(PluginConfig.TimeFormat.TICKS.format(1_669)).isEqualTo("1669t");
	}

	@Test
	void timeFormat_nonAsciiDigitJvmLocale_stillFormatsAsciiDigits() {
		Locale previous = Locale.getDefault();
		Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"));
		try {
			assertThat(PluginConfig.TimeFormat.FULL.format(1_669)).isEqualTo("00:01:23.450");
			assertThat(PluginConfig.TimeFormat.COMPACT.format(1_669)).isEqualTo("01:23.450");
			assertThat(PluginConfig.TimeFormat.COMPACT.format(74_469)).isEqualTo("01:02:03.450");
			assertThat(PluginConfig.TimeFormat.SECONDS.format(1_669)).isEqualTo("83.450s");
		} finally {
			Locale.setDefault(previous);
		}
	}

	@Test
	void timeFormat_format_negativeTicksClampedToZero() {
		assertThat(PluginConfig.TimeFormat.FULL.format(-5)).isEqualTo("00:00:00.000");
		assertThat(PluginConfig.TimeFormat.COMPACT.format(-5)).isEqualTo("00:00.000");
		assertThat(PluginConfig.TimeFormat.SECONDS.format(-5)).isEqualTo("0.000s");
		assertThat(PluginConfig.TimeFormat.TICKS.format(-5)).isEqualTo("0t");
	}

	@Test
	void timeFormat_next_cyclesThroughAllFormatsAndWrapsAround() {
		assertThat(PluginConfig.TimeFormat.FULL.next()).isEqualTo(PluginConfig.TimeFormat.COMPACT);
		assertThat(PluginConfig.TimeFormat.COMPACT.next()).isEqualTo(PluginConfig.TimeFormat.SECONDS);
		assertThat(PluginConfig.TimeFormat.SECONDS.next()).isEqualTo(PluginConfig.TimeFormat.TICKS);
		assertThat(PluginConfig.TimeFormat.TICKS.next()).isEqualTo(PluginConfig.TimeFormat.FULL);
	}

	@Test
	void timeFormat_parse_handlesValidCaseInsensitiveAndInvalidInputs() {
		assertThat(PluginConfig.TimeFormat.parse("  seconds ")).isEqualTo(PluginConfig.TimeFormat.SECONDS);
		assertThat(PluginConfig.TimeFormat.parse("TICKS")).isEqualTo(PluginConfig.TimeFormat.TICKS);
		assertThat(PluginConfig.TimeFormat.parse(null)).isNull();
		assertThat(PluginConfig.TimeFormat.parse("   ")).isNull();
		assertThat(PluginConfig.TimeFormat.parse("UNKNOWN")).isNull();
	}

	@Test
	void actionBarColor_nextAndMetadata_cyclesThroughAllColorsWithExpectedIcons() {
		assertThat(PluginConfig.ActionBarColor.GREEN.next()).isEqualTo(PluginConfig.ActionBarColor.AQUA);
		assertThat(PluginConfig.ActionBarColor.AQUA.next()).isEqualTo(PluginConfig.ActionBarColor.YELLOW);
		assertThat(PluginConfig.ActionBarColor.YELLOW.next()).isEqualTo(PluginConfig.ActionBarColor.GOLD);
		assertThat(PluginConfig.ActionBarColor.GOLD.next()).isEqualTo(PluginConfig.ActionBarColor.WHITE);
		assertThat(PluginConfig.ActionBarColor.WHITE.next()).isEqualTo(PluginConfig.ActionBarColor.RED);
		assertThat(PluginConfig.ActionBarColor.RED.next()).isEqualTo(PluginConfig.ActionBarColor.GREEN);

		assertThat(PluginConfig.ActionBarColor.GREEN.textColor()).isEqualTo(NamedTextColor.GREEN);
		assertThat(PluginConfig.ActionBarColor.GREEN.icon()).isEqualTo(Material.LIME_WOOL);
		assertThat(PluginConfig.ActionBarColor.GOLD.textColor()).isEqualTo(NamedTextColor.GOLD);
		assertThat(PluginConfig.ActionBarColor.GOLD.icon()).isEqualTo(Material.ORANGE_WOOL);
	}

	@Test
	void load_mockedNullStringsAndNullListEntry_fallsBackToDefaultsCleanly() {
		// Given: mocked FileConfiguration returning null for string lookups and a list containing null.
		FileConfiguration config = mock(FileConfiguration.class);
		when(config.isConfigurationSection("locale")).thenReturn(true);
		when(config.getString("locale.mode", "auto")).thenReturn(null);
		when(config.getString("locale.default", "en")).thenReturn(null);
		when(config.isList("blocks.start")).thenReturn(true);
		when(config.getStringList("blocks.start")).thenReturn(Arrays.asList(null, "GOLD_BLOCK"));
		when(config.isList("blocks.finish")).thenReturn(false);
		when(config.isString("blocks.finish")).thenReturn(false);
		when(config.getInt(anyString(), anyInt())).thenAnswer(inv -> inv.getArgument(1));
		when(config.getBoolean(anyString(), anyBoolean())).thenAnswer(inv -> inv.getArgument(1));
		when(config.getDouble(anyString(), anyDouble())).thenAnswer(inv -> inv.getArgument(1));
		when(config.getLong(anyString(), anyLong())).thenAnswer(inv -> inv.getArgument(1));
		when(config.getString("resource-pack-manager", "minecraft")).thenReturn(null);
		when(config.getString("actionbar.format", "FULL")).thenReturn("FULL");
		when(config.getString("actionbar.color", "GREEN")).thenReturn("GREEN");

		// When
		PluginConfig actual = PluginConfig.load(config, logger);

		// Then
		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.AUTO);
		assertThat(actual.defaultLocale()).isEqualTo("en");
		assertThat(actual.startBlocks()).containsExactly(Material.GOLD_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.EMERALD_BLOCK);
		assertThat(actual.rpManager()).isEqualTo("minecraft");
		verifyNoInteractions(logger);
	}

	@Test
	void load_nonSectionNonStringLocaleAndNonListNonStringBlocks_fallsBackToDefaults() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale", 42);
		yaml.set("blocks.start", 123);
		yaml.set("blocks.finish", true);

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.AUTO);
		assertThat(actual.defaultLocale()).isEqualTo("en");
		assertThat(actual.startBlocks()).containsExactly(Material.DIAMOND_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.EMERALD_BLOCK);
		verifyNoInteractions(logger);
	}

	@Test
	void load_airVariantsNamespacedMaterialsAndDuplicates_filtersAirAndDeduplicates() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", List.of("CAVE_AIR", "VOID_AIR", "minecraft:gold_block", "GOLD_BLOCK"));

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.GOLD_BLOCK);
		verify(logger).warning(contains("Invalid block 'CAVE_AIR'"));
		verify(logger).warning(contains("Invalid block 'VOID_AIR'"));
	}

	@Test
	void load_negativeInfinityAndExactBoundaryNumericValues_handlesBoundsCorrectly() {
		YamlConfiguration negInfYaml = new YamlConfiguration();
		negInfYaml.set("sound.tick-volume", Double.NEGATIVE_INFINITY);
		PluginConfig negInfConfig = PluginConfig.load(negInfYaml, logger);

		YamlConfiguration exactBoundsYaml = new YamlConfiguration();
		exactBoundsYaml.set("blocks.depth", 0);
		exactBoundsYaml.set("update-frequency-ticks", 1);
		exactBoundsYaml.set("message-distance", 0);
		exactBoundsYaml.set("sound.tick-volume", 0.0);
		exactBoundsYaml.set("sound.tick-interval-ticks", 1L);
		PluginConfig exactMinConfig = PluginConfig.load(exactBoundsYaml, null);

		YamlConfiguration exactMaxVolumeYaml = new YamlConfiguration();
		exactMaxVolumeYaml.set("sound.tick-volume", 1.0);
		PluginConfig exactMaxConfig = PluginConfig.load(exactMaxVolumeYaml, null);

		assertThat(negInfConfig.defaultTickSoundVolume()).isEqualTo(0.25f);
		verify(logger).warning(contains("Invalid sound.tick-volume '-Infinity'"));
		assertThat(exactMinConfig.blockDepth()).isEqualTo(0);
		assertThat(exactMinConfig.updateFrequency()).isEqualTo(1);
		assertThat(exactMinConfig.messageRadius()).isEqualTo(0);
		assertThat(exactMinConfig.defaultTickSoundVolume()).isEqualTo(0.0f);
		assertThat(exactMinConfig.tickSoundIntervalTicks()).isEqualTo(1L);
		assertThat(exactMaxConfig.defaultTickSoundVolume()).isEqualTo(1.0f);
	}

	@Test
	void timeFormat_compactOneHourBoundaryAndMaxIntTicks_formatsWithoutOverflow() {
		// 71,999 ticks = 59m 59s 950ms; 72,000 ticks = 1h 0m 0s 0ms
		assertThat(PluginConfig.TimeFormat.COMPACT.format(71_999)).isEqualTo("59:59.950");
		assertThat(PluginConfig.TimeFormat.COMPACT.format(72_000)).isEqualTo("01:00:00.000");
		assertThat(PluginConfig.TimeFormat.FULL.format(74_469)).isEqualTo("01:02:03.450");
		// Integer.MAX_VALUE * 50ms = 107,374,182,350ms = 29826h 09m 42s 350ms
		assertThat(PluginConfig.TimeFormat.FULL.format(Integer.MAX_VALUE)).isEqualTo("29826:09:42.350");
		assertThat(PluginConfig.TimeFormat.TICKS.format(Integer.MAX_VALUE)).isEqualTo(Integer.MAX_VALUE + "t");
	}

	@Test
	void actionBarColor_allValues_haveExpectedTextColorAndIcon() {
		assertThat(PluginConfig.ActionBarColor.GREEN.textColor()).isEqualTo(NamedTextColor.GREEN);
		assertThat(PluginConfig.ActionBarColor.GREEN.icon()).isEqualTo(Material.LIME_WOOL);
		assertThat(PluginConfig.ActionBarColor.AQUA.textColor()).isEqualTo(NamedTextColor.AQUA);
		assertThat(PluginConfig.ActionBarColor.AQUA.icon()).isEqualTo(Material.LIGHT_BLUE_WOOL);
		assertThat(PluginConfig.ActionBarColor.YELLOW.textColor()).isEqualTo(NamedTextColor.YELLOW);
		assertThat(PluginConfig.ActionBarColor.YELLOW.icon()).isEqualTo(Material.YELLOW_WOOL);
		assertThat(PluginConfig.ActionBarColor.GOLD.textColor()).isEqualTo(NamedTextColor.GOLD);
		assertThat(PluginConfig.ActionBarColor.GOLD.icon()).isEqualTo(Material.ORANGE_WOOL);
		assertThat(PluginConfig.ActionBarColor.WHITE.textColor()).isEqualTo(NamedTextColor.WHITE);
		assertThat(PluginConfig.ActionBarColor.WHITE.icon()).isEqualTo(Material.WHITE_WOOL);
		assertThat(PluginConfig.ActionBarColor.RED.textColor()).isEqualTo(NamedTextColor.RED);
		assertThat(PluginConfig.ActionBarColor.RED.icon()).isEqualTo(Material.RED_WOOL);
	}

	@Test
	void actionBarColor_parse_handlesValidCaseInsensitiveAndInvalidInputs() {
		assertThat(PluginConfig.ActionBarColor.parse("  gold ")).isEqualTo(PluginConfig.ActionBarColor.GOLD);
		assertThat(PluginConfig.ActionBarColor.parse("RED")).isEqualTo(PluginConfig.ActionBarColor.RED);
		assertThat(PluginConfig.ActionBarColor.parse(null)).isNull();
		assertThat(PluginConfig.ActionBarColor.parse("   ")).isNull();
		assertThat(PluginConfig.ActionBarColor.parse("PURPLE")).isNull();
	}
}
