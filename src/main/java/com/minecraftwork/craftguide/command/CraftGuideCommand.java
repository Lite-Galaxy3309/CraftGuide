package com.minecraftwork.craftguide.command;

import com.minecraftwork.craftguide.CraftGuidePlugin;
import com.minecraftwork.craftguide.gui.BrowserGui;
import com.minecraftwork.craftguide.util.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /craftguide 指令。
 */
public class CraftGuideCommand implements CommandExecutor, TabCompleter {

    private final CraftGuidePlugin plugin;

    public CraftGuideCommand(CraftGuidePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("craftguide.use")) {
            sender.sendMessage(plugin.lang().msg("command.no-permission"));
            return true;
        }

        // /craftguide reload
        if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
            if (!plugin.getConfig().getBoolean("command.allow-reload", true)) {
                sender.sendMessage(plugin.lang().msg("command.reload-disabled"));
                return true;
            }
            if (!sender.hasPermission("craftguide.reload") && !sender.isOp()) {
                sender.sendMessage(plugin.lang().msg("command.no-permission"));
                return true;
            }
            plugin.reloadEverything();
            sender.sendMessage(plugin.lang().msg("command.reloaded"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.lang().msg("command.player-only"));
            return true;
        }

        // /craftguide search <关键词>
        if (args.length >= 1 && args[0].equalsIgnoreCase("search")) {
            if (args.length < 2) {
                player.sendMessage(plugin.lang().msg("search.empty-query"));
                return true;
            }
            String query = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
            handleSearch(player, query);
            return true;
        }

        // /craftguide <物品名称>
        if (args.length >= 1) {
            String query = String.join(" ", args);
            handleSearch(player, query);
            return true;
        }

        // /craftguide  -> 打开主菜单
        plugin.openBrowser(player);
        if (plugin.getConfig().getBoolean("command.send-open-message", false)) {
            player.sendMessage(plugin.lang().msg("command.open"));
        }
        return true;
    }

    private void handleSearch(Player player, String query) {
        List<String> results = plugin.search(query);
        if (results.isEmpty()) {
            player.sendMessage(plugin.lang().msg(Lang.replace(
                    plugin.lang().raw("search.not-found"), "query", query)));
            return;
        }
        int max = plugin.getConfig().getInt("search.max-results", 210);
        if (results.size() >= max) {
            player.sendMessage(plugin.lang().msg(Lang.replace(
                    plugin.lang().raw("search.too-many"), "count", max)));
        }
        player.sendMessage(plugin.lang().msg(Lang.replace(
                plugin.lang().raw("search.results"), "count", results.size(), "query", query)));
        plugin.browserGui().open(player, results, query, 0);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission("craftguide.use")) {
            return out;
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (String sub : List.of("search", "reload")) {
                if (sub.startsWith(prefix)) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("search")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            for (String key : plugin.index().allKeys()) {
                String name = plugin.index().displayNameOf(key);
                if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    out.add(name.replace(' ', '_'));
                }
                if (out.size() >= 50) {
                    break;
                }
            }
        }
        return out;
    }
}
