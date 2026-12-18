package com.minecraftwork.craftguide;

import com.minecraftwork.craftguide.command.CraftGuideCommand;
import com.minecraftwork.craftguide.gui.BrowserGui;
import com.minecraftwork.craftguide.listener.GuiListener;
import com.minecraftwork.craftguide.recipe.RecipeIndex;
import com.minecraftwork.craftguide.util.Lang;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * CraftGuide 主类。
 *
 * 指令: /craftguide  - 打开合成配方箱子菜单
 */
public class CraftGuidePlugin extends JavaPlugin {

    private Lang lang;
    private RecipeIndex index;
    private BrowserGui browserGui;

    /** 正在等待聊天栏输入搜索关键词的玩家。 */
    private final Set<UUID> awaitingSearch = Collections.synchronizedSet(new HashSet<>());

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.lang = new Lang(this);
        this.lang.load(getConfig().getString("language", "zh_CN"));

        this.index = new RecipeIndex(this);
        this.browserGui = new BrowserGui(this);

        // 注册事件
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);

        // 注册指令
        PluginCommand command = getCommand("craftguide");
        if (command != null) {
            CraftGuideCommand executor = new CraftGuideCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        } else {
            getLogger().severe("无法注册 /craftguide 指令,请检查 plugin.yml。");
        }

        // 配方表在服务器启动完成后才完全可用,延迟到下一 tick 建立索引
        getServer().getScheduler().runTask(this, () -> {
            int count = index.rebuild();
            getLogger().info("CraftGuide 已启用,共索引 " + count + " 条配方。");
        });
    }

    @Override
    public void onDisable() {
        awaitingSearch.clear();
        getLogger().info("CraftGuide 已卸载。");
    }

    /** 重新加载配置、语言与配方索引。 */
    public void reloadEverything() {
        reloadConfig();
        lang.load(getConfig().getString("language", "zh_CN"));
        index.rebuild();
    }

    public Lang lang() {
        return lang;
    }

    public RecipeIndex index() {
        return index;
    }

    public BrowserGui browserGui() {
        return browserGui;
    }

    public Set<UUID> awaitingSearch() {
        return awaitingSearch;
    }

    /** config 中的 gui.only-craftable 设置。 */
    public boolean onlyCraftable() {
        return getConfig().getBoolean("gui.only-craftable", true);
    }

    /** 打开默认(非搜索)的物品列表。 */
    public void openBrowser(org.bukkit.entity.Player player) {
        browserGui().open(player, index().keys(onlyCraftable()), null, 0);
    }

    /** 按当前配置搜索并返回结果。 */
    public java.util.List<String> search(String query) {
        java.util.List<String> results = index().search(query, onlyCraftable());
        int max = getConfig().getInt("search.max-results", 210);
        if (results.size() > max) {
            results = new java.util.ArrayList<>(results.subList(0, max));
        }
        return results;
    }
}
