package org.renwixx.stopwatch;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PluginConfigTest {

	@Mock
	private Logger logger;

	@Test
	void load_emptyConfig_returnsDefaults() {
		YamlConfiguration yaml = new YamlConfiguration();

		PluginConfig actual = PluginConfig.load(yaml, logger);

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
		verifyNoInteractions(logger);
	}

	@Test
	void load_blockListsAndCustomOptions_loadsAllValuesInOrder() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale.mode", "fixed");
		yaml.set("locale.default", "ru");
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
		yaml.set("actionbar.format", "COMPACT");
		yaml.set("actionbar.color", "AQUA");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.FIXED);
		assertThat(actual.defaultLocale()).isEqualTo("ru");
		assertThat(actual.startBlocks()).containsExactly(Material.GOLD_BLOCK, Material.LAPIS_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.IRON_BLOCK, Material.COPPER_BLOCK);
		assertThat(actual.blockDepth()).isEqualTo(0);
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
	void load_singleStringBlocks_remainsBackwardsCompatible() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", "gold_block");
		yaml.set("blocks.finish", "iron_block");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.GOLD_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.IRON_BLOCK);
	}

	@Test
	void load_legacyFlatLocaleString_mapsToFixedModeWithConfiguredLocale() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale", "uk");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.FIXED);
		assertThat(actual.defaultLocale()).isEqualTo("uk");
	}

	@Test
	void load_airAndNonBlockInList_ignoresInvalidEntriesAndKeepsValidOnes() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", List.of("AIR", "DIAMOND", "GOLD_BLOCK"));

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.GOLD_BLOCK);
		verify(logger).warning(contains("Invalid block 'AIR'"));
		verify(logger).warning(contains("Invalid block 'DIAMOND'"));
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
	void load_completeOverlapBetweenStartAndFinish_fallsBackToDefaults() {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", "GOLD_BLOCK");
		yaml.set("blocks.finish", "GOLD_BLOCK");

		PluginConfig actual = PluginConfig.load(yaml, logger);

		assertThat(actual.startBlocks()).containsExactly(Material.DIAMOND_BLOCK);
		assertThat(actual.finishBlocks()).containsExactly(Material.EMERALD_BLOCK);
		verify(logger).warning(contains("overlap"));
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
	void load_outOfRangeNumericSettings_clampsToValidBounds() {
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
	}

	@Test
	void timeFormat_formatsTicksAcrossAllModes() {
		// 1m 23s 450ms = 83,450ms = 1,669 ticks
		assertThat(PluginConfig.TimeFormat.FULL.format(1_669)).isEqualTo("00:01:23.450");
		assertThat(PluginConfig.TimeFormat.COMPACT.format(1_669)).isEqualTo("01:23.450");
		assertThat(PluginConfig.TimeFormat.COMPACT.format(74_469)).isEqualTo("01:02:03.450");
		assertThat(PluginConfig.TimeFormat.SECONDS.format(1_669)).isEqualTo("83.450s");
		assertThat(PluginConfig.TimeFormat.TICKS.format(1_669)).isEqualTo("1669t");
	}
}
