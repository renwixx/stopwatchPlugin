package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.Recipe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
	void onInventoryOpen_chestOpened_refreshesOpenedInventoryWithCurrentConfig() {
		// Given
		PluginConfig updatedConfig = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"ru",
			java.util.Set.of(Material.GOLD_BLOCK),
			java.util.Set.of(Material.IRON_BLOCK),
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
		org.bukkit.inventory.InventoryView view = mock(org.bukkit.inventory.InventoryView.class);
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
		org.bukkit.inventory.InventoryView view = mock(org.bukkit.inventory.InventoryView.class);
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
}
