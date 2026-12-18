package com.minecraftwork.craftguide.listener;

import com.minecraftwork.craftguide.CraftGuidePlugin;
import com.minecraftwork.craftguide.gui.BrowserGui;
import com.minecraftwork.craftguide.gui.GuideHolder;
import com.minecraftwork.craftguide.gui.RecipeGui;
import com.minecraftwork.craftguide.recipe.RecipeIndex;
import com.minecraftwork.craftguide.util.Lang;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * 处理 GUI 点击、拖拽、聊天搜索输入。
 */
public class GuiListener implements Listener {

    private final CraftGuidePlugin plugin;

    public GuiListener(CraftGuidePlugin plugin) {
        this.plugin = plugin;
    }

    /** 禁止在菜单里拿走物品、也禁止拖拽。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof GuideHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof GuideHolder holder)) {
            return;
        }
        // 任何点击都不允许移动物品
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        // 只响应上方的菜单格子
        if (event.getClickedInventory() == null
                || !event.getClickedInventory().equals(top)) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }
        int slot = event.getRawSlot();

        if (holder.view() == GuideHolder.View.BROWSER) {
            handleBrowserClick(player, holder, slot, event.isShiftClick());
        } else {
            handleRecipeClick(player, holder, slot);
        }
    }

    private void handleBrowserClick(Player player, GuideHolder holder, int slot, boolean shift) {
        int rows = holder.getInventory().getSize() / 9;
        int bottom = (rows - 1) * 9;
        int perPage = plugin.browserGui().perPage();

        // 物品区
        if (slot < perPage) {
            int indexInList = holder.page() * perPage + slot;
            List<String> keys = holder.keys();
            if (indexInList >= 0 && indexInList < keys.size()) {
                String key = keys.get(indexInList);
                new RecipeGui(plugin).open(player, key, 0, keys, holder.query(), holder.page());
            }
            return;
        }

        // 控制栏
        int button = slot - bottom;
        switch (button) {
            case 0 -> {
                // 上一页
                if (holder.page() > 0) {
                    plugin.browserGui().open(player, holder.keys(), holder.query(), holder.page() - 1);
                }
            }
            case 2 -> promptSearch(player);
            case 6 -> player.closeInventory();
            case 8 -> {
                // 下一页
                plugin.browserGui().open(player, holder.keys(), holder.query(), holder.page() + 1);
            }
            default -> {
                // 其他槽位不做任何事
            }
        }
    }

    private void handleRecipeClick(Player player, GuideHolder holder, int slot) {
        int bottom = 45;
        List<String> returnKeys = holder.returnKeys().isEmpty()
                ? plugin.index().keys(plugin.onlyCraftable())
                : holder.returnKeys();

        if (slot == bottom + 4) {
            // 返回列表,恢复原来的搜索结果与页码
            plugin.browserGui().open(player, returnKeys, holder.returnQuery(), holder.returnPage());
            return;
        }
        if (slot == bottom + 8) {
            player.closeInventory();
            return;
        }
        // 切换配方
        if (slot == bottom && holder.recipeIndex() > 0) {
            new RecipeGui(plugin).open(player, holder.detailKey(), holder.recipeIndex() - 1,
                    returnKeys, holder.returnQuery(), holder.returnPage());
            return;
        }
        if (slot == bottom + 2) {
            new RecipeGui(plugin).open(player, holder.detailKey(), holder.recipeIndex() + 1,
                    returnKeys, holder.returnQuery(), holder.returnPage());
        }
    }

    /** 让玩家在聊天栏输入搜索关键词。 */
    private void promptSearch(Player player) {
        player.closeInventory();
        plugin.awaitingSearch().add(player.getUniqueId());
        player.sendMessage(plugin.lang().msg("menu.search-button"));
        for (String line : plugin.lang().lore("menu.search-button-lore")) {
            player.sendMessage(line);
        }
    }

    /** 聊天栏搜索输入。 */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!plugin.awaitingSearch().remove(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        String message = event.getMessage();

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (message.equalsIgnoreCase("cancel") || message.equalsIgnoreCase("取消")) {
                plugin.openBrowser(player);
                return;
            }
            List<String> results = plugin.search(message);
            if (results.isEmpty()) {
                player.sendMessage(plugin.lang().msg(Lang.replace(
                        plugin.lang().raw("search.not-found"), "query", message)));
                plugin.openBrowser(player);
                return;
            }
            int max = plugin.getConfig().getInt("search.max-results", 210);
            if (results.size() >= max) {
                player.sendMessage(plugin.lang().msg(Lang.replace(
                        plugin.lang().raw("search.too-many"), "count", max)));
            }
            player.sendMessage(plugin.lang().msg(Lang.replace(
                    plugin.lang().raw("search.results"), "count", results.size(), "query", message)));
            plugin.browserGui().open(player, results, message, 0);
        });
    }

    /** 玩家退出时清理待搜索状态。 */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.awaitingSearch().remove(event.getPlayer().getUniqueId());
    }
}
