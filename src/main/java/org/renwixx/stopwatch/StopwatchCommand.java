package org.renwixx.stopwatch;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class StopwatchCommand implements CommandExecutor, TabCompleter {

	private static final String ADMIN_PERMISSION = "stopwatch.admin";

	private final LocaleManager localeManager;
	private final Runnable reloadAction;

	public StopwatchCommand(LocaleManager localeManager, Runnable reloadAction) {
		this.localeManager = localeManager;
		this.reloadAction = reloadAction;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String[] args) {
		if (!sender.hasPermission(ADMIN_PERMISSION)) {
			sender.sendMessage(localeManager.getComponent(sender, "command.no-permission"));
			return true;
		}

		if (args.length == 0 || !args[0].equalsIgnoreCase("reload")) {
			sender.sendMessage(localeManager.getComponent(sender, "command.usage"));
			return true;
		}

		reloadAction.run();
		sender.sendMessage(localeManager.getComponent(sender, "command.reload"));

		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, String[] args) {
		if (args.length == 1 && sender.hasPermission(ADMIN_PERMISSION))
			return StringUtil.copyPartialMatches(args[0], Collections.singletonList("reload"), new ArrayList<>());

		return Collections.emptyList();
	}
}
