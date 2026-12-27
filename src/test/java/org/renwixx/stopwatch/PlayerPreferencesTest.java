package org.renwixx.stopwatch;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
	void getters_noStoredValues_returnConfigDefaults() {
		assertThat(preferences.isTickSoundEnabled(player, defaults)).isTrue();
		assertThat(preferences.getTickSoundVolume(player, defaults)).isEqualTo(0.25f);
		assertThat(preferences.isActionBarEnabled(player, defaults)).isTrue();
		assertThat(preferences.getActionBarFormat(player, defaults)).isEqualTo(PluginConfig.TimeFormat.FULL);
		assertThat(preferences.getActionBarColor(player, defaults)).isEqualTo(PluginConfig.ActionBarColor.GREEN);
	}

	@Test
	void toggleTickSound_defaultEnabled_persistsZeroAndReturnsFalse() {
		when(pdc.get(SOUND_ENABLED, PersistentDataType.BYTE)).thenReturn(null);

		boolean actual = preferences.toggleTickSound(player, defaults);

		assertThat(actual).isFalse();
		verify(pdc).set(SOUND_ENABLED, PersistentDataType.BYTE, (byte) 0);
	}

	@Test
	void cycleTickSoundVolume_fromQuarter_advancesToHalfAndWrapsFromMax() {
		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(0.25f);
		float first = preferences.cycleTickSoundVolume(player, defaults);
		assertThat(first).isEqualTo(0.50f);
		verify(pdc).set(SOUND_VOLUME, PersistentDataType.FLOAT, 0.50f);

		when(pdc.get(SOUND_VOLUME, PersistentDataType.FLOAT)).thenReturn(1.00f);
		float wrapped = preferences.cycleTickSoundVolume(player, defaults);
		assertThat(wrapped).isEqualTo(0.15f);
		verify(pdc).set(SOUND_VOLUME, PersistentDataType.FLOAT, 0.15f);
	}

	@Test
	void toggleActionBar_storedDisabled_persistsOneAndReturnsTrue() {
		when(pdc.get(ACTIONBAR_ENABLED, PersistentDataType.BYTE)).thenReturn((byte) 0);

		boolean actual = preferences.toggleActionBar(player, defaults);

		assertThat(actual).isTrue();
		verify(pdc).set(ACTIONBAR_ENABLED, PersistentDataType.BYTE, (byte) 1);
	}

	@Test
	void cycleActionBarFormat_advancesToNextFormatAndPersists() {
		when(pdc.get(ACTIONBAR_FORMAT, PersistentDataType.STRING)).thenReturn("FULL");

		PluginConfig.TimeFormat actual = preferences.cycleActionBarFormat(player, defaults);

		assertThat(actual).isEqualTo(PluginConfig.TimeFormat.COMPACT);
		verify(pdc).set(ACTIONBAR_FORMAT, PersistentDataType.STRING, "COMPACT");
	}

	@Test
	void cycleActionBarColor_advancesToNextColorAndPersists() {
		when(pdc.get(ACTIONBAR_COLOR, PersistentDataType.STRING)).thenReturn("RED");

		PluginConfig.ActionBarColor actual = preferences.cycleActionBarColor(player, defaults);

		assertThat(actual).isEqualTo(PluginConfig.ActionBarColor.GREEN);
		verify(pdc).set(ACTIONBAR_COLOR, PersistentDataType.STRING, "GREEN");
	}
}
