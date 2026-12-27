package org.renwixx.stopwatch;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
		// Given
		YamlConfiguration yaml = new YamlConfiguration();

		// When
		PluginConfig actual = PluginConfig.load(yaml, logger);

		// Then
		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.AUTO);
		assertThat(actual.defaultLocale()).isEqualTo("en");
		assertThat(actual.startBlock()).isEqualTo(Material.DIAMOND_BLOCK);
		assertThat(actual.finishBlock()).isEqualTo(Material.EMERALD_BLOCK);
		assertThat(actual.blockDepth()).isEqualTo(1);
		assertThat(actual.blockOffsetY()).isEqualTo(1.5);
		assertThat(actual.updateFrequency()).isEqualTo(2);
		assertThat(actual.messageRadius()).isEqualTo(32);
		assertThat(actual.rpManager()).isEqualTo("minecraft");
		verifyNoInteractions(logger);
	}

	@Test
	void load_validCustomBlocksAndDepthZero_loadsConfiguredValues() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale.mode", "fixed");
		yaml.set("locale.default", "ru");
		yaml.set("blocks.start", "gold_block");
		yaml.set("blocks.finish", "iron_block");
		yaml.set("blocks.depth", 0);
		yaml.set("update-frequency-ticks", 4);
		yaml.set("message-distance", 16);
		yaml.set("resource-pack-manager", "itemsadder");

		// When
		PluginConfig actual = PluginConfig.load(yaml, logger);

		// Then
		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.FIXED);
		assertThat(actual.defaultLocale()).isEqualTo("ru");
		assertThat(actual.startBlock()).isEqualTo(Material.GOLD_BLOCK);
		assertThat(actual.finishBlock()).isEqualTo(Material.IRON_BLOCK);
		assertThat(actual.blockDepth()).isEqualTo(0);
		assertThat(actual.blockOffsetY()).isEqualTo(0.5);
		assertThat(actual.updateFrequency()).isEqualTo(4);
		assertThat(actual.messageRadius()).isEqualTo(16);
		assertThat(actual.rpManager()).isEqualTo("itemsadder");
		verifyNoInteractions(logger);
	}

	@Test
	void load_legacyFlatLocaleString_mapsToFixedModeWithConfiguredLocale() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale", "uk");

		// When
		PluginConfig actual = PluginConfig.load(yaml, logger);

		// Then
		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.FIXED);
		assertThat(actual.defaultLocale()).isEqualTo("uk");
	}

	@Test
	void load_unknownLocaleMode_warnsAndFallsBackToAuto() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("locale.mode", "dynamic");
		yaml.set("locale.default", "en");

		// When
		PluginConfig actual = PluginConfig.load(yaml, logger);

		// Then
		assertThat(actual.localeMode()).isEqualTo(PluginConfig.LocaleMode.AUTO);
		verify(logger).warning(contains("Unknown locale.mode 'dynamic'"));
	}

	@Test
	void load_airAsStartBlock_warnsAndFallsBackToDiamondBlock() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", "AIR");

		// When
		PluginConfig actual = PluginConfig.load(yaml, logger);

		// Then
		assertThat(actual.startBlock()).isEqualTo(Material.DIAMOND_BLOCK);
		verify(logger).warning(contains("Invalid block 'AIR' for 'blocks.start'"));
	}

	@Test
	void load_nonBlockItemAsFinishBlock_warnsAndFallsBackToEmeraldBlock() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.finish", "DIAMOND");

		// When
		PluginConfig actual = PluginConfig.load(yaml, logger);

		// Then
		assertThat(actual.finishBlock()).isEqualTo(Material.EMERALD_BLOCK);
		verify(logger).warning(contains("Invalid block 'DIAMOND' for 'blocks.finish'"));
	}

	@Test
	void load_unknownMaterialName_warnsAndFallsBackToDefault() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", "NOT_A_REAL_BLOCK");

		// When
		PluginConfig actual = PluginConfig.load(yaml, logger);

		// Then
		assertThat(actual.startBlock()).isEqualTo(Material.DIAMOND_BLOCK);
		verify(logger).warning(contains("Invalid block 'NOT_A_REAL_BLOCK' for 'blocks.start'"));
	}

	@Test
	void load_sameStartAndFinishBlock_warnsAndFallsBackToDefaults() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.start", "GOLD_BLOCK");
		yaml.set("blocks.finish", "GOLD_BLOCK");

		// When
		PluginConfig actual = PluginConfig.load(yaml, logger);

		// Then
		assertThat(actual.startBlock()).isEqualTo(Material.DIAMOND_BLOCK);
		assertThat(actual.finishBlock()).isEqualTo(Material.EMERALD_BLOCK);
		verify(logger).warning(contains("blocks.start and blocks.finish cannot be the same"));
	}

	@Test
	void load_negativeNumericSettings_clampsToValidMinimums() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("blocks.depth", -3);
		yaml.set("update-frequency-ticks", 0);
		yaml.set("message-distance", -10);

		// When
		PluginConfig actual = PluginConfig.load(yaml, logger);

		// Then
		assertThat(actual.blockDepth()).isEqualTo(0);
		assertThat(actual.updateFrequency()).isEqualTo(1);
		assertThat(actual.messageRadius()).isEqualTo(0);
		verify(logger).warning(contains("blocks.depth cannot be negative"));
	}
}
