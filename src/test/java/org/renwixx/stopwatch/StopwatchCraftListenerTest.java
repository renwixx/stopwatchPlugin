package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.Recipe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchCraftListenerTest {

	private static final NamespacedKey RECIPE_KEY = NamespacedKey.fromString("stopwatch:stopwatch_recipe");
	private static final NamespacedKey MODEL_KEY = NamespacedKey.minecraft("stopwatch");

	@Mock
	private StopwatchItem stopwatchItem;

	@Mock
	private LocaleManager localeManager;

	@Mock
	private Player player;

	@Mock
	private PlayerInventory playerInventory;

	private PluginConfig config;
	private StopwatchCraftListener listener;

	@BeforeEach
	void setUp() {
		config = PluginConfig.defaults();
		listener = new StopwatchCraftListener(stopwatchItem, localeManager, RECIPE_KEY, config, MODEL_KEY);
	}

	@Test
	void onPlayerJoin_recipeNotDiscovered_discoversRecipeAndRefreshesInventory() {
		// Given
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(player.hasDiscoveredRecipe(RECIPE_KEY)).thenReturn(false);
		when(player.getInventory()).thenReturn(playerInventory);
		PlayerJoinEvent event = new PlayerJoinEvent(player, Component.empty());

		// When
		listener.onPlayerJoin(event);

		// Then
		verify(player).discoverRecipe(RECIPE_KEY);
		verify(stopwatchItem).refreshInventory(playerInventory, localeManager, config, MODEL_KEY);
	}

	@Test
	void onPlayerJoin_recipeAlreadyDiscovered_refreshesInventoryWithoutDiscoveringAgain() {
		// Given
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(player.hasDiscoveredRecipe(RECIPE_KEY)).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		PlayerJoinEvent event = new PlayerJoinEvent(player, Component.empty());

		// When
		listener.onPlayerJoin(event);

		// Then
		verify(player, never()).discoverRecipe(any());
		verify(stopwatchItem).refreshInventory(playerInventory, localeManager, config, MODEL_KEY);
	}

	@Test
	void onPlayerJoin_withoutCraftPermission_doesNotDiscoverRecipe() {
		// Given
		when(player.hasPermission("stopwatch.craft")).thenReturn(false);
		when(player.getInventory()).thenReturn(playerInventory);
		PlayerJoinEvent event = new PlayerJoinEvent(player, Component.empty());

		// When
		listener.onPlayerJoin(event);

		// Then
		verify(player, never()).discoverRecipe(any());
		verify(stopwatchItem).refreshInventory(playerInventory, localeManager, config, MODEL_KEY);
	}

	@Test
	void onPlayerJoin_recipeDisabledInConfig_skipsDiscoveryAndStillRefreshesInventory() {
		// Given
		PluginConfig disabledRecipeConfig = configWithRecipeEnabled(false);
		listener.updateConfig(disabledRecipeConfig, MODEL_KEY);
		when(player.getInventory()).thenReturn(playerInventory);
		PlayerJoinEvent event = new PlayerJoinEvent(player, Component.empty());

		// When
		listener.onPlayerJoin(event);

		// Then
		verify(player, never()).discoverRecipe(any());
		verify(stopwatchItem).refreshInventory(playerInventory, localeManager, disabledRecipeConfig, MODEL_KEY);
	}

	@Test
	void onInventoryOpen_chestOpened_refreshesOpenedInventoryWithCurrentConfig() {
		// Given
		PluginConfig updatedConfig = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"ru",
			Set.of(Material.GOLD_BLOCK),
			Set.of(Material.IRON_BLOCK),
			0,
			true,
			true,
			2,
			32,
			"custom",
			true,
			0.25f,
			8L,
			true,
			PluginConfig.TimeFormat.FULL,
			PluginConfig.ActionBarColor.GREEN
		);
		NamespacedKey updatedModelKey = NamespacedKey.fromString("custom:stopwatch");
		listener.updateConfig(updatedConfig, updatedModelKey);

		Inventory chest = mock(Inventory.class);
		InventoryOpenEvent event = mock(InventoryOpenEvent.class);
		when(event.getInventory()).thenReturn(chest);

		// When
		listener.onInventoryOpen(event);

		// Then
		verify(stopwatchItem).refreshInventory(chest, localeManager, updatedConfig, updatedModelKey);
	}

	@Test
	void onEntityPickupItem_playerPicksUpItem_refreshesItemIfOutdated() {
		// Given
		ItemStack pickedStack = mock(ItemStack.class);
		Item itemEntity = mock(Item.class);
		when(itemEntity.getItemStack()).thenReturn(pickedStack);
		EntityPickupItemEvent event = new EntityPickupItemEvent(player, itemEntity, 0);

		// When
		listener.onEntityPickupItem(event);

		// Then
		verify(stopwatchItem).refreshIfOutdated(pickedStack, localeManager, config, MODEL_KEY);
	}

	@Test
	void onEntityPickupItem_nonPlayerEntityPicksUpItem_doesNothing() {
		// Given
		LivingEntity zombie = mock(LivingEntity.class);
		Item itemEntity = mock(Item.class);
		EntityPickupItemEvent event = new EntityPickupItemEvent(zombie, itemEntity, 0);

		// When
		listener.onEntityPickupItem(event);

		// Then
		verify(stopwatchItem, never()).refreshIfOutdated(any(), any(), any(), any());
	}

	@Test
	void onPrepareCraft_nullRecipe_doesNothing() {
		PrepareItemCraftEvent event = mock(PrepareItemCraftEvent.class);
		when(event.getRecipe()).thenReturn(null);

		listener.onPrepareCraft(event);

		verify(stopwatchItem, never()).isStopwatch(any());
		verify(event, never()).getInventory();
	}

	@Test
	void onPrepareCraft_nonStopwatchRecipe_doesNotModifyResult() {
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(false);
		PrepareItemCraftEvent event = mock(PrepareItemCraftEvent.class);
		when(event.getRecipe()).thenReturn(recipe);

		listener.onPrepareCraft(event);

		verify(stopwatchItem, never()).assignUniqueId(any());
		verify(event, never()).getInventory();
	}

	@Test
	void onPrepareCraft_stopwatchRecipeWithPermission_assignsUniqueIdAndUpdatesResult() {
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		InventoryView view = mock(InventoryView.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(view.getPlayer()).thenReturn(player);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		PrepareItemCraftEvent event = mock(PrepareItemCraftEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getView()).thenReturn(view);
		when(event.getInventory()).thenReturn(craftingInventory);

		listener.onPrepareCraft(event);

		verify(stopwatchItem).assignUniqueId(result);
		verify(craftingInventory).setResult(result);
	}

	@Test
	void onPrepareCraft_withoutCraftPermission_clearsResultAndDoesNotAssignUniqueId() {
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		InventoryView view = mock(InventoryView.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(view.getPlayer()).thenReturn(player);
		when(player.hasPermission("stopwatch.craft")).thenReturn(false);
		PrepareItemCraftEvent event = mock(PrepareItemCraftEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getView()).thenReturn(view);
		when(event.getInventory()).thenReturn(craftingInventory);

		listener.onPrepareCraft(event);

		verify(stopwatchItem, never()).assignUniqueId(any());
		verify(craftingInventory).setResult(null);
	}

	@Test
	void onPrepareCraft_recipeDisabledInConfig_clearsResultAndDoesNotAssignUniqueId() {
		listener.updateConfig(configWithRecipeEnabled(false), MODEL_KEY);
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		PrepareItemCraftEvent event = mock(PrepareItemCraftEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getInventory()).thenReturn(craftingInventory);

		listener.onPrepareCraft(event);

		verify(stopwatchItem, never()).assignUniqueId(any());
		verify(craftingInventory).setResult(null);
	}

	@Test
	void onCraftItem_shiftClickMultipleCrafts_cancelsVanillaAndCreatesUniqueItemsConsumingMatrix() {
		// Given: matrix has enough ingredients for 3 crafts, inventory has 2 empty slots -> crafts 2 unique items.
		ItemStack result = mock(ItemStack.class);
		ItemStack nextResult = mock(ItemStack.class);
		ItemStack copy1 = mock(ItemStack.class);
		ItemStack copy2 = mock(ItemStack.class);
		when(result.clone()).thenReturn(nextResult, copy1, copy2);

		ItemStack quartz = mockStack(Material.QUARTZ, 5);
		ItemStack gold = mockStack(Material.GOLD_INGOT, 3);
		ItemStack redstone = mockStack(Material.REDSTONE, 4);
		ItemStack[] matrix = new ItemStack[] { quartz, gold, redstone, null };

		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		ItemStack stoneSlot = mockStack(Material.STONE, 1);
		when(playerInventory.getStorageContents()).thenReturn(new ItemStack[] { null, stoneSlot, null });
		when(craftingInventory.getMatrix()).thenReturn(matrix);

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.isShiftClick()).thenReturn(true);
		when(event.getInventory()).thenReturn(craftingInventory);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event).setCancelled(true);
		verify(quartz).setAmount(3);
		verify(gold).setAmount(1);
		verify(redstone).setAmount(2);
		verify(craftingInventory).setMatrix(matrix);
		verify(stopwatchItem).assignUniqueId(nextResult);
		verify(craftingInventory).setResult(nextResult);
		verify(stopwatchItem).assignUniqueId(copy1);
		verify(stopwatchItem).assignUniqueId(copy2);
		verify(playerInventory).addItem(copy1);
		verify(playerInventory).addItem(copy2);
	}

	@Test
	void onCraftItem_shiftClickExactMatrixDepletion_clearsEmptyMatrixSlots() {
		// Given: matrix has exactly 2 of each, inventory has 3 empty slots -> crafts 2 and nulls slots.
		ItemStack result = mock(ItemStack.class);
		ItemStack nextResult = mock(ItemStack.class);
		ItemStack copy1 = mock(ItemStack.class);
		ItemStack copy2 = mock(ItemStack.class);
		when(result.clone()).thenReturn(nextResult, copy1, copy2);

		ItemStack gold = mockStack(Material.GOLD_INGOT, 2);
		ItemStack[] matrix = new ItemStack[] { gold };

		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getStorageContents()).thenReturn(new ItemStack[] { null, null, null });
		when(craftingInventory.getMatrix()).thenReturn(matrix);

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.isShiftClick()).thenReturn(true);
		when(event.getInventory()).thenReturn(craftingInventory);

		// When
		listener.onCraftItem(event);

		// Then
		ArgumentCaptor<ItemStack[]> matrixCaptor = ArgumentCaptor.forClass(ItemStack[].class);
		verify(craftingInventory).setMatrix(matrixCaptor.capture());
		assertThat(matrixCaptor.getValue()[0]).isNull();
		verify(craftingInventory).setResult(null);
		verify(stopwatchItem, times(2)).assignUniqueId(any());
	}

	@Test
	void onCraftItem_shiftClickFullInventory_cancelsWithoutConsumingIngredients() {
		// Given
		ItemStack result = mock(ItemStack.class);
		ItemStack gold = mockStack(Material.GOLD_INGOT, 4);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		ItemStack occupiedSlot = mockStack(Material.STONE, 64);
		when(playerInventory.getStorageContents()).thenReturn(new ItemStack[] { occupiedSlot });
		when(craftingInventory.getMatrix()).thenReturn(new ItemStack[] { gold });

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.isShiftClick()).thenReturn(true);
		when(event.getInventory()).thenReturn(craftingInventory);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event).setCancelled(true);
		verify(craftingInventory, never()).setMatrix(any());
		verify(stopwatchItem, never()).assignUniqueId(any());
	}

	@Test
	void onCraftItem_shiftClickSingleCraftOrNormalClick_allowsVanillaCraft() {
		// Given
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		ItemStack singleGold = mockStack(Material.GOLD_INGOT, 1);
		when(craftingInventory.getMatrix()).thenReturn(new ItemStack[] { singleGold });

		CraftItemEvent shiftSingle = mock(CraftItemEvent.class);
		when(shiftSingle.getRecipe()).thenReturn(recipe);
		when(shiftSingle.getWhoClicked()).thenReturn(player);
		when(shiftSingle.isShiftClick()).thenReturn(true);
		when(shiftSingle.getInventory()).thenReturn(craftingInventory);

		CraftItemEvent normalClick = mock(CraftItemEvent.class);
		when(normalClick.getRecipe()).thenReturn(recipe);
		when(normalClick.getWhoClicked()).thenReturn(player);
		when(normalClick.isShiftClick()).thenReturn(false);

		// When
		listener.onCraftItem(shiftSingle);
		listener.onCraftItem(normalClick);

		// Then
		verify(shiftSingle, never()).setCancelled(true);
		verify(normalClick, never()).setCancelled(true);
	}

	@Test
	void onCraftItem_disabledRecipeOrNoPermission_cancelsEvent() {
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(false);

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);

		listener.onCraftItem(event);

		verify(event).setCancelled(true);
	}

	private ItemStack mockStack(Material type, int amount) {
		ItemStack stack = mock(ItemStack.class);
		org.mockito.Mockito.lenient().when(stack.getType()).thenReturn(type);
		org.mockito.Mockito.lenient().when(stack.getAmount()).thenReturn(amount);

		return stack;
	}

	private PluginConfig configWithRecipeEnabled(boolean recipeEnabled) {
		return new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Set.of(Material.DIAMOND_BLOCK),
			Set.of(Material.EMERALD_BLOCK),
			1,
			recipeEnabled,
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
}
