package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.UnsafeValues;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchItemTest {

	private static final NamespacedKey ID_KEY = NamespacedKey.fromString("stopwatch:is_stopwatch");
	private static final NamespacedKey ACTIVE_KEY = NamespacedKey.fromString("stopwatch:is_active");
	private static final NamespacedKey UNIQUE_ID_KEY = NamespacedKey.fromString("stopwatch:stopwatch_unique_id");
	private static final NamespacedKey LORE_SIG_KEY = NamespacedKey.fromString("stopwatch:lore_sig");
	private static final NamespacedKey MODEL_KEY = NamespacedKey.minecraft("stopwatch");

	@Mock
	private Logger logger;

	@Mock
	private LocaleManager localeManager;

	private StopwatchItem stopwatchItem;

	@BeforeEach
	void setUp() {
		stopwatchItem = new StopwatchItem(ID_KEY, ACTIVE_KEY, UNIQUE_ID_KEY, LORE_SIG_KEY);
	}

	@Test
	@SuppressWarnings("deprecation")
	void create_validItemFactory_createsClockWithAppliedMeta() {
		// Given
		PluginConfig config = configWith(Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK, 1);
		ItemFactory itemFactory = mock(ItemFactory.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(itemFactory.getItemMeta(Material.CLOCK)).thenReturn(meta);
		when(itemFactory.isApplicable(meta, Material.CLOCK)).thenReturn(true);
		when(itemFactory.asMetaFor(meta, Material.CLOCK)).thenReturn(meta);
		when(itemFactory.updateMaterial(meta, Material.CLOCK)).thenReturn(Material.CLOCK);
		when(meta.clone()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		stubLoreLocaleStrings("Stopwatch");
		stubLoreLocaleComponents();

		// When
		ItemStack actual;
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			actual = stopwatchItem.create(localeManager, config, MODEL_KEY);
		}

		// Then
		assertThat(actual.getType()).isEqualTo(Material.CLOCK);
		verify(meta).setCustomModelData(StopwatchItem.IDLE_MODEL_DATA);
		verify(pdc).set(ID_KEY, PersistentDataType.BYTE, (byte) 1);
		verify(pdc).set(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 0);
	}

	@Test
	void create_itemFactoryReturnsNullMeta_returnsPlainClockWithoutThrowing() {
		// Given
		PluginConfig config = configWith(Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK, 1);
		ItemFactory itemFactory = mock(ItemFactory.class);
		when(itemFactory.getItemMeta(Material.CLOCK)).thenReturn(null);

		// When
		ItemStack actual;
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			actual = stopwatchItem.create(localeManager, config, MODEL_KEY);
		}

		// Then
		assertThat(actual.getType()).isEqualTo(Material.CLOCK);
	}

	@Test
	void buildLore_customBlocksAndDepthOne_usesTranslatableBlockComponentsAndDepthLine() {
		// Given
		PluginConfig config = configWith(Material.GOLD_BLOCK, Material.IRON_BLOCK, 1);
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
		when(localeManager.getComponent("lore.text-4"))
			.thenReturn(Component.text("Hold in main hand").decoration(TextDecoration.ITALIC, true));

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
		assertThat(actualLore.get(4).decoration(TextDecoration.ITALIC)).isEqualTo(TextDecoration.State.TRUE);
	}

	@Test
	void buildLore_multipleStartAndFinishBlocks_joinsBlockTranslationsWithComma() {
		// Given
		Set<Material> startBlocks = new LinkedHashSet<>(List.of(Material.GOLD_BLOCK, Material.LAPIS_BLOCK));
		Set<Material> finishBlocks = new LinkedHashSet<>(List.of(Material.IRON_BLOCK, Material.EMERALD_BLOCK));
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO, "en", startBlocks, finishBlocks, 1,
			true, true, 2, 32, "minecraft", true, 0.25f, 8L, true,
			PluginConfig.TimeFormat.FULL, PluginConfig.ActionBarColor.GREEN
		);
		when(localeManager.getComponent(eq("lore.text-1"), anyMap())).thenReturn(Component.text("depth"));
		when(localeManager.getComponent(eq("lore.text-2"), anyMap()))
			.thenAnswer(inv -> {
				Map<String, Component> map = inv.getArgument(1);
				return map.get("%start_block%");
			});
		when(localeManager.getComponent(eq("lore.text-3"), anyMap()))
			.thenAnswer(inv -> {
				Map<String, Component> map = inv.getArgument(1);
				return map.get("%finish_block%");
			});
		when(localeManager.getComponent("lore.text-4")).thenReturn(Component.text("main hand"));

		// When
		List<Component> actualLore = stopwatchItem.buildLore(localeManager, config);

		// Then
		assertThat(containsTranslationKey(actualLore.get(1), "block.minecraft.gold_block")).isTrue();
		assertThat(containsTranslationKey(actualLore.get(1), "block.minecraft.lapis_block")).isTrue();
		assertThat(PlainTextComponentSerializer.plainText().serialize(actualLore.get(1))).contains(", ");
		assertThat(containsTranslationKey(actualLore.get(2), "block.minecraft.iron_block")).isTrue();
		assertThat(containsTranslationKey(actualLore.get(2), "block.minecraft.emerald_block")).isTrue();
	}

	@Test
	void buildLore_depthZero_usesDirectStandingLoreKey() {
		// Given
		PluginConfig config = configWith(Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK, 0);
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
	void applyMeta_validConfig_setsComponentNameLoreModelDataPdcKeysAndSignature() {
		// Given
		PluginConfig config = configWith(Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK, 1);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		stubLoreLocaleStrings("Stopwatch");
		stubLoreLocaleComponents();

		// When
		stopwatchItem.applyMeta(meta, localeManager, config, MODEL_KEY);

		// Then
		String expectedSignature = StopwatchItem.loreSignature(localeManager, config, MODEL_KEY);
		ArgumentCaptor<Component> nameCaptor = ArgumentCaptor.forClass(Component.class);
		verify(meta).displayName(nameCaptor.capture());
		assertThat(nameCaptor.getValue().decoration(TextDecoration.ITALIC)).isEqualTo(TextDecoration.State.FALSE);
		verify(meta).setCustomModelData(StopwatchItem.IDLE_MODEL_DATA);
		verify(pdc).set(ID_KEY, PersistentDataType.BYTE, (byte) 1);
		verify(pdc).set(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 0);
		verify(pdc).set(LORE_SIG_KEY, PersistentDataType.STRING, expectedSignature);
	}

	@Test
	void applyMeta_displayNameWithExplicitItalic_preservesItalicDecoration() {
		// Given
		PluginConfig config = configWith(Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK, 1);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		stubLoreLocaleStrings("Stopwatch");
		stubLoreLocaleComponents();
		when(localeManager.getComponent("lore.name"))
			.thenReturn(Component.text("Stopwatch").decoration(TextDecoration.ITALIC, true));

		// When
		stopwatchItem.applyMeta(meta, localeManager, config, MODEL_KEY);

		// Then
		ArgumentCaptor<Component> nameCaptor = ArgumentCaptor.forClass(Component.class);
		verify(meta).displayName(nameCaptor.capture());
		assertThat(nameCaptor.getValue().decoration(TextDecoration.ITALIC)).isEqualTo(TextDecoration.State.TRUE);
	}

	@Test
	void refreshIfOutdated_clockWithNullMeta_returnsFalseWithoutUpdating() {
		// Given
		PluginConfig config = configWith(Material.GOLD_BLOCK, Material.IRON_BLOCK, 1);
		ItemStack clock = mock(ItemStack.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(null);

		// When
		boolean actual = stopwatchItem.refreshIfOutdated(clock, localeManager, config, MODEL_KEY);

		// Then
		assertThat(actual).isFalse();
		verify(clock, times(1)).getItemMeta();
		verify(clock, never()).setItemMeta(any());
	}

	@Test
	void refreshIfOutdated_clockWithoutIdKey_returnsFalseReadingMetaOnce() {
		// Given
		PluginConfig config = configWith(Material.GOLD_BLOCK, Material.IRON_BLOCK, 1);
		ItemStack clock = mockClock(false);

		// When
		boolean actual = stopwatchItem.refreshIfOutdated(clock, localeManager, config, MODEL_KEY);

		// Then
		assertThat(actual).isFalse();
		verify(clock, times(1)).getItemMeta();
		verify(clock, never()).setItemMeta(any());
	}

	@Test
	void refreshIfOutdated_nonStopwatchItem_returnsFalseWithoutTouchingMeta() {
		// Given
		PluginConfig config = configWith(Material.GOLD_BLOCK, Material.IRON_BLOCK, 1);
		ItemStack stone = mock(ItemStack.class);
		when(stone.getType()).thenReturn(Material.STONE);

		// When
		boolean actual = stopwatchItem.refreshIfOutdated(stone, localeManager, config, MODEL_KEY);

		// Then
		assertThat(actual).isFalse();
		verify(stone, never()).setItemMeta(any());
	}

	@Test
	void refreshIfOutdated_matchingSignature_returnsFalseWithoutRewritingMeta() {
		// Given
		PluginConfig config = configWith(Material.GOLD_BLOCK, Material.IRON_BLOCK, 1);
		stubLoreLocaleStrings("Stopwatch");
		String currentSig = StopwatchItem.loreSignature(localeManager, config, MODEL_KEY);

		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.get(LORE_SIG_KEY, PersistentDataType.STRING)).thenReturn(currentSig);

		// When
		boolean actual = stopwatchItem.refreshIfOutdated(clock, localeManager, config, MODEL_KEY);

		// Then
		assertThat(actual).isFalse();
		verify(meta, never()).lore(anyList());
		verify(clock, never()).setItemMeta(any());
	}

	@Test
	void refreshIfOutdated_outdatedSignature_updatesDisplayNameLoreModelDataAndSignatureWithoutTouchingActiveOrUniqueId() {
		// Given
		PluginConfig config = configWith(Material.GOLD_BLOCK, Material.IRON_BLOCK, 1);
		stubLoreLocaleStrings("Stopwatch");
		stubLoreLocaleComponents();
		String expectedSig = StopwatchItem.loreSignature(localeManager, config, MODEL_KEY);

		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.get(LORE_SIG_KEY, PersistentDataType.STRING)).thenReturn("DIAMOND_BLOCK:EMERALD_BLOCK:1:en:minecraft:stopwatch:0");
		when(pdc.has(ACTIVE_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.getOrDefault(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 0)).thenReturn((byte) 0);

		// When
		boolean actual = stopwatchItem.refreshIfOutdated(clock, localeManager, config, MODEL_KEY);

		// Then
		assertThat(actual).isTrue();
		ArgumentCaptor<Component> nameCaptor = ArgumentCaptor.forClass(Component.class);
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<Component>> loreCaptor = ArgumentCaptor.forClass(List.class);
		verify(meta).displayName(nameCaptor.capture());
		verify(meta).lore(loreCaptor.capture());
		assertThat(PlainTextComponentSerializer.plainText().serialize(nameCaptor.getValue())).isEqualTo("Stopwatch");
		assertThat(loreCaptor.getValue()).hasSize(5);
		verify(meta).setCustomModelData(StopwatchItem.IDLE_MODEL_DATA);
		verify(pdc).set(LORE_SIG_KEY, PersistentDataType.STRING, expectedSig);
		verify(clock, times(1)).getItemMeta();
		verify(clock).setItemMeta(meta);
		verify(pdc, never()).set(eq(ACTIVE_KEY), any(), any());
		verify(pdc, never()).set(eq(UNIQUE_ID_KEY), any(), any());
	}

	@Test
	void refreshIfOutdated_activeStopwatchWithOutdatedSignature_preservesActiveModelData() {
		// Given
		PluginConfig config = configWith(Material.GOLD_BLOCK, Material.IRON_BLOCK, 1);
		stubLoreLocaleStrings("Stopwatch");
		stubLoreLocaleComponents();

		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.get(LORE_SIG_KEY, PersistentDataType.STRING)).thenReturn("legacy-sig");
		when(pdc.has(ACTIVE_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.getOrDefault(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 0)).thenReturn((byte) 1);

		// When
		boolean actual = stopwatchItem.refreshIfOutdated(clock, localeManager, config, MODEL_KEY);

		// Then
		assertThat(actual).isTrue();
		verify(meta).setCustomModelData(StopwatchItem.ACTIVE_MODEL_DATA);
		verify(clock).setItemMeta(meta);
	}

	@Test
	void refreshIfOutdated_legacyActiveStopwatchWithoutActiveKey_migratesToCurrentActiveModelData() {
		// Given
		PluginConfig config = configWith(Material.GOLD_BLOCK, Material.IRON_BLOCK, 1);
		stubLoreLocaleStrings("Stopwatch");
		stubLoreLocaleComponents();

		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(pdc.get(LORE_SIG_KEY, PersistentDataType.STRING)).thenReturn(null);
		when(pdc.has(ACTIVE_KEY, PersistentDataType.BYTE)).thenReturn(false);
		when(meta.hasCustomModelData()).thenReturn(true);
		when(meta.getCustomModelData()).thenReturn(2);

		// When
		boolean actual = stopwatchItem.refreshIfOutdated(clock, localeManager, config, MODEL_KEY);

		// Then
		assertThat(actual).isTrue();
		verify(meta).setCustomModelData(StopwatchItem.ACTIVE_MODEL_DATA);
		verify(clock).setItemMeta(meta);
	}

	@Test
	void loreSignature_localeTextOrDepthOrCustomModelKeyChanged_producesDifferentSignatures() {
		// Given
		PluginConfig depthOne = configWith(Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK, 1);
		PluginConfig depthZero = configWith(Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK, 0);
		NamespacedKey customModelKey = NamespacedKey.fromString("itemsadder:stopwatch");
		stubLoreLocaleStrings("Stopwatch");
		when(localeManager.getString("lore.text-1-direct")).thenReturn("Direct");

		String baseSig = StopwatchItem.loreSignature(localeManager, depthOne, MODEL_KEY);
		String nullModelSig = StopwatchItem.loreSignature(localeManager, depthOne, null);
		String customModelSig = StopwatchItem.loreSignature(localeManager, depthOne, customModelKey);
		String depthZeroSig = StopwatchItem.loreSignature(localeManager, depthZero, MODEL_KEY);

		// When
		stubLoreLocaleStrings("Super Stopwatch");
		String renamedSig = StopwatchItem.loreSignature(localeManager, depthOne, MODEL_KEY);

		// Then
		assertThat(nullModelSig).isEqualTo(baseSig);
		assertThat(customModelSig).isNotEqualTo(baseSig);
		assertThat(depthZeroSig).isNotEqualTo(baseSig);
		assertThat(renamedSig).isNotEqualTo(baseSig);
	}

	@Test
	void loreSignature_startFinishBlocksOrDefaultLocaleChanged_producesDifferentSignatures() {
		// Given
		PluginConfig base = configWith(Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK, 1);
		PluginConfig differentStart = configWith(Material.GOLD_BLOCK, Material.EMERALD_BLOCK, 1);
		PluginConfig differentFinish = configWith(Material.DIAMOND_BLOCK, Material.IRON_BLOCK, 1);
		PluginConfig differentLocale = new PluginConfig(
			PluginConfig.LocaleMode.AUTO, "ru", Set.of(Material.DIAMOND_BLOCK), Set.of(Material.EMERALD_BLOCK), 1,
			true, true, 2, 32, "minecraft", true, 0.25f, 8L, true,
			PluginConfig.TimeFormat.FULL, PluginConfig.ActionBarColor.GREEN
		);
		stubLoreLocaleStrings("Stopwatch");

		// When
		String baseSig = StopwatchItem.loreSignature(localeManager, base, MODEL_KEY);
		String startSig = StopwatchItem.loreSignature(localeManager, differentStart, MODEL_KEY);
		String finishSig = StopwatchItem.loreSignature(localeManager, differentFinish, MODEL_KEY);
		String localeSig = StopwatchItem.loreSignature(localeManager, differentLocale, MODEL_KEY);

		// Then
		assertThat(startSig).isNotEqualTo(baseSig);
		assertThat(finishSig).isNotEqualTo(baseSig);
		assertThat(localeSig).isNotEqualTo(baseSig);
	}

	@Test
	void refreshInventory_nullInventory_doesNothing() {
		PluginConfig config = configWith(Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK, 1);

		stopwatchItem.refreshInventory(null, localeManager, config, MODEL_KEY);

		verifyNoInteractions(localeManager);
	}

	@Test
	void refreshInventory_mixedContents_refreshesOnlyOutdatedStopwatches() {
		// Given
		PluginConfig config = configWith(Material.GOLD_BLOCK, Material.IRON_BLOCK, 1);
		stubLoreLocaleStrings("Stopwatch");
		stubLoreLocaleComponents();
		String currentSig = StopwatchItem.loreSignature(localeManager, config, MODEL_KEY);

		ItemStack stone = mock(ItemStack.class);
		when(stone.getType()).thenReturn(Material.STONE);

		ItemStack freshStopwatch = mock(ItemStack.class);
		ItemMeta freshMeta = mock(ItemMeta.class);
		PersistentDataContainer freshPdc = mock(PersistentDataContainer.class);
		when(freshStopwatch.getType()).thenReturn(Material.CLOCK);
		when(freshStopwatch.hasItemMeta()).thenReturn(true);
		when(freshStopwatch.getItemMeta()).thenReturn(freshMeta);
		when(freshMeta.getPersistentDataContainer()).thenReturn(freshPdc);
		when(freshPdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(freshPdc.get(LORE_SIG_KEY, PersistentDataType.STRING)).thenReturn(currentSig);

		ItemStack outdatedStopwatch = mock(ItemStack.class);
		ItemMeta outdatedMeta = mock(ItemMeta.class);
		PersistentDataContainer outdatedPdc = mock(PersistentDataContainer.class);
		when(outdatedStopwatch.getType()).thenReturn(Material.CLOCK);
		when(outdatedStopwatch.hasItemMeta()).thenReturn(true);
		when(outdatedStopwatch.getItemMeta()).thenReturn(outdatedMeta);
		when(outdatedMeta.getPersistentDataContainer()).thenReturn(outdatedPdc);
		when(outdatedPdc.has(ID_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(outdatedPdc.get(LORE_SIG_KEY, PersistentDataType.STRING)).thenReturn(null);

		Inventory inventory = mock(Inventory.class);
		when(inventory.getContents()).thenReturn(new ItemStack[] { null, stone, freshStopwatch, outdatedStopwatch });

		// When
		stopwatchItem.refreshInventory(inventory, localeManager, config, MODEL_KEY);

		// Then
		verify(freshStopwatch, never()).setItemMeta(any());
		verify(outdatedStopwatch).setItemMeta(outdatedMeta);
		verify(inventory).setItem(3, outdatedStopwatch);
		verify(inventory, never()).setItem(eq(2), any());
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
	void isStopwatch_clockWithoutItemMeta_returnsFalse() {
		ItemStack clock = mock(ItemStack.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(false);

		assertThat(stopwatchItem.isStopwatch(clock)).isFalse();
	}

	@Test
	void isStopwatch_clockWithNullMeta_returnsFalse() {
		ItemStack clock = mock(ItemStack.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(null);

		assertThat(stopwatchItem.isStopwatch(clock)).isFalse();
	}

	@Test
	void isStopwatch_clockWithoutIdKey_returnsFalse() {
		ItemStack clock = mockClock(false);

		assertThat(stopwatchItem.isStopwatch(clock)).isFalse();
	}

	@Test
	void isStopwatch_clockWithIdKey_returnsTrue() {
		ItemStack clock = mockClock(true);

		assertThat(stopwatchItem.isStopwatch(clock)).isTrue();
	}

	@Test
	void isActive_nonStopwatchItem_returnsFalse() {
		ItemStack stick = mock(ItemStack.class);
		when(stick.getType()).thenReturn(Material.STICK);

		assertThat(stopwatchItem.isActive(null)).isFalse();
		assertThat(stopwatchItem.isActive(stick)).isFalse();
	}

	@Test
	void getState_activeIdleAndNonStopwatchItems_returnsExpectedStateReadingMetaOnce() {
		ItemStack activeClock = mockClockWithActiveFlag((byte) 1);
		ItemStack idleClock = mockClockWithActiveFlag((byte) 0);
		ItemStack plainClock = mockClock(false);

		assertThat(stopwatchItem.getState(activeClock)).isEqualTo(StopwatchItem.State.ACTIVE);
		assertThat(stopwatchItem.getState(idleClock)).isEqualTo(StopwatchItem.State.IDLE);
		assertThat(stopwatchItem.getState(plainClock)).isEqualTo(StopwatchItem.State.NONE);
		assertThat(stopwatchItem.getState(null)).isEqualTo(StopwatchItem.State.NONE);
		verify(activeClock, times(1)).getItemMeta();
		verify(idleClock, times(1)).getItemMeta();
		verify(plainClock, times(1)).getItemMeta();
	}

	@Test
	void isActive_clockWithNullMeta_returnsFalseReadingMetaOnce() {
		ItemStack clock = mock(ItemStack.class);
		when(clock.getType()).thenReturn(Material.CLOCK);
		when(clock.hasItemMeta()).thenReturn(true);
		when(clock.getItemMeta()).thenReturn(null);

		assertThat(stopwatchItem.isActive(clock)).isFalse();
		verify(clock, times(1)).getItemMeta();
	}

	@Test
	void isActive_pdcActiveFlagSetToNonOneByte_returnsFalse() {
		ItemStack clock = mockClockWithActiveFlag((byte) 2);

		assertThat(stopwatchItem.isActive(clock)).isFalse();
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
	void isActive_legacyItemWithoutActiveKeyAndCurrentActiveModelData_returnsTrue() {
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
		when(meta.getCustomModelData()).thenReturn(StopwatchItem.ACTIVE_MODEL_DATA);

		assertThat(stopwatchItem.isActive(clock)).isTrue();
	}

	@Test
	void isActive_legacyItemWithoutActiveKeyAndModelDataOne_returnsFalse() {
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
		when(meta.getCustomModelData()).thenReturn(1);

		assertThat(stopwatchItem.isActive(clock)).isFalse();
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
	void setActive_nullItemOrNullMeta_doesNothing() {
		ItemStack itemWithNullMeta = mock(ItemStack.class);
		when(itemWithNullMeta.getItemMeta()).thenReturn(null);

		stopwatchItem.setActive(null, true);
		stopwatchItem.setActive(itemWithNullMeta, true);

		verify(itemWithNullMeta, never()).setItemMeta(any());
	}

	@Test
	void setActive_true_setsActivePdcAndActiveModelData() {
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);

		stopwatchItem.setActive(clock, true);

		verify(pdc).set(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 1);
		verify(meta).setCustomModelData(StopwatchItem.ACTIVE_MODEL_DATA);
		verify(clock).setItemMeta(meta);
	}

	@Test
	void setActive_false_setsIdlePdcAndIdleModelData() {
		ItemStack clock = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(clock.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);

		stopwatchItem.setActive(clock, false);

		verify(pdc).set(ACTIVE_KEY, PersistentDataType.BYTE, (byte) 0);
		verify(meta).setCustomModelData(StopwatchItem.IDLE_MODEL_DATA);
		verify(clock).setItemMeta(meta);
	}

	@Test
	void assignUniqueId_nullItemOrNullMeta_doesNothing() {
		ItemStack itemWithNullMeta = mock(ItemStack.class);
		when(itemWithNullMeta.getItemMeta()).thenReturn(null);

		stopwatchItem.assignUniqueId(null);
		stopwatchItem.assignUniqueId(itemWithNullMeta);

		verify(itemWithNullMeta, never()).setItemMeta(any());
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
	void resolveModelKey_validNamespaceWithMultipleTrailingColons_normalizesAndReturnsKey() {
		NamespacedKey actual = StopwatchItem.resolveModelKey("  ItemsAdder::: ", logger);

		assertThat(actual).isEqualTo(NamespacedKey.fromString("itemsadder:stopwatch"));
	}

	@Test
	void resolveModelKey_invalidNamespace_logsWarningAndFallsBackToMinecraft() {
		NamespacedKey actual = StopwatchItem.resolveModelKey("bad space!", logger);

		assertThat(actual).isEqualTo(NamespacedKey.minecraft("stopwatch"));
		verify(logger).warning("Invalid resource-pack-manager 'bad space!'. Falling back to 'minecraft'.");
	}

	@Test
	void resolveModelKey_invalidNamespaceWithNullLogger_fallsBackWithoutThrowing() {
		NamespacedKey actual = StopwatchItem.resolveModelKey("bad space!", null);

		assertThat(actual).isEqualTo(NamespacedKey.minecraft("stopwatch"));
	}

	@Test
	void resolveModelKey_nullOrBlankNamespace_returnsMinecraftKeyWithoutWarning() {
		assertThat(StopwatchItem.resolveModelKey(null, logger)).isEqualTo(NamespacedKey.minecraft("stopwatch"));
		assertThat(StopwatchItem.resolveModelKey("   ", logger)).isEqualTo(NamespacedKey.minecraft("stopwatch"));
		assertThat(StopwatchItem.resolveModelKey(":::", logger)).isEqualTo(NamespacedKey.minecraft("stopwatch"));
		verifyNoInteractions(logger);
	}

	@Test
	@SuppressWarnings("deprecation")
	void blockTranslation_liveServerWithWallVariant_usesServerTranslationKey() {
		Server server = mock(Server.class);
		UnsafeValues unsafe = mock(UnsafeValues.class);
		when(unsafe.getTranslationKey(Material.WALL_TORCH)).thenReturn("block.minecraft.torch");

		Component actual;
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getServer).thenReturn(server);
			bukkit.when(Bukkit::getUnsafe).thenReturn(unsafe);
			actual = StopwatchItem.blockTranslation(Material.WALL_TORCH);
		}

		assertThat(containsTranslationKey(actual, "block.minecraft.torch")).isTrue();
	}

	@Test
	void blockTranslation_liveServerThrowingException_fallsBackToRegistryKey() {
		Server server = mock(Server.class);

		Component actual;
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getServer).thenReturn(server);
			bukkit.when(Bukkit::getUnsafe).thenReturn(null);
			actual = StopwatchItem.blockTranslation(Material.DIAMOND_BLOCK);
		}

		assertThat(containsTranslationKey(actual, "block.minecraft.diamond_block")).isTrue();
	}

	@Test
	void effectiveItemModel_nullOrMinecraftNamespace_returnsNull() {
		assertThat(StopwatchItem.effectiveItemModel(null)).isNull();
		assertThat(StopwatchItem.effectiveItemModel(NamespacedKey.minecraft("stopwatch"))).isNull();
	}

	@Test
	void effectiveItemModel_customNamespace_returnsModelKey() {
		NamespacedKey custom = NamespacedKey.fromString("itemsadder:stopwatch");

		assertThat(StopwatchItem.effectiveItemModel(custom)).isEqualTo(custom);
	}

	@Test
	void applyItemModel_nullModelKey_doesNothing() {
		ItemMeta meta = mock(ItemMeta.class);

		StopwatchItem.applyItemModel(meta, null);

		verifyNoInteractions(meta);
	}

	private PluginConfig configWith(Material start, Material finish, int depth) {
		return new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Set.of(start),
			Set.of(finish),
			depth,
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

	private void stubLoreLocaleStrings(String name) {
		when(localeManager.getString("lore.name")).thenReturn(name);
		when(localeManager.getString("lore.text-1")).thenReturn("Depth %depth%");
		when(localeManager.getString("lore.text-2")).thenReturn("%start_block% - Start");
		when(localeManager.getString("lore.text-3")).thenReturn("%finish_block% - Finish");
		when(localeManager.getString("lore.text-4")).thenReturn("Main hand");
	}

	private void stubLoreLocaleComponents() {
		when(localeManager.getComponent("lore.name")).thenReturn(Component.text("Stopwatch"));
		when(localeManager.getComponent(eq("lore.text-1"), anyMap())).thenReturn(Component.text("depth"));
		when(localeManager.getComponent(eq("lore.text-2"), anyMap())).thenReturn(Component.text("start"));
		when(localeManager.getComponent(eq("lore.text-3"), anyMap())).thenReturn(Component.text("finish"));
		when(localeManager.getComponent("lore.text-4")).thenReturn(Component.text("main hand"));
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
