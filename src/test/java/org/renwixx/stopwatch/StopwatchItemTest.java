package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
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

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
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

	@Mock
	private LocaleManager localeManager;

	private StopwatchItem stopwatchItem;

	@BeforeEach
	void setUp() {
		stopwatchItem = new StopwatchItem(ID_KEY, ACTIVE_KEY, UNIQUE_ID_KEY);
	}

	@Test
	void buildLore_customBlocksAndDepthOne_usesTranslatableBlockComponentsAndDepthLine() {
		// Given
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Material.GOLD_BLOCK,
			Material.IRON_BLOCK,
			1,
			2,
			32,
			"minecraft"
		);
		when(localeManager.getComponent(eq("lore.text-1"), anyMap()))
			.thenAnswer(inv -> {
				Map<String, Component> map = inv.getArgument(1);
				return Component.text("Depth: ").append(map.get("%depth%"));
			});
		when(localeManager.getComponent(eq("lore.text-2"), anyMap()))
			.thenAnswer(inv -> {
				Map<String, Component> map = inv.getArgument(1);
				return map.get("%start_block%").append(Component.text(" - Start"));
			});
		when(localeManager.getComponent(eq("lore.text-3"), anyMap()))
			.thenAnswer(inv -> {
				Map<String, Component> map = inv.getArgument(1);
				return map.get("%finish_block%").append(Component.text(" - Finish"));
			});
		when(localeManager.getComponent("lore.text-4")).thenReturn(Component.text("Hold in main hand"));

		// When
		List<Component> actualLore = stopwatchItem.buildLore(localeManager, config);

		// Then
		assertThat(actualLore).hasSize(5);
		assertThat(PlainTextComponentSerializer.plainText().serialize(actualLore.get(0))).isEqualTo("Depth: 1");
		assertThat(containsTranslationKey(actualLore.get(1), "block.minecraft.gold_block")).isTrue();
		assertThat(containsTranslationKey(actualLore.get(2), "block.minecraft.iron_block")).isTrue();
		assertThat(actualLore.get(0).decoration(TextDecoration.ITALIC)).isEqualTo(TextDecoration.State.FALSE);
		assertThat(actualLore.get(1).decoration(TextDecoration.ITALIC)).isEqualTo(TextDecoration.State.FALSE);
		assertThat(actualLore.get(2).decoration(TextDecoration.ITALIC)).isEqualTo(TextDecoration.State.FALSE);
		assertThat(actualLore.get(4).decoration(TextDecoration.ITALIC)).isEqualTo(TextDecoration.State.FALSE);
	}

	@Test
	void buildLore_depthZero_usesDirectStandingLoreKey() {
		// Given
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Material.DIAMOND_BLOCK,
			Material.EMERALD_BLOCK,
			0,
			2,
			32,
			"minecraft"
		);
		when(localeManager.getComponent("lore.text-1-direct")).thenReturn(Component.text("Standing directly on:"));
		when(localeManager.getComponent(eq("lore.text-2"), anyMap())).thenReturn(Component.text("start"));
		when(localeManager.getComponent(eq("lore.text-3"), anyMap())).thenReturn(Component.text("finish"));
		when(localeManager.getComponent("lore.text-4")).thenReturn(Component.text("main hand"));

		// When
		List<Component> actualLore = stopwatchItem.buildLore(localeManager, config);

		// Then
		assertThat(PlainTextComponentSerializer.plainText().serialize(actualLore.get(0))).isEqualTo("Standing directly on:");
	}

	@Test
	void applyMeta_validConfig_setsComponentNameLoreModelDataAndPdcKeys() {
		// Given
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Material.DIAMOND_BLOCK,
			Material.EMERALD_BLOCK,
			1,
			2,
			32,
			"minecraft"
		);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(localeManager.getComponent("lore.name")).thenReturn(Component.text("Stopwatch"));
		when(localeManager.getComponent(eq("lore.text-1"), anyMap())).thenReturn(Component.text("depth"));
		when(localeManager.getComponent(eq("lore.text-2"), anyMap())).thenReturn(Component.text("start"));
		when(localeManager.getComponent(eq("lore.text-3"), anyMap())).thenReturn(Component.text("finish"));
		when(localeManager.getComponent("lore.text-4")).thenReturn(Component.text("main hand"));

		// When
		stopwatchItem.applyMeta(meta, localeManager, config, NamespacedKey.minecraft("stopwatch"));

		// Then
		ArgumentCaptor<Component> nameCaptor = ArgumentCaptor.forClass(Component.class);
		verify(meta).displayName(nameCaptor.capture());
		assertThat(nameCaptor.getValue().decoration(TextDecoration.ITALIC)).isEqualTo(TextDecoration.State.FALSE);
		verify(meta).setCustomModelData(1);
		verify(pdc).set(ID_KEY, PersistentDataType.BYTE, (byte) 1);
		verify(pdc).set(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 0);
	}

	@Test
	void isStopwatch_nullItem_returnsFalse() {
		assertThat(stopwatchItem.isStopwatch(null)).isFalse();
	}

	@Test
	void isStopwatch_nonClockMaterial_returnsFalse() {
		ItemStack stick = mock(ItemStack.class);
		when(stick.getType()).thenReturn(Material.STICK);

		assertThat(stopwatchItem.isStopwatch(stick)).isFalse();
	}

	@Test
	void isStopwatch_clockWithIdKey_returnsTrue() {
		ItemStack clock = mockClock(true);

		assertThat(stopwatchItem.isStopwatch(clock)).isTrue();
	}

	@Test
	void isActive_pdcActiveFlagSetToOne_returnsTrue() {
		ItemStack clock = mockClockWithActiveFlag((byte) 1);

		assertThat(stopwatchItem.isActive(clock)).isTrue();
	}

	@Test
	void isActive_pdcActiveFlagSetToZero_returnsFalse() {
		ItemStack clock = mockClockWithActiveFlag((byte) 0);

		assertThat(stopwatchItem.isActive(clock)).isFalse();
	}

	@Test
	void isActive_legacyItemWithoutActiveKeyAndModelDataTwo_returnsTrue() {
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

		assertThat(stopwatchItem.isActive(clock)).isTrue();
	}

	@Test
	void isActive_legacyItemWithoutActiveKeyAndNoCustomModelData_returnsFalseWithoutThrowing() {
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

		assertThat(stopwatchItem.isActive(clock)).isFalse();
	}

	@Test
	void setActive_true_setsActivePdcAndModelDataTwo() {
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);

		stopwatchItem.setActive(clock, true);

		verify(pdc).set(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 1);
		verify(meta).setCustomModelData(2);
		verify(clock).setItemMeta(meta);
	}

	@Test
	void setActive_false_setsIdlePdcAndModelDataOne() {
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);

		stopwatchItem.setActive(clock, false);

		verify(pdc).set(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 0);
		verify(meta).setCustomModelData(1);
		verify(clock).setItemMeta(meta);
	}

	@Test
	void assignUniqueId_validItem_storesValidUuidInPdc() {
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		ArgumentCaptor<String> uuidCaptor = ArgumentCaptor.forClass(String.class);

		stopwatchItem.assignUniqueId(clock);

		verify(pdc).set(eq(UNIQUE_ID_KEY), eq(PersistentDataType.STRING), uuidCaptor.capture());
		verify(clock).setItemMeta(meta);
		assertThat(UUID.fromString(uuidCaptor.getValue())).isNotNull();
	}

	@Test
	void resolveModelKey_validNamespaceWithTrailingColon_normalizesAndReturnsKey() {
		NamespacedKey actual = StopwatchItem.resolveModelKey("  ItemsAdder: ", logger);

		assertThat(actual).isEqualTo(NamespacedKey.fromString("itemsadder:stopwatch"));
	}

	@Test
	void resolveModelKey_invalidNamespace_logsWarningAndFallsBackToMinecraft() {
		NamespacedKey actual = StopwatchItem.resolveModelKey("bad space!", logger);

		assertThat(actual).isEqualTo(NamespacedKey.minecraft("stopwatch"));
		verify(logger).warning("Invalid resource-pack-manager 'bad space!'. Falling back to 'minecraft'.");
	}

	@Test
	void resolveModelKey_blankNamespace_returnsMinecraftKey() {
		NamespacedKey actual = StopwatchItem.resolveModelKey("   ", logger);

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
