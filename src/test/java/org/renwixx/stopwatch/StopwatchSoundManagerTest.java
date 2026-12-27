package org.renwixx.stopwatch;

import org.bukkit.Location;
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
		soundManager = new StopwatchSoundManager(plugin, "custom_rp");
	}

	@Test
	void startTicking_validPlayer_schedulesRepeatingTaskWithZeroDelayAndEightTickInterval() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());
		BukkitTask task = mock(BukkitTask.class);
		stubSchedulerReturning(task);

		// When
		soundManager.startTicking(player);

		// Then
		verify(scheduler).runTaskTimer(eq(plugin), any(Runnable.class), eq(0L), eq(8L));
	}

	@Test
	void startTicking_scheduledTickWhilePlayerOnline_playsConfiguredTickSound() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());
		Location location = new Location(null, 10.0, 64.0, -5.0);
		when(player.isOnline()).thenReturn(true);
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
	void startTicking_scheduledTickWhilePlayerOffline_cancelsTaskWithoutPlayingSound() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());
		when(player.isOnline()).thenReturn(false);
		BukkitTask task = mock(BukkitTask.class);
		stubSchedulerReturning(task);
		ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

		// When
		soundManager.startTicking(player);
		verify(scheduler).runTaskTimer(eq(plugin), runnableCaptor.capture(), eq(0L), eq(8L));
		runnableCaptor.getValue().run();

		// Then
		verify(player, never()).playSound(any(Location.class), anyString(), any(SoundCategory.class), anyFloat(), anyFloat());
		verify(task).cancel();
	}

	@Test
	void startTicking_calledTwiceForSamePlayer_cancelsPreviousTaskBeforeSchedulingNew() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());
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
	void stopTicking_activePlayer_cancelsTaskOnlyOnce() {
		// Given
		Player player = mockPlayer(UUID.randomUUID());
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
		Player playerOne = mockPlayer(UUID.randomUUID());
		Player playerTwo = mockPlayer(UUID.randomUUID());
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

	private Player mockPlayer(UUID id) {
		Player player = mock(Player.class);
		when(player.getUniqueId()).thenReturn(id);

		return player;
	}

	private void stubSchedulerReturning(BukkitTask task) {
		when(plugin.getServer()).thenReturn(server);
		when(server.getScheduler()).thenReturn(scheduler);
		when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong())).thenReturn(task);
	}
}
