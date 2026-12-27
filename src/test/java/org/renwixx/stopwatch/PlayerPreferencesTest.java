package org.renwixx.stopwatch;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerPreferencesTest {

	private static final NamespacedKey SOUND_ENABLED = NamespacedKey.fromString("stopwatch:pref_sound_enabled");
	private static final NamespacedKey SOUND_VOLUME = NamespacedKey.fromString("stopwatch:pref_sound_volume");
	private static final NamespacedKey ACTIONBAR_ENABLED = NamespacedKey.fromString("stopwatch:pref_actionbar_enabled");
	private static final NamespacedKey ACTIONBAR_FORMAT = NamespacedKey.fromString("stopwatch:pref_actionbar_format");
	private static final NamespacedKey ACTIONBAR_COLOR = NamespacedKey.fromString("stopwatch:pref_actionbar_color");

	@Mock
	private Player player;

	@Mock
	private PersistentDataContainer pdc;

	private PlayerPreferences preferences;
	private PluginConfig defaults;

	@BeforeEach
	void setUp() {
		preferences = new PlayerPreferences(SOUND_ENABLED, SOUND_VOLUME, ACTIONBAR_ENABLED, ACTIONBAR_FORMAT, ACTIONBAR_COLOR);
		defaults = PluginConfig.defaults();
		when(player.getPersistentDataContainer()).thenReturn(pdc);
	}

	@Test
	void getters_noStoredValues_returnConfiguredDefaults() {
		PluginConfig custom = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Set.of(Material.DIAMOND_BLOCK),
			Set.of(Material.EMERALD_BLOCK),
			1,
			true,
			true,
			2,
			32,
			"minecraft",
			false,
			0.75f,
			8L,
			false,
			PluginConfig.TimeFormat.SECONDS,
			PluginConfig.ActionBarColor.RED
		);

		assertThat(preferences.isTickSoundEnabled(player, custom)).isFalse();
		assertThat(preferences.getTickSoundVolume(player, custom)).isEqualTo(0.75f);
		assertThat(preferences.isActionBarEnabled(player, custom)).isFalse();
		assertThat(preferences.getActionBarFormat(player, custom)).isEqualTo(PluginConfig.TimeFormat.SECONDS);
		assertThat(preferences.getActionBarColor(player, custom)).isEqualTo(PluginConfig.ActionBarColor.RED);
	}

	@Test
	void isTickSoundEnabled_storedByteValues_mapsOneToTrueAndZeroToFalse() {
		when(pdc.get(SOUND_ENABLED, PersistentDataType.BYTE)).thenReturn((byte) 1);
		assertThat(preferences.isTickSoundEnabled(player, defaults)).isTrue();

		when(pdc.get(SOUND_ENABLED, PersistentDataType.BYTE)).thenReturn((byte) 0);
		assertThat(preferences.isTickSoundEnabled(player, defaults)).isFalse();
	}

	@Test
	void isTickSoundEnabled_unexpectedStoredByte_returnsFalse() {
		when(pdc.get(SOUND_ENABLED, PersistentDataType.BYTE)).thenReturn((byte) 2);

		assertThat(preferences.isTickSoundEnabled(player, defaults)).isFalse();
	}

	@Test
	void toggleTickSound_defaultEnabled_persistsZeroAndReturnsFalse() {
		when(pdc.get(SOUND_ENABLED, PersistentDataType.BYTE)).thenReturn(null);

		boolean actual = preferences.toggleTickSound(player, defaults);

		assertThat(actual).isFalse();
		verify(pdc).set(SOUND_ENABLED, PersistentDataType.BYTE, (byte) 0);
	}

	@Test
	void toggleTickSound_storedDisabled_persistsOneAndReturnsTrue() {
		when(pdc.get(SOUND_ENABLED, PersistentDataType.BYTE)).thenReturn((byte) 0);

		boolean actual = preferences.toggleTickSound(player, defaults);

		assertThat(actual).isTrue();
		verify(pdc).set(SOUND_ENABLED, PersistentDataType.BYTE, (byte) 1);
	}

	@Test
	void getTickSoundVolume_outOfRangeStoredValues_clampsBetweenZeroAndOne() {
		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(-0.5f);
		assertThat(preferences.getTickSoundVolume(player, defaults)).isEqualTo(0.0f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(1.8f);
		assertThat(preferences.getTickSoundVolume(player, defaults)).isEqualTo(1.0f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(0.50f);
		assertThat(preferences.getTickSoundVolume(player, defaults)).isEqualTo(0.50f);
	}

	@Test
	void getTickSoundVolume_nanOrInfiniteStoredValue_fallsBackToConfigDefault() {
		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(Float.NaN);
		assertThat(preferences.getTickSoundVolume(player, defaults)).isEqualTo(0.25f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(Float.POSITIVE_INFINITY);
		assertThat(preferences.getTickSoundVolume(player, defaults)).isEqualTo(0.25f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(Float.NEGATIVE_INFINITY);
		assertThat(preferences.getTickSoundVolume(player, defaults)).isEqualTo(0.25f);
	}

	@Test
	void cycleTickSoundVolume_intermediateAndToleranceValues_advancesToNextStrictStep() {
		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(0.30f);
		assertThat(preferences.cycleTickSoundVolume(player, defaults)).isEqualTo(0.50f);
		verify(pdc).set(SOUND_VOLUME, PersistentDataType.FLOAT, 0.50f);

		// Within 0.001f tolerance of 0.25f -> skips 0.25f and advances to 0.50f
		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(0.2495f);
		assertThat(preferences.cycleTickSoundVolume(player, defaults)).isEqualTo(0.50f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(0.75f);
		assertThat(preferences.cycleTickSoundVolume(player, defaults)).isEqualTo(1.00f);
		verify(pdc).set(SOUND_VOLUME, PersistentDataType.FLOAT, 1.00f);
	}

	@Test
	void cycleTickSoundVolume_allStepsAndNonStepValue_advancesAndWrapsCorrectly() {
		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(0.0f);
		assertThat(preferences.cycleTickSoundVolume(player, defaults)).isEqualTo(0.15f);
		verify(pdc).set(SOUND_VOLUME, PersistentDataType.FLOAT, 0.15f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(0.15f);
		assertThat(preferences.cycleTickSoundVolume(player, defaults)).isEqualTo(0.25f);
		verify(pdc).set(SOUND_VOLUME, PersistentDataType.FLOAT, 0.25f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(0.25f);
		assertThat(preferences.cycleTickSoundVolume(player, defaults)).isEqualTo(0.50f);
		verify(pdc).set(SOUND_VOLUME, PersistentDataType.FLOAT, 0.50f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(0.50f);
		assertThat(preferences.cycleTickSoundVolume(player, defaults)).isEqualTo(1.00f);
		verify(pdc).set(SOUND_VOLUME, PersistentDataType.FLOAT, 1.00f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(1.00f);
		assertThat(preferences.cycleTickSoundVolume(player, defaults)).isEqualTo(0.15f);
	}

	@Test
	void isActionBarEnabled_storedByteValues_mapsOneToTrueAndZeroToFalse() {
		when(pdc.get(ACTIONBAR_ENABLED, PersistentDataType.BYTE)).thenReturn((byte) 1);
		assertThat(preferences.isActionBarEnabled(player, defaults)).isTrue();

		when(pdc.get(ACTIONBAR_ENABLED, PersistentDataType.BYTE)).thenReturn((byte) 0);
		assertThat(preferences.isActionBarEnabled(player, defaults)).isFalse();
	}

	@Test
	void isActionBarEnabled_unexpectedStoredByte_returnsFalse() {
		when(pdc.get(ACTIONBAR_ENABLED, PersistentDataType.BYTE)).thenReturn((byte) -1);

		assertThat(preferences.isActionBarEnabled(player, defaults)).isFalse();
	}

	@Test
	void toggleActionBar_defaultEnabled_persistsZeroAndReturnsFalse() {
		when(pdc.get(ACTIONBAR_ENABLED, PersistentDataType.BYTE)).thenReturn(null);

		boolean actual = preferences.toggleActionBar(player, defaults);

		assertThat(actual).isFalse();
		verify(pdc).set(ACTIONBAR_ENABLED, PersistentDataType.BYTE, (byte) 0);
	}

	@Test
	void toggleActionBar_storedDisabled_persistsOneAndReturnsTrue() {
		when(pdc.get(ACTIONBAR_ENABLED, PersistentDataType.BYTE)).thenReturn((byte) 0);

		boolean actual = preferences.toggleActionBar(player, defaults);

		assertThat(actual).isTrue();
		verify(pdc).set(ACTIONBAR_ENABLED, PersistentDataType.BYTE, (byte) 1);
	}

	@Test
	void getActionBarFormat_invalidStoredString_fallsBackToConfigDefault() {
		when(pdc.get(ACTIONBAR_FORMAT, PersistentDataType.STRING)).thenReturn("CORRUPTED");

		PluginConfig.TimeFormat actual = preferences.getActionBarFormat(player, defaults);

		assertThat(actual).isEqualTo(PluginConfig.TimeFormat.FULL);
	}

	@Test
	void cycleActionBarFormat_validAndWrapAround_persistsNextFormat() {
		when(pdc.get(ACTIONBAR_FORMAT, PersistentDataType.STRING)).thenReturn("FULL");
		assertThat(preferences.cycleActionBarFormat(player, defaults)).isEqualTo(PluginConfig.TimeFormat.COMPACT);
		verify(pdc).set(ACTIONBAR_FORMAT, PersistentDataType.STRING, "COMPACT");

		when(pdc.get(ACTIONBAR_FORMAT, PersistentDataType.STRING)).thenReturn("TICKS");
		assertThat(preferences.cycleActionBarFormat(player, defaults)).isEqualTo(PluginConfig.TimeFormat.FULL);
		verify(pdc).set(ACTIONBAR_FORMAT, PersistentDataType.STRING, "FULL");
	}

	@Test
	void getActionBarFormat_validStoredString_returnsParsedFormat() {
		when(pdc.get(ACTIONBAR_FORMAT, PersistentDataType.STRING)).thenReturn("seconds");

		PluginConfig.TimeFormat actual = preferences.getActionBarFormat(player, defaults);

		assertThat(actual).isEqualTo(PluginConfig.TimeFormat.SECONDS);
	}

	@Test
	void cycleActionBarFormat_noStoredValue_cyclesFromConfiguredDefault() {
		when(pdc.get(ACTIONBAR_FORMAT, PersistentDataType.STRING)).thenReturn(null);

		PluginConfig.TimeFormat actual = preferences.cycleActionBarFormat(player, defaults);

		assertThat(actual).isEqualTo(PluginConfig.TimeFormat.COMPACT);
		verify(pdc).set(ACTIONBAR_FORMAT, PersistentDataType.STRING, "COMPACT");
	}

	@Test
	void getActionBarColor_validStoredString_returnsParsedColor() {
		when(pdc.get(ACTIONBAR_COLOR, PersistentDataType.STRING)).thenReturn("gold");

		PluginConfig.ActionBarColor actual = preferences.getActionBarColor(player, defaults);

		assertThat(actual).isEqualTo(PluginConfig.ActionBarColor.GOLD);
	}

	@Test
	void cycleActionBarColor_noStoredValue_cyclesFromConfiguredDefault() {
		when(pdc.get(ACTIONBAR_COLOR, PersistentDataType.STRING)).thenReturn(null);

		PluginConfig.ActionBarColor actual = preferences.cycleActionBarColor(player, defaults);

		assertThat(actual).isEqualTo(PluginConfig.ActionBarColor.AQUA);
		verify(pdc).set(ACTIONBAR_COLOR, PersistentDataType.STRING, "AQUA");
	}

	@Test
	void getActionBarColor_invalidStoredString_fallsBackToConfigDefault() {
		when(pdc.get(ACTIONBAR_COLOR, PersistentDataType.STRING)).thenReturn("CORRUPTED");

		PluginConfig.ActionBarColor actual = preferences.getActionBarColor(player, defaults);

		assertThat(actual).isEqualTo(PluginConfig.ActionBarColor.GREEN);
	}

	@Test
	void cycleActionBarColor_validAndWrapAround_persistsNextColor() {
		when(pdc.get(ACTIONBAR_COLOR, PersistentDataType.STRING)).thenReturn("GREEN");
		assertThat(preferences.cycleActionBarColor(player, defaults)).isEqualTo(PluginConfig.ActionBarColor.AQUA);
		verify(pdc).set(ACTIONBAR_COLOR, PersistentDataType.STRING, "AQUA");

		when(pdc.get(ACTIONBAR_COLOR, PersistentDataType.STRING)).thenReturn("RED");
		assertThat(preferences.cycleActionBarColor(player, defaults)).isEqualTo(PluginConfig.ActionBarColor.GREEN);
		verify(pdc).set(ACTIONBAR_COLOR, PersistentDataType.STRING, "GREEN");
	}
}
