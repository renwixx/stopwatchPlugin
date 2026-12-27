package org.renwixx.stopwatch;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchItemTest {

	private static final NamespacedKey ID_KEY = NamespacedKey.fromString("stopwatch:is_stopwatch");
	private static final NamespacedKey ACTIVE_KEY = NamespacedKey.fromString("stopwatch:is_active");
	private static final NamespacedKey UNIQUE_ID_KEY = NamespacedKey.fromString("stopwatch:stopwatch_unique_id");

	@Mock
	private Logger logger;

	private StopwatchItem stopwatchItem;

	@BeforeEach
	void setUp() {
		stopwatchItem = new StopwatchItem(ID_KEY, ACTIVE_KEY, UNIQUE_ID_KEY);
	}

	@Test
	void isStopwatch_nullItem_returnsFalse() {
		// When
		boolean actual = stopwatchItem.isStopwatch(null);

		// Then
		assertThat(actual).isFalse();
	}

	@Test
	void isStopwatch_nonClockMaterial_returnsFalse() {
		// Given
		ItemStack stick = mock(ItemStack.class);
		when(stick.getType()).thenReturn(Material.STICK);

		// When
		boolean actual = stopwatchItem.isStopwatch(stick);

		// Then
		assertThat(actual).isFalse();
	}

	@Test
	void isStopwatch_clockWithIdKey_returnsTrue() {
		// Given
		ItemStack clock = mockClock(true);

		// When
		boolean actual = stopwatchItem.isStopwatch(clock);

		// Then
		assertThat(actual).isTrue();
	}

	@Test
	void isActive_pdcActiveFlagSetToOne_returnsTrue() {
		// Given
		ItemStack clock = mockClockWithActiveFlag((byte) 1);

		// When
		boolean actual = stopwatchItem.isActive(clock);

		// Then
		assertThat(actual).isTrue();
	}

	@Test
	void isActive_pdcActiveFlagSetToZero_returnsFalse() {
		// Given
		ItemStack clock = mockClockWithActiveFlag((byte) 0);

		// When
		boolean actual = stopwatchItem.isActive(clock);

		// Then
		assertThat(actual).isFalse();
	}

	@Test
	void isActive_legacyItemWithoutActiveKeyAndModelDataTwo_returnsTrue() {
		// Given
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.has(ACTIVE_KEY, PersistentDataType.BYTE)).thenReturn(false);
		when(meta.hasCustomModelData()).thenReturn(true);
		when(meta.getCustomModelData()).thenReturn(2);

		// When
		boolean actual = stopwatchItem.isActive(clock);

		// Then
		assertThat(actual).isTrue();
	}

	@Test
	void isActive_legacyItemWithoutActiveKeyAndNoCustomModelData_returnsFalseWithoutThrowing() {
		// Given
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.has(ACTIVE_KEY, PersistentDataType.BYTE)).thenReturn(false);
		when(meta.hasCustomModelData()).thenReturn(false);

		// When
		boolean actual = stopwatchItem.isActive(clock);

		// Then
		assertThat(actual).isFalse();
	}

	@Test
	void setActive_true_setsActivePdcAndModelDataTwo() {
		// Given
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);

		// When
		stopwatchItem.setActive(clock, true);

		// Then
		verify(pdc).set(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 1);
		verify(meta).setCustomModelData(2);
		verify(clock).setItemMeta(meta);
	}

	@Test
	void setActive_false_setsIdlePdcAndModelDataOne() {
		// Given
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);

		// When
		stopwatchItem.setActive(clock, false);

		// Then
		verify(pdc).set(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 0);
		verify(meta).setCustomModelData(1);
		verify(clock).setItemMeta(meta);
	}

	@Test
	void assignUniqueId_validItem_storesValidUuidInPdc() {
		// Given
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		ArgumentCaptor<String> uuidCaptor = ArgumentCaptor.forClass(String.class);

		// When
		stopwatchItem.assignUniqueId(clock);

		// Then
		verify(pdc).set(eq(UNIQUE_ID_KEY), eq(PersistentDataType.STRING), uuidCaptor.capture());
		verify(clock).setItemMeta(meta);
		assertThat(UUID.fromString(uuidCaptor.getValue())).isNotNull();
	}

	@Test
	void resolveModelKey_validNamespaceWithTrailingColon_normalizesAndReturnsKey() {
		// When
		NamespacedKey actual = StopwatchItem.resolveModelKey("  ItemsAdder: ", logger);

		// Then
		assertThat(actual).isEqualTo(NamespacedKey.fromString("itemsadder:stopwatch"));
	}

	@Test
	void resolveModelKey_invalidNamespace_logsWarningAndFallsBackToMinecraft() {
		// When
		NamespacedKey actual = StopwatchItem.resolveModelKey("bad space!", logger);

		// Then
		assertThat(actual).isEqualTo(NamespacedKey.minecraft("stopwatch"));
		verify(logger).warning("Invalid resource-pack-manager 'bad space!'. Falling back to 'minecraft'.");
	}

	@Test
	void resolveModelKey_blankNamespace_returnsMinecraftKey() {
		// When
		NamespacedKey actual = StopwatchItem.resolveModelKey("   ", logger);

		// Then
		assertThat(actual).isEqualTo(NamespacedKey.minecraft("stopwatch"));
	}

	private ItemStack mockClock(boolean hasIdKey) {
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(hasIdKey);

		return clock;
	}

	private ItemStack mockClockWithActiveFlag(byte flag) {
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.has(ACTIVE_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.getOrDefault(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 0)).thenReturn(flag);

		return clock;
	}
}
