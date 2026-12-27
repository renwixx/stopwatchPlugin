package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public class StopwatchCommand implements CommandExecutor, TabCompleter {

	static final String USE_PERMISSION = "stopwatch.use";
	static final String ADMIN_PERMISSION = "stopwatch.admin";

	private final LocaleManager localeManager;
	private final Runnable reloadAction;
	private final Consumer<Player> giveAction;
	private final Consumer<Player> openMenuAction;

	public StopwatchCommand(
		LocaleManager localeManager,
		Runnable reloadAction,
		Consumer<Player> giveAction,
		Consumer<Player> openMenuAction
	) {
		this.localeManager = localeManager;
		this.reloadAction = reloadAction;
		this.giveAction = giveAction;
		this.openMenuAction = openMenuAction;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String[] args) {
		if (args.length == 0 || args[0].equalsIgnoreCase("menu") || args[0].equalsIgnoreCase("info")) {
			if (!(sender instanceof Player player)) {
				sender.sendMessage(localeManager.getComponent(sender, "command.player-only"));
				return true;
			}
			if (!player.hasPermission(USE_PERMISSION)) {
				sender.sendMessage(localeManager.getComponent(sender, "command.no-permission"));
				return true;
			}
			if (args.length > 1) {
				sender.sendMessage(localeManager.getComponent(sender, "command.usage"));
				return true;
			}
			openMenuAction.accept(player);
			return true;
		}

		String sub = args[0].toLowerCase(Locale.ROOT);
		if ("reload".equals(sub)) {
			if (!sender.hasPermission(ADMIN_PERMISSION)) {
				sender.sendMessage(localeManager.getComponent(sender, "command.no-permission"));
				return true;
			}
			if (args.length > 1) {
				sender.sendMessage(localeManager.getComponent(sender, "command.usage"));
				return true;
			}
			reloadAction.run();
			sender.sendMessage(localeManager.getComponent(sender, "command.reload"));
			return true;
		}

		if ("give".equals(sub)) {
			if (!sender.hasPermission(ADMIN_PERMISSION)) {
				sender.sendMessage(localeManager.getComponent(sender, "command.no-permission"));
				return true;
			}
			if (args.length > 2) {
				sender.sendMessage(localeManager.getComponent(sender, "command.usage"));
				return true;
			}
			handleGive(sender, args);
			return true;
		}

		sender.sendMessage(localeManager.getComponent(sender, "command.usage"));

		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, String[] args) {
		if (args.length == 1) {
			List<String> options = new ArrayList<>();
			if (sender instanceof Player && sender.hasPermission(USE_PERMISSION)) {
				options.add("menu");
				options.add("info");
			}
			if (sender.hasPermission(ADMIN_PERMISSION)) {
				options.add("give");
				options.add("reload");
			}

			return StringUtil.copyPartialMatches(args[0], options, new ArrayList<>());
		}

		if (args.length == 2 && args[0].equalsIgnoreCase("give") && sender.hasPermission(ADMIN_PERMISSION)) {
			Player viewer = sender instanceof Player player ? player : null;
			List<String> names = new ArrayList<>();
			for (Player online : Bukkit.getOnlinePlayers()) {
				if (viewer == null || viewer.canSee(online))
					names.add(online.getName());
			}

			return StringUtil.copyPartialMatches(args[1], names, new ArrayList<>());
		}

		return Collections.emptyList();
	}

	private void handleGive(CommandSender sender, String[] args) {
		if (args.length == 1) {
			if (!(sender instanceof Player player)) {
				sender.sendMessage(localeManager.getComponent(sender, "command.player-only"));
				return;
			}
			if (player.isDead()) {
				sender.sendMessage(localeManager.getComponent(
					sender,
					"command.player-dead",
					Map.of("%player_name%", player.displayName())
				));
				return;
			}
			giveAction.accept(player);
			sender.sendMessage(localeManager.getComponent(sender, "command.give-self"));
			return;
		}

		String targetName = args[1];
		Player target = findTarget(sender, targetName);

		if (target == null) {
			sender.sendMessage(localeManager.getComponent(
				sender,
				"command.player-not-found",
				Map.of("%player_name%", Component.text(targetName))
			));
			return;
		}

		if (target.isDead()) {
			sender.sendMessage(localeManager.getComponent(
				sender,
				"command.player-dead",
				Map.of("%player_name%", target.displayName())
			));
			return;
		}

		giveAction.accept(target);
		if (target.equals(sender)) {
			sender.sendMessage(localeManager.getComponent(sender, "command.give-self"));
		} else {
			sender.sendMessage(localeManager.getComponent(
				sender,
				"command.give-other",
				Map.of("%player_name%", target.displayName())
			));
			target.sendMessage(localeManager.getComponent(target, "command.received"));
		}
	}

	private static Player findTarget(CommandSender sender, String targetName) {
		Player viewer = sender instanceof Player player ? player : null;
		Player exact = Bukkit.getPlayerExact(targetName);
		if (exact != null && (viewer == null || exact.equals(viewer) || viewer.canSee(exact)))
			return exact;

		if (viewer == null)
			return Bukkit.getPlayer(targetName);

		String lower = targetName.toLowerCase(Locale.ROOT);
		Player bestMatch = null;
		int bestDelta = Integer.MAX_VALUE;
		for (Player online : Bukkit.getOnlinePlayers()) {
			if (!online.equals(viewer) && !viewer.canSee(online))
				continue;

			String name = online.getName();
			if (!name.toLowerCase(Locale.ROOT).startsWith(lower))
				continue;

			int delta = name.length() - lower.length();
			if (delta < bestDelta) {
				bestMatch = online;
				bestDelta = delta;
				if (delta == 0)
					break;
			}
		}

		return bestMatch;
	}
}
