package com.minecraftwork.craftguide.gui;

import com.minecraftwork.craftguide.CraftGuidePlugin;
import com.minecraftwork.craftguide.recipe.RecipeEntry;
import com.minecraftwork.craftguide.recipe.RecipeIndex;
import com.minecraftwork.craftguide.util.Lang;
import com.minecraftwork.craftguide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * 物品列表 GUI(箱子菜单)。分页显示所有可合成物品,点击进入配方详情。
 */
public class BrowserGui {

    /**
     * 装饰物品用的"不可见名字"。
     *
     * 由两个 &r (ChatColor.RESET) 组成,只含格式代码、不含任何可见字符,
     * 因此渲染出来是空白。刻意不用 "" 或 null —— 那样 hasDisplayName()
     * 会变成 false,客户端会回退显示"灰色染色玻璃板"之类的默认名。
     */
    private static final String HIDDEN_NAME = ChatColor.RESET.toString() + ChatColor.RESET;

    private final CraftGuidePlugin plugin;
    private final Lang lang;
    private final RecipeIndex index;

    public BrowserGui(CraftGuidePlugin plugin) {
        this.plugin = plugin;
        this.lang = plugin.lang();
        this.index = plugin.index();
    }

    public Lang lang() {
        return lang;
    }

    /** 每页物品数量。 */
    public int perPage() {
        int configured = plugin.getConfig().getInt("gui.items-per-page", 28);
        // 保证是 7 的倍数且至少 7
        configured = Math.max(7, configured - configured % 7);
        return configured;
    }

    /** 打开浏览界面。 */
    public void open(Player player, List<String> keys, String query, int page) {
        int perPage = perPage();
        int pages = Math.max(1, (int) Math.ceil(keys.size() / (double) perPage));
        page = Math.max(0, Math.min(page, pages - 1));

        int rows = perPage / 7 + 2;
        String title = query == null
                ? lang.plain("menu.title")
                : Lang.replace(lang.plain("menu.search-title"), "query", query);

        GuideHolder holder = new GuideHolder(GuideHolder.View.BROWSER);
        holder.keys(keys);
        holder.query(query);
        holder.page(page);

        Inventory inv = Bukkit.createInventory(holder, rows * 9, title);
        holder.setInventory(inv);

        // 物品区: 第 1 行到倒数第 2 行
        int start = page * perPage;
        for (int slot = 0; slot < perPage; slot++) {
            int indexInList = start + slot;
            if (indexInList >= keys.size()) {
                break;
            }
            String key = keys.get(indexInList);
            inv.setItem(slot, buildIcon(key));
        }

        // 空列表提示
        if (keys.isEmpty()) {
            inv.setItem(perPage / 2, simpleItem(Material.BARRIER,
                    lang.plain("menu.empty"), List.of(lang.plain("menu.empty-lore"))));
        }

        // 底部控制栏
        int bottom = rows * 9 - 9;
        fillBottom(inv, bottom, page, pages, keys.size());

        player.openInventory(inv);
    }

    /** 构建物品列表里的图标。 */
    private ItemStack buildIcon(String key) {
        ItemStack icon = index.iconOf(key);
        List<RecipeEntry> recipes = index.recipesOf(key);
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) {
            return icon;
        }

        if (!meta.hasDisplayName()) {
            meta.setDisplayName(Text.color("&f" + index.displayNameOf(key)));
        }

