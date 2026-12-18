package com.minecraftwork.craftguide.gui;

import com.minecraftwork.craftguide.CraftGuidePlugin;
import com.minecraftwork.craftguide.recipe.RecipeEntry;
import com.minecraftwork.craftguide.recipe.RecipeIndex;
import com.minecraftwork.craftguide.util.Lang;
import com.minecraftwork.craftguide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * 配方详情 GUI。用箱子界面模拟一个 3x3 工作台网格 + 产物槽位。
 *
 * 布局(6 行):
 *  第 1 行: 工作台网格第 1 行
 *  第 2 行: 工作台网格第 2 行
 *  第 3 行: 工作台网格第 3 行
 *  第 4 行: 材料清单 / 分隔
 *  第 5 行: 产物 + 操作按钮
 */
public class RecipeGui {

    private final CraftGuidePlugin plugin;
    private final RecipeIndex index;
    private final Lang lang;

    public RecipeGui(CraftGuidePlugin plugin) {
        this.plugin = plugin;
        this.index = plugin.index();
        this.lang = plugin.lang();
    }

    /** 打开某个物品的第 recipeIndex 条配方。 */
    public void open(Player player, String key, int recipeIndex, int returnPage) {
        List<String> allKeys = index.allKeys();
        open(player, key, recipeIndex, allKeys, null, returnPage);
    }

    /**
     * 打开某个物品的第 recipeIndex 条配方,并记录返回列表时的浏览状态。
     */
    public void open(Player player, String key, int recipeIndex,
                     List<String> returnKeys, String returnQuery, int returnPage) {
        List<RecipeEntry> recipes = index.recipesOf(key);
        if (recipes.isEmpty()) {
            player.sendMessage(lang.msg("recipe.unavailable"));
            return;
        }
        int idx = Math.max(0, Math.min(recipeIndex, recipes.size() - 1));
        RecipeEntry entry = recipes.get(idx);

        String title = Lang.replace(lang.plain("recipe.detail-title"),
                "item", index.displayNameOf(key));

        GuideHolder holder = new GuideHolder(GuideHolder.View.RECIPE);
        holder.detailKey(key);
        holder.recipeIndex(idx);
        holder.query(returnQuery);
        holder.setReturnState(returnKeys, returnQuery, returnPage);

        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inv);

