package org.renwixx.stopwatch;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchSoundManagerTest {

	@Mock
	private JavaPlugin plugin;

	@Mock
	private Server server;

	@Mock
	private BukkitScheduler scheduler;

	private StopwatchSoundManager soundManager;

	@BeforeEach
	void setUp() {
		soundManager = new StopwatchSoundManager(plugin, configWith("custom_rp", true, 0.25f, 8L));
	}

	@Test
	void constructorWithConfig_appliesSoundNamespaceVolumeAndInterval() {
		// Given
		PluginConfig config = configWith("oraxen:", true, 0.6f, 4L);
		StopwatchSoundManager configuredManager = new StopwatchSoundManager(plugin, config);
		Player player = mockOnlinePlayer(UUID.randomUUID());
		Location location = new Location(null, 1.0, 64.0, 2.0);
		when(player.getLocation()).thenReturn(location);
		stubSchedulerReturning(mock(BukkitTask.class));
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		configuredManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(4L));
		runnableCaptor.getValue().run();

		// Then
		verify(player).playSound(location, "oraxen:stopwatch", SoundCategory.MASTER, 0.6f, 1.0f);
	}

	@Test
	void updateConfig_disabledDefaultSound_preventsDefaultStartTicking() {
		// Given
		soundManager.updateConfig(configWith("minecraft", false, 0.5f, 10L));
		Player player = mockPlayer(UUID.randomUUID());

		// When
		soundManager.startTicking(player);

		// Then
		verify(plugin, never()).getServer();
	}

	@Test
	void startTicking_onlinePlayer_schedulesRepeatingTaskWithZeroDelayAndEightTickInterval() {
		// Given
		Player player = mockOnlinePlayer(UUID.randomUUID());
		BukkitTask task = mock(BukkitTask.class);
		stubSchedulerReturning(task);

		// When
		soundManager.startTicking(player);

		// Then
		verify(scheduler).runTaskTimer(eq(plugin), any(Runnable.class), eq(0L), eq(8L));
	}

	@Test
	void startTicking_offlinePlayer_doesNotScheduleTask() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());
		when(player.isOnline()).thenReturn(false);

		// When
		soundManager.startTicking(player);

		// Then
		verify(plugin, never()).getServer();
	}

	@Test
	void startTicking_scheduledTickWhilePlayerOnline_playsConfiguredTickSound() {
		// Given
		Player player = mockOnlinePlayer(UUID.randomUUID());
		Location location = new Location(null, 10.0, 64.0, -5.0);
		when(player.getLocation()).thenReturn(location);
		BukkitTask task = mock(BukkitTask.class);
		stubSchedulerReturning(task);
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		soundManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(8L));
		runnableCaptor.getValue().run();

		// Then
		verify(player).playSound(location, "custom_rp:stopwatch", SoundCategory.MASTER, 0.25f, 1.0f);
		verify(task, never()).cancel();
	}

	@Test
	void setRpManager_namespaceWithTrailingColonsAndUppercase_normalizesSoundKey() {
		// Given
		soundManager.setRpManager("  MyPack::: ");
		Player player = mockOnlinePlayer(UUID.randomUUID());
		Location location = new Location(null, 0.0, 64.0, 0.0);
		when(player.getLocation()).thenReturn(location);
		stubSchedulerReturning(mock(BukkitTask.class));
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		soundManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(8L));
		runnableCaptor.getValue().run();

		// Then
		verify(player).playSound(location, "mypack:stopwatch", SoundCategory.MASTER, 0.25f, 1.0f);
	}

	@Test
	void setRpManager_nullOrBlankNamespace_defaultsToMinecraftNamespace() {
		// Given
		soundManager.setRpManager(null);
		Player player = mockOnlinePlayer(UUID.randomUUID());
		Location location = new Location(null, 0.0, 64.0, 0.0);
		when(player.getLocation()).thenReturn(location);
		stubSchedulerReturning(mock(BukkitTask.class));
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		soundManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(8L));
		runnableCaptor.getValue().run();

		// Then
		verify(player).playSound(location, "minecraft:stopwatch", SoundCategory.MASTER, 0.25f, 1.0f);
	}

	@Test
	void setRpManager_invalidNamespace_fallsBackToMinecraftNamespace() {
		// Given
		soundManager.setRpManager("bad space!");
		Player player = mockOnlinePlayer(UUID.randomUUID());
		Location location = new Location(null, 0.0, 64.0, 0.0);
		when(player.getLocation()).thenReturn(location);
		stubSchedulerReturning(mock(BukkitTask.class));
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		soundManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(8L));
		runnableCaptor.getValue().run();

		// Then
		verify(player).playSound(location, "minecraft:stopwatch", SoundCategory.MASTER, 0.25f, 1.0f);
	}

	@Test
	void startTicking_playerGoesOfflineBeforeTick_cancelsTaskWithoutPlayingSound() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());
		when(player.isOnline()).thenReturn(true, false);
		BukkitTask task = mock(BukkitTask.class);
		stubSchedulerReturning(task);
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		soundManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(8L));
		runnableCaptor.getValue().run();

		// Then
		verify(player, never()).playSound(any(Location.class), anyString(), any(SoundCategory.class), anyFloat(), anyFloat());
		verify(task, times(1)).cancel();
	}

	@Test
	void startTicking_offlineTickAfterMapAlreadyCleared_cancelsViaTaskReferenceFallback() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());
		when(player.isOnline()).thenReturn(true, false);
		BukkitTask task = mock(BukkitTask.class);
		stubSchedulerReturning(task);
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		soundManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(8L));
		soundManager.stopAll();
		runnableCaptor.getValue().run();

		// Then
		verify(task, times(2)).cancel();
	}

	@Test
	void startTicking_calledTwiceForSamePlayer_cancelsPreviousTaskBeforeSchedulingNew() {
		// Given
		Player player = mockOnlinePlayer(UUID.randomUUID());
		BukkitTask firstTask = mock(BukkitTask.class);
		BukkitTask secondTask = mock(BukkitTask.class);
		when(plugin.getServer()).thenReturn(server);
		when(server.getScheduler()).thenReturn(scheduler);
		when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong()))
			.thenReturn(firstTask)
			.thenReturn(secondTask);

		// When
		soundManager.startTicking(player);
		soundManager.startTicking(player);

		// Then
		verify(firstTask).cancel();
		verify(secondTask, never()).cancel();
	}

	@Test
	void stopTicking_byUuid_cancelsActiveTask() {
		// Given
		UUID playerId = UUID.randomUUID();
		Player player = mockOnlinePlayer(playerId);
		BukkitTask task = mock(BukkitTask.class);
		stubSchedulerReturning(task);
		soundManager.startTicking(player);

		// When
		soundManager.stopTicking(playerId);
		soundManager.stopTicking(playerId);

		// Then
		verify(task, times(1)).cancel();
	}

	@Test
	void stopTicking_activePlayer_cancelsTaskOnlyOnce() {
		// Given
		Player player = mockOnlinePlayer(UUID.randomUUID());
		BukkitTask task = mock(BukkitTask.class);
		stubSchedulerReturning(task);
		soundManager.startTicking(player);

		// When
		soundManager.stopTicking(player);
		soundManager.stopTicking(player);

		// Then
		verify(task, times(1)).cancel();
	}

	@Test
	void stopTicking_nonTickingPlayer_doesNotInteractWithScheduler() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());

		// When
		soundManager.stopTicking(player);

		// Then
		verify(plugin, never()).getServer();
	}

	@Test
	void stopTicking_multiplePlayersTicking_cancelsOnlyRequestedPlayerTask() {
		// Given
		Player playerOne = mockOnlinePlayer(UUID.randomUUID());
		Player playerTwo = mockOnlinePlayer(UUID.randomUUID());
		BukkitTask taskOne = mock(BukkitTask.class);
		BukkitTask taskTwo = mock(BukkitTask.class);
		when(plugin.getServer()).thenReturn(server);
		when(server.getScheduler()).thenReturn(scheduler);
		when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong()))
			.thenReturn(taskOne)
			.thenReturn(taskTwo);
		soundManager.startTicking(playerOne);
		soundManager.startTicking(playerTwo);

		// When
		soundManager.stopTicking(playerOne);

		// Then
		verify(taskOne).cancel();
		verify(taskTwo, never()).cancel();
	}

	@Test
	void stopAll_multipleActivePlayers_cancelsAllTasksAndClearsState() {
		// Given
		Player playerOne = mockOnlinePlayer(UUID.randomUUID());
		Player playerTwo = mockOnlinePlayer(UUID.randomUUID());
		BukkitTask taskOne = mock(BukkitTask.class);
		BukkitTask taskTwo = mock(BukkitTask.class);
		when(plugin.getServer()).thenReturn(server);
		when(server.getScheduler()).thenReturn(scheduler);
		when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong()))
			.thenReturn(taskOne)
			.thenReturn(taskTwo);
		soundManager.startTicking(playerOne);
		soundManager.startTicking(playerTwo);

		// When
		soundManager.stopAll();
		soundManager.stopAll();

		// Then
		verify(taskOne, times(1)).cancel();
		verify(taskTwo, times(1)).cancel();
	}

	@Test
	void setRpManager_blankOrColonsOnlyNamespace_defaultsToMinecraftNamespace() {
		// Given
		soundManager.setRpManager("   ");
		Player player = mockOnlinePlayer(UUID.randomUUID());
		Location location = new Location(null, 0.0, 64.0, 0.0);
		when(player.getLocation()).thenReturn(location);
		stubSchedulerReturning(mock(BukkitTask.class));
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		soundManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(8L));
		runnableCaptor.getValue().run();

		// Then
		verify(player).playSound(location, "minecraft:stopwatch", SoundCategory.MASTER, 0.25f, 1.0f);
	}

	@Test
	void startTicking_disabledWhileAlreadyTicking_cancelsExistingTask() {
		// Given
		Player player = mockOnlinePlayer(UUID.randomUUID());
		BukkitTask existingTask = mock(BukkitTask.class);
		stubSchedulerReturning(existingTask);
		soundManager.startTicking(player, true, 0.5f);

		// When
		soundManager.startTicking(player, false, 0.5f);

		// Then
		verify(existingTask).cancel();
		verify(scheduler, times(1)).runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong());
	}

	@Test
	void startTicking_zeroVolumeWhileAlreadyTicking_cancelsExistingTask() {
		// Given
		Player player = mockOnlinePlayer(UUID.randomUUID());
		BukkitTask existingTask = mock(BukkitTask.class);
		stubSchedulerReturning(existingTask);
		soundManager.startTicking(player, true, 0.5f);

		// When
		soundManager.startTicking(player, true, 0.0f);

		// Then
		verify(existingTask).cancel();
		verify(scheduler, times(1)).runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong());
	}

	@Test
	void startTicking_offlineCallbackCleansMap_subsequentStopTickingDoesNotCancelAgain() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());
		when(player.isOnline()).thenReturn(true, false);
		BukkitTask task = mock(BukkitTask.class);
		stubSchedulerReturning(task);
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		soundManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(8L));
		runnableCaptor.getValue().run();
		soundManager.stopTicking(player);

		// Then
		verify(task, times(1)).cancel();
	}

	@Test
	void startTicking_synchronousOfflineCallbackBeforeTaskAssigned_doesNotThrow() {
		// Given: simulate a scheduler invoking the runnable synchronously before returning BukkitTask.
		Player player = mockPlayer(UUID.randomUUID());
		when(player.isOnline()).thenReturn(true, false);
		BukkitTask task = mock(BukkitTask.class);
		when(plugin.getServer()).thenReturn(server);
		when(server.getScheduler()).thenReturn(scheduler);
		when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong()))
			.thenAnswer(inv -> {
				Runnable callback = inv.getArgument(1);
				callback.run();
				return task;
			});

		// When
		soundManager.startTicking(player);

		// Then
		verify(player, never()).playSound(any(Location.class), anyString(), any(SoundCategory.class), anyFloat(), anyFloat());
		verify(task, never()).cancel();
	}

	@Test
	void startTicking_disabledZeroNegativeOrNonFiniteVolume_doesNotScheduleTask() {
		Player player = mockPlayer(UUID.randomUUID());

		soundManager.startTicking(player, false, 0.5f);
		soundManager.startTicking(player, true, 0.0f);
		soundManager.startTicking(player, true, -0.25f);
		soundManager.startTicking(player, true, Float.NaN);
		soundManager.startTicking(player, true, Float.POSITIVE_INFINITY);

		verify(plugin, never()).getServer();
	}

	private PluginConfig configWith(String rpManager, boolean enabled, float volume, long interval) {
		return new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Set.of(Material.DIAMOND_BLOCK),
			Set.of(Material.EMERALD_BLOCK),
			1,
			true,
			true,
			2,
			32,
			rpManager,
			enabled,
			volume,
			interval,
			true,
			PluginConfig.TimeFormat.FULL,
			PluginConfig.ActionBarColor.GREEN
		);
	}

	private Player mockPlayer(UUID id) {
		Player player = mock(Player.class);
		when(player.getUniqueId()).thenReturn(id);

		return player;
	}

	private Player mockOnlinePlayer(UUID id) {
		Player player = mockPlayer(id);
		when(player.isOnline()).thenReturn(true);

		return player;
	}

	private void stubSchedulerReturning(BukkitTask task) {
		when(plugin.getServer()).thenReturn(server);
		when(server.getScheduler()).thenReturn(scheduler);
		when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong())).thenReturn(task);
	}
}
