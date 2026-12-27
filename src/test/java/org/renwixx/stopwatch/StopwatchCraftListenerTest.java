package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.Recipe;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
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
	void onPlayerJoin_recipeDisabledAndPreviouslyDiscovered_undiscoversRecipeAndRefreshesInventory() {
		// Given
		PluginConfig disabledRecipeConfig = configWithRecipeEnabled(false);
		listener.updateConfig(disabledRecipeConfig, MODEL_KEY);
		when(player.hasDiscoveredRecipe(RECIPE_KEY)).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		PlayerJoinEvent event = new PlayerJoinEvent(player, Component.empty());

		// When
		listener.onPlayerJoin(event);

		// Then
		verify(player, never()).discoverRecipe(any());
		verify(player).undiscoverRecipe(RECIPE_KEY);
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
		when(chest.getLocation()).thenReturn(new Location(null, 0, 64, 0));
		InventoryOpenEvent event = mock(InventoryOpenEvent.class);
		when(event.getInventory()).thenReturn(chest);

		// When
		listener.onInventoryOpen(event);

		// Then
		verify(stopwatchItem).refreshInventory(chest, localeManager, updatedConfig, updatedModelKey);
	}

	@Test
	void onInventoryOpen_enderChest_refreshesOpenedInventory() {
		Inventory enderChest = mock(Inventory.class);
		when(enderChest.getType()).thenReturn(InventoryType.ENDER_CHEST);
		when(enderChest.getHolder(false)).thenReturn(player);
		InventoryOpenEvent event = mock(InventoryOpenEvent.class);
		when(event.getInventory()).thenReturn(enderChest);

		listener.onInventoryOpen(event);

		verify(stopwatchItem).refreshInventory(enderChest, localeManager, config, MODEL_KEY);
	}

	@Test
	void onInventoryOpen_virtualPluginGui_doesNotRefreshInventory() {
		Inventory customGui = mock(Inventory.class);
		when(customGui.getType()).thenReturn(InventoryType.CHEST);
		when(customGui.getLocation()).thenReturn(null);
		InventoryOpenEvent event = mock(InventoryOpenEvent.class);
		when(event.getInventory()).thenReturn(customGui);

		listener.onInventoryOpen(event);

		verify(stopwatchItem, never()).refreshInventory(any(), any(), any(), any());
	}

	@Test
	void onInventoryOpen_customHolderEnderChestGui_doesNotRefreshInventory() {
		Inventory fakeEnderGui = mock(Inventory.class);
		when(fakeEnderGui.getType()).thenReturn(InventoryType.ENDER_CHEST);
		when(fakeEnderGui.getHolder(false)).thenReturn(mock(InventoryHolder.class));
		InventoryOpenEvent event = mock(InventoryOpenEvent.class);
		when(event.getInventory()).thenReturn(fakeEnderGui);

		listener.onInventoryOpen(event);

		verify(stopwatchItem, never()).refreshInventory(any(), any(), any(), any());
	}

	@Test
	void registerCrafterGuard_presentEventClass_cancelsStopwatchCraftAndAllowsOtherItems() throws Exception {
		Plugin plugin = mock(Plugin.class);
		Server server = mock(Server.class);
		PluginManager pluginManager = mock(PluginManager.class);
		when(plugin.getServer()).thenReturn(server);
		when(server.getPluginManager()).thenReturn(pluginManager);

		listener.registerCrafterGuard(plugin, FakeCrafterCraftEvent.class.getName());

		ArgumentCaptor<EventExecutor> executorCaptor = ArgumentCaptor.forClass(EventExecutor.class);
		verify(pluginManager).registerEvent(
			eq(FakeCrafterCraftEvent.class),
			eq(listener),
			eq(EventPriority.HIGHEST),
			executorCaptor.capture(),
			eq(plugin),
			eq(true)
		);

		ItemStack stopwatch = mock(ItemStack.class);
		ItemStack compass = mock(ItemStack.class);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isStopwatch(compass)).thenReturn(false);

		FakeCrafterCraftEvent stopwatchEvent = new FakeCrafterCraftEvent(stopwatch);
		FakeCrafterCraftEvent otherEvent = new FakeCrafterCraftEvent(compass);
		executorCaptor.getValue().execute(listener, stopwatchEvent);
		executorCaptor.getValue().execute(listener, otherEvent);

		assertThat(stopwatchEvent.isCancelled()).isTrue();
		assertThat(otherEvent.isCancelled()).isFalse();
	}

	@Test
	void registerCrafterGuard_missingEventClass_skipsWithoutRegistering() {
		Plugin plugin = mock(Plugin.class);

		listener.registerCrafterGuard(plugin, "org.bukkit.event.block.NonExistentCrafterEvent");

		verify(plugin, never()).getServer();
	}

	@Test
	void onEntityPickupItem_playerPicksUpOutdatedItem_refreshesAndWritesBackToItemEntity() {
		// Given
		ItemStack pickedStack = mock(ItemStack.class);
		Item itemEntity = mock(Item.class);
		when(itemEntity.getItemStack()).thenReturn(pickedStack);
		when(stopwatchItem.refreshIfOutdated(pickedStack, localeManager, config, MODEL_KEY)).thenReturn(true);
		EntityPickupItemEvent event = new EntityPickupItemEvent(player, itemEntity, 0);

		// When
		listener.onEntityPickupItem(event);

		// Then
		verify(stopwatchItem).refreshIfOutdated(pickedStack, localeManager, config, MODEL_KEY);
		verify(itemEntity).setItemStack(pickedStack);
	}

	@Test
	void onEntityPickupItem_playerPicksUpFreshOrNonStopwatchItem_doesNotWriteBackToItemEntity() {
		// Given
		ItemStack pickedStack = mock(ItemStack.class);
		Item itemEntity = mock(Item.class);
		when(itemEntity.getItemStack()).thenReturn(pickedStack);
		when(stopwatchItem.refreshIfOutdated(pickedStack, localeManager, config, MODEL_KEY)).thenReturn(false);
		EntityPickupItemEvent event = new EntityPickupItemEvent(player, itemEntity, 0);

		// When
		listener.onEntityPickupItem(event);

		// Then
		verify(itemEntity, never()).setItemStack(any());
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
		when(craftingInventory.getResult()).thenReturn(result);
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
	void onCraftItem_nullRecipe_doesNothing() {
		// Given
		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(null);

		// When
		listener.onCraftItem(event);

		// Then
		verify(stopwatchItem, never()).isStopwatch(any());
		verify(event, never()).setCancelled(true);
	}

	@Test
	void onCraftItem_nonStopwatchRecipe_doesNothing() {
		// Given
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(false);
		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(stopwatchItem, never()).assignUniqueId(any());
	}

	@Test
	void onCraftItem_shiftClickByNonPlayerHumanEntity_allowsVanillaCraft() {
		// Given
		HumanEntity nonPlayer = mock(HumanEntity.class);
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(nonPlayer.hasPermission("stopwatch.craft")).thenReturn(true);
		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(nonPlayer);
		when(event.isShiftClick()).thenReturn(true);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(stopwatchItem, never()).assignUniqueId(any());
	}

	@Test
	void onCraftItem_shiftClickEmptyOrAirOnlyMatrix_allowsVanillaCraft() {
		// Given
		ItemStack result = mock(ItemStack.class);
		ItemStack airSlot = mockStack(Material.AIR, 1);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(craftingInventory.getResult()).thenReturn(result);
		when(craftingInventory.getMatrix()).thenReturn(new ItemStack[] { null, airSlot });

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.isShiftClick()).thenReturn(true);
		when(event.getInventory()).thenReturn(craftingInventory);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(stopwatchItem, never()).assignUniqueId(any());
	}

	@Test
	void onCraftItem_shiftClickWithAirSlotsInMatrixAndStorage_treatsAirAsEmptyAndSkipsInConsume() {
		// Given
		ItemStack result = mock(ItemStack.class);
		ItemStack nextResult = mock(ItemStack.class);
		ItemStack copy1 = mock(ItemStack.class);
		ItemStack copy2 = mock(ItemStack.class);
		when(result.clone()).thenReturn(nextResult, copy1, copy2);

		ItemStack airMatrixSlot = mockStack(Material.AIR, 1);
		ItemStack gold = mockStack(Material.GOLD_INGOT, 4);
		ItemStack[] matrix = new ItemStack[] { airMatrixSlot, gold, null };

		ItemStack airStorageSlot = mockStack(Material.AIR, 1);
		ItemStack occupiedSlot = mockStack(Material.STONE, 1);

		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getStorageContents()).thenReturn(new ItemStack[] { airStorageSlot, occupiedSlot, null });
		when(craftingInventory.getResult()).thenReturn(result);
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
		verify(airMatrixSlot, never()).setAmount(anyInt());
		verify(gold).setAmount(2);
		verify(craftingInventory).setResult(nextResult);
		verify(playerInventory).addItem(copy1);
		verify(playerInventory).addItem(copy2);
	}

	@Test
	void onCraftItem_shiftClickExactMatrixDepletion_clearsEmptyMatrixSlots() {
		// Given: matrix has exactly 2 of each, inventory has 3 empty slots -> crafts 2 and clears result.
		ItemStack result = mock(ItemStack.class);
		ItemStack copy1 = mock(ItemStack.class);
		ItemStack copy2 = mock(ItemStack.class);
		when(result.clone()).thenReturn(copy1, copy2);

		ItemStack gold = mockStack(Material.GOLD_INGOT, 2);
		ItemStack[] matrix = new ItemStack[] { gold };

		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getStorageContents()).thenReturn(new ItemStack[] { null, null, null });
		when(craftingInventory.getResult()).thenReturn(result);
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
		verify(stopwatchItem).assignUniqueId(copy1);
		verify(stopwatchItem).assignUniqueId(copy2);
		verify(playerInventory).addItem(copy1);
		verify(playerInventory).addItem(copy2);
	}

	@Test
	void onCraftItem_shiftClickUnevenMatrixDepletion_clearsResultSlotWhenAnyIngredientRunsOut() {
		// Given: quartz has 5, redstone has 2, 3 empty slots -> crafts 2, redstone depletes -> result must be cleared.
		ItemStack result = mock(ItemStack.class);
		ItemStack copy1 = mock(ItemStack.class);
		ItemStack copy2 = mock(ItemStack.class);
		when(result.clone()).thenReturn(copy1, copy2);

		ItemStack quartz = mockStack(Material.QUARTZ, 5);
		ItemStack redstone = mockStack(Material.REDSTONE, 2);
		ItemStack[] matrix = new ItemStack[] { quartz, redstone };

		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getStorageContents()).thenReturn(new ItemStack[] { null, null, null });
		when(craftingInventory.getResult()).thenReturn(result);
		when(craftingInventory.getMatrix()).thenReturn(matrix);

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.isShiftClick()).thenReturn(true);
		when(event.getInventory()).thenReturn(craftingInventory);

		// When
		listener.onCraftItem(event);

		// Then
		assertThat(matrix[1]).isNull();
		verify(quartz).setAmount(3);
		verify(craftingInventory).setResult(null);
		verify(stopwatchItem).assignUniqueId(copy1);
		verify(stopwatchItem).assignUniqueId(copy2);
		verify(playerInventory).addItem(copy1);
		verify(playerInventory).addItem(copy2);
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
		when(craftingInventory.getResult()).thenReturn(result);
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
	void onCraftItem_shiftClickSingleCraft_allowsVanillaCraft() {
		// Given
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		ItemStack singleGold = mockStack(Material.GOLD_INGOT, 1);
		when(craftingInventory.getResult()).thenReturn(result);
		when(craftingInventory.getMatrix()).thenReturn(new ItemStack[] { singleGold });

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.isShiftClick()).thenReturn(true);
		when(event.getInventory()).thenReturn(craftingInventory);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event, never()).setCancelled(true);
	}

	@Test
	void onCraftItem_normalClick_allowsVanillaCraft() {
		// Given
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.isShiftClick()).thenReturn(false);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event, never()).setCancelled(true);
	}

	@Test
	void onCraftItem_withoutCraftPermission_cancelsEvent() {
		// Given
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(false);

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event).setCancelled(true);
	}

	@Test
	void onCraftItem_recipeDisabledInConfig_cancelsEvent() {
		// Given
		listener.updateConfig(configWithRecipeEnabled(false), MODEL_KEY);
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event).setCancelled(true);
	}

	@Test
	void onCraftItem_shiftClickWithNullPreparedResult_doesNotConsumeMatrixOrGiveItems() {
		// Given: another plugin blocked the recipe in PrepareItemCraftEvent by clearing slot 0.
		ItemStack recipeResult = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(recipeResult);
		when(stopwatchItem.isStopwatch(recipeResult)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(craftingInventory.getResult()).thenReturn(null);

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getAction()).thenReturn(InventoryAction.MOVE_TO_OTHER_INVENTORY);
		when(event.isShiftClick()).thenReturn(true);
		when(event.getInventory()).thenReturn(craftingInventory);

		// When
		listener.onCraftItem(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(craftingInventory, never()).setMatrix(any());
		verify(playerInventory, never()).addItem(any());
	}

	@Test
	void onCraftItem_shiftClickWithInventoryActionNothing_doesNotConsumeMatrixOrGiveItems() {
		ItemStack recipeResult = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		when(recipe.getResult()).thenReturn(recipeResult);
		when(stopwatchItem.isStopwatch(recipeResult)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getAction()).thenReturn(InventoryAction.NOTHING);

		listener.onCraftItem(event);

		verify(event, never()).setCancelled(true);
		verify(event, never()).getInventory();
	}

	@Test
	void onCraftItem_shiftClickClonesPreparedResultInsteadOfRawRecipeResult() {
		ItemStack recipeResult = mock(ItemStack.class);
		ItemStack preparedResult = mock(ItemStack.class);
		ItemStack copy1 = mock(ItemStack.class);
		ItemStack copy2 = mock(ItemStack.class);
		when(preparedResult.clone()).thenReturn(copy1, copy2);

		ItemStack gold = mockStack(Material.GOLD_INGOT, 2);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(recipeResult);
		when(stopwatchItem.isStopwatch(recipeResult)).thenReturn(true);
		when(stopwatchItem.isStopwatch(preparedResult)).thenReturn(true);
		when(player.hasPermission("stopwatch.craft")).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getStorageContents()).thenReturn(new ItemStack[] { null, null });
		when(craftingInventory.getResult()).thenReturn(preparedResult);
		when(craftingInventory.getMatrix()).thenReturn(new ItemStack[] { gold });

		CraftItemEvent event = mock(CraftItemEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getAction()).thenReturn(InventoryAction.MOVE_TO_OTHER_INVENTORY);
		when(event.isShiftClick()).thenReturn(true);
		when(event.getInventory()).thenReturn(craftingInventory);

		listener.onCraftItem(event);

		verify(recipeResult, never()).clone();
		verify(playerInventory).addItem(copy1);
		verify(playerInventory).addItem(copy2);
	}

	private static final class FakeCrafterCraftEvent extends Event implements Cancellable {
		private static final HandlerList HANDLERS = new HandlerList();
		private final ItemStack result;
		private boolean cancelled;

		private FakeCrafterCraftEvent(ItemStack result) {
			this.result = result;
		}

		@SuppressWarnings("unused")
		public ItemStack getResult() {
			return result;
		}

		@Override
		public boolean isCancelled() {
			return cancelled;
		}

		@Override
		public void setCancelled(boolean cancel) {
			this.cancelled = cancel;
		}

		@Override
		public @NotNull HandlerList getHandlers() {
			return HANDLERS;
		}
	}

	private ItemStack mockStack(Material type, int amount) {
		ItemStack stack = mock(ItemStack.class);
		lenient().when(stack.getType()).thenReturn(type);
		lenient().when(stack.getAmount()).thenReturn(amount);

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
