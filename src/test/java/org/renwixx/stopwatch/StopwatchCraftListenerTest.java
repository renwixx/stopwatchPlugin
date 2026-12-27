package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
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

	@Mock
	private StopwatchItem stopwatchItem;

	@Mock
	private Player player;

	private StopwatchCraftListener listener;

	@BeforeEach
	void setUp() {
		listener = new StopwatchCraftListener(stopwatchItem, RECIPE_KEY);
	}

	@Test
	void onPlayerJoin_recipeNotDiscovered_discoversStopwatchRecipe() {
		// Given
		when(player.hasDiscoveredRecipe(RECIPE_KEY)).thenReturn(false);
		PlayerJoinEvent event = new PlayerJoinEvent(player, Component.empty());

		// When
		listener.onPlayerJoin(event);

		// Then
		verify(player).discoverRecipe(RECIPE_KEY);
	}

	@Test
	void onPlayerJoin_recipeAlreadyDiscovered_doesNotDiscoverAgain() {
		// Given
		when(player.hasDiscoveredRecipe(RECIPE_KEY)).thenReturn(true);
		PlayerJoinEvent event = new PlayerJoinEvent(player, Component.empty());

		// When
		listener.onPlayerJoin(event);

		// Then
		verify(player, never()).discoverRecipe(any());
	}

	@Test
	void onPrepareCraft_nullRecipe_doesNothing() {
		// Given
		PrepareItemCraftEvent event = mock(PrepareItemCraftEvent.class);
		when(event.getRecipe()).thenReturn(null);

		// When
		listener.onPrepareCraft(event);

		// Then
		verify(stopwatchItem, never()).isStopwatch(any());
		verify(event, never()).getInventory();
	}

	@Test
	void onPrepareCraft_nonStopwatchRecipe_doesNotModifyResult() {
		// Given
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(false);
		PrepareItemCraftEvent event = mock(PrepareItemCraftEvent.class);
		when(event.getRecipe()).thenReturn(recipe);

		// When
		listener.onPrepareCraft(event);

		// Then
		verify(stopwatchItem, never()).assignUniqueId(any());
		verify(event, never()).getInventory();
	}

	@Test
	void onPrepareCraft_stopwatchRecipe_assignsUniqueIdAndUpdatesResult() {
		// Given
		ItemStack result = mock(ItemStack.class);
		Recipe recipe = mock(Recipe.class);
		CraftingInventory craftingInventory = mock(CraftingInventory.class);
		when(recipe.getResult()).thenReturn(result);
		when(stopwatchItem.isStopwatch(result)).thenReturn(true);
		PrepareItemCraftEvent event = mock(PrepareItemCraftEvent.class);
		when(event.getRecipe()).thenReturn(recipe);
		when(event.getInventory()).thenReturn(craftingInventory);

		// When
		listener.onPrepareCraft(event);

		// Then
		verify(stopwatchItem).assignUniqueId(result);
		verify(craftingInventory).setResult(result);
	}
}