        Material fillerMaterial = Material.matchMaterial(
                plugin.getConfig().getString("recipe.filler-material", "GRAY_STAINED_GLASS_PANE"));
        if (fillerMaterial == null || !fillerMaterial.isItem()) {
            fillerMaterial = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack filler = BrowserGui.filler(fillerMaterial);

        // 先整屏铺背景
        for (int i = 0; i < 54; i++) {
            inv.setItem(i, filler);
        }

        // 3x3 网格位置: 10,11,12 / 19,20,21 / 28,29,30
        int[] gridSlots = {10, 11, 12, 19, 20, 21, 28, 29, 30};

        // 把网格内的空格子铺成浅灰玻璃板,和外围深灰背景形成对比,
        // 这样一眼就能看出"这是一个 3x3 工作台"
        ItemStack emptySlot = BrowserGui.filler(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        for (int slot : gridSlots) {
            inv.setItem(slot, emptySlot);
        }

        // 再放实际材料,覆盖在占位之上
        ItemStack[] grid = entry.grid();
        for (int i = 0; i < 9 && i < grid.length; i++) {
            if (grid[i] != null && !grid[i].getType().isAir()) {
                ItemStack display = grid[i].clone();
                display.setAmount(1);
                inv.setItem(gridSlots[i], display);
            }
        }

        // 指向产物的箭头(纯装饰,名字隐藏)
        inv.setItem(23, BrowserGui.filler(Material.SPECTRAL_ARROW));

        // 产物槽
        ItemStack resultDisplay = entry.result().clone();
        ItemMeta resultMeta = resultDisplay.getItemMeta();
        if (resultMeta != null) {
            List<String> lore = new ArrayList<>();
            lore.add("");
            if (plugin.getConfig().getBoolean("recipe.show-result-amount", true)) {
                lore.add(Lang.replace(lang.plain("recipe.amount"),
                        "amount", entry.result().getAmount()));
            }
            lore.add(lang.plain("recipe.result-label"));
            resultMeta.setLore(lore);
            resultMeta.addItemFlags(ItemFlag.values());
            resultDisplay.setItemMeta(resultMeta);
        }
        inv.setItem(24, resultDisplay);

        // 信息面板
        inv.setItem(16, buildInfoItem(entry, key));
        inv.setItem(25, buildIngredientListItem(entry));

        // 底部控制栏
        int bottom = 45;
        for (int i = 0; i < 9; i++) {
            inv.setItem(bottom + i, filler);
        }
        inv.setItem(bottom + 4, BrowserGui.simpleItem(Material.ARROW, lang.plain("menu.back"),
                lang.lore("menu.back-lore")));
        inv.setItem(bottom + 8, BrowserGui.simpleItem(Material.BARRIER, lang.plain("menu.close"),
                lang.lore("menu.close-lore")));

        // 多条配方: 提供切换按钮
        if (recipes.size() > 1) {
            String counter = Lang.replace(lang.plain("recipe.variant-counter"),
                    "current", idx + 1, "total", recipes.size());
            if (idx > 0) {
                inv.setItem(bottom, BrowserGui.simpleItem(Material.ARROW,
                        lang.plain("recipe.variant-prev"),
                        List.of(counter)));
            }
            inv.setItem(bottom + 1, BrowserGui.simpleItem(Material.BOOK,
                    counter,
                    List.of(Lang.replace(lang.plain("recipe.variant-total"),
                            "total", recipes.size()))));
            if (idx < recipes.size() - 1) {
                inv.setItem(bottom + 2, BrowserGui.simpleItem(Material.ARROW,
                        lang.plain("recipe.variant-next"),
                        List.of(counter)));
            }
        }

        player.openInventory(inv);
    }

    /** 配方类型 / 合成方式信息。 */
    private ItemStack buildInfoItem(RecipeEntry entry, String key) {
        ItemStack item = new ItemStack(Material.CRAFTING_TABLE);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setDisplayName(Text.color("&b" + index.displayNameOf(key)));

        List<String> lore = new ArrayList<>();
        if (plugin.getConfig().getBoolean("recipe.show-recipe-type", true)) {
            lore.add(Lang.replace(lang.plain("recipe.type"), "type", typeName(entry)));
        }
        lore.add(stationHint(entry));
        lore.add("");
        if (entry.shapeless()) {
            lore.add(lang.plain("recipe.shapeless"));
        }
        if (entry.station() == RecipeEntry.Station.CRAFTING) {
            lore.add(lang.plain("recipe.grid-hint"));
        } else if (entry.station() == RecipeEntry.Station.FURNACE
                || entry.station() == RecipeEntry.Station.BLAST_FURNACE
                || entry.station() == RecipeEntry.Station.SMOKER
                || entry.station() == RecipeEntry.Station.CAMPFIRE) {
            lore.add(lang.plain("recipe.furnace-hint"));
        }

        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    /** 材料清单。 */
    private ItemStack buildIngredientListItem(RecipeEntry entry) {
        ItemStack item = new ItemStack(Material.CHEST);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setDisplayName(lang.plain("recipe.ingredients"));

        List<String> lore = new ArrayList<>();
        for (ItemStack ingredient : entry.ingredients()) {
            String name = RecipeIndex.displayName(ingredient);
            lore.add(Lang.replace(lang.plain("recipe.ingredient-line"),
                    "item", Text.color("&f" + name),
                    "amount", ingredient.getAmount()));
        }
        if (lore.isEmpty()) {
            lore.add("&7-");
        }
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    private String typeName(RecipeEntry entry) {
        return switch (entry.station()) {
            case CRAFTING -> lang.plain(entry.shapeless() ? "type.shapeless" : "type.shaped");
            case FURNACE -> lang.plain("type.furnace");
            case BLAST_FURNACE -> lang.plain("type.blast_furnace");
            case SMOKER -> lang.plain("type.smoker");
            case CAMPFIRE -> lang.plain("type.campfire");
            case STONECUTTING -> lang.plain("type.stonecutting");
            case SMITHING -> lang.plain("type.smithing");
            case SPECIAL -> lang.plain("type.special");
        };
    }

    private String stationHint(RecipeEntry entry) {
        return switch (entry.station()) {
            case CRAFTING -> lang.plain("recipe.source-workbench");
            case FURNACE, BLAST_FURNACE, SMOKER -> lang.plain("recipe.source-furnace");
            case CAMPFIRE -> lang.plain("recipe.source-campfire");
            case STONECUTTING -> lang.plain("recipe.source-stonecutting");
            case SMITHING -> lang.plain("recipe.source-smithing");
            case SPECIAL -> lang.plain("recipe.source-special");
        };
    }
}