        List<String> lore = new ArrayList<>();
        lore.add("");
        if (recipes.isEmpty()) {
            lore.add(lang.plain("item.not-craftable"));
        } else {
            lore.add(lang.plain("item.craftable"));
            if (plugin.getConfig().getBoolean("gui.show-recipe-count", true)) {
                lore.add(Lang.replace(lang.plain("item.recipe-count"), "count", recipes.size()));
            }
            lore.add("");
            lore.add(lang.plain("item.click-view"));
        }

        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.values());
        icon.setItemMeta(meta);
        return icon;
    }

    /** 底部控制栏。 */
    private void fillBottom(Inventory inv, int bottom, int page, int pages, int total) {
        Material fillerMaterial = Material.matchMaterial(
                plugin.getConfig().getString("recipe.filler-material", "GRAY_STAINED_GLASS_PANE"));
        if (fillerMaterial == null || !fillerMaterial.isItem()) {
            fillerMaterial = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack filler = filler(fillerMaterial);

        for (int i = 0; i < 9; i++) {
            inv.setItem(bottom + i, filler);
        }

        // 上一页
        if (page > 0) {
            inv.setItem(bottom, simpleItem(Material.ARROW, lang.plain("menu.prev"),
                    List.of(Lang.replace(lang.plain("menu.prev-lore"), "page", page))));
        } else {
            inv.setItem(bottom, simpleItem(Material.GRAY_DYE, lang.plain("menu.prev"),
                    List.of(lang.plain("menu.prev-lore").replace("{page}", String.valueOf(page + 1)))));
        }

        // 页码信息
        inv.setItem(bottom + 4, simpleItem(Material.PAPER,
                Lang.replace(lang.plain("menu.page-info"), "page", page + 1, "pages", pages),
                List.of(Lang.replace(lang.plain("menu.page-info-lore"), "total", total))));

        // 下一页
        if (page < pages - 1) {
            inv.setItem(bottom + 8, simpleItem(Material.ARROW, lang.plain("menu.next"),
                    List.of(Lang.replace(lang.plain("menu.next-lore"), "page", page + 2))));
        } else {
            inv.setItem(bottom + 8, simpleItem(Material.GRAY_DYE, lang.plain("menu.next"),
                    List.of(Lang.replace(lang.plain("menu.next-lore"), "page", page + 1))));
        }

        // 搜索按钮
        inv.setItem(bottom + 2, simpleItem(Material.COMPASS, lang.plain("menu.search-button"),
                lang.lore("menu.search-button-lore")));

        // 说明按钮
        inv.setItem(bottom + 3, simpleItem(Material.BOOK, lang.plain("menu.info"),
                buildInfoLore(total)));

        // 关闭按钮
        inv.setItem(bottom + 6, simpleItem(Material.BARRIER, lang.plain("menu.close"),
                lang.lore("menu.close-lore")));
    }

    private List<String> buildInfoLore(int total) {
        List<String> lore = new ArrayList<>(lang.lore("menu.info-lore"));
        lore.add("");
        lore.add(Lang.replace(lang.plain("menu.page-info-lore"), "total", total));
        return lore;
    }

    /** 构建一个简单的按钮物品。 */
    public static ItemStack simpleItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(lore);
            }
            meta.addItemFlags(ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * 构建一个纯装饰物品(玻璃板填充、指向产物的箭头等)。
     *
     * 这些物品只用来撑版式,名字必须不可见,否则鼠标悬停时会弹出
     * "灰色染色玻璃板"之类的废话。
     *
     * 实现要点:名字要设成"只含格式代码、不含可见字符"的串(&r&r),
     * 而不能设成 "" 或干脆不设。区别在于 hasDisplayName():
     *  - 设了 &r&r  -> hasDisplayName() == true,客户端认为该物品有自定义名,
     *                  只是这个名字渲染出来是空的 -> 真正隐藏。
     *  - 设成 "" 或 null -> hasDisplayName() == false,客户端会回退显示
     *                  物品的默认本地化名 -> 反而暴露。
     * (已在 Paper 1.20.1 上实测确认这一行为。)
     *
     * 同时加满 ItemFlag 并清空 lore,避免出现耐久条、附魔光效等附加提示。
     */
    public static ItemStack filler(Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(HIDDEN_NAME);
            meta.setLore(null);
            // 隐藏耐久、附魔、属性、可破坏方块等全部附加提示
            meta.addItemFlags(ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }
}
