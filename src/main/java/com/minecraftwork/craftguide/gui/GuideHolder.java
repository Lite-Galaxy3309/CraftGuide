package com.minecraftwork.craftguide.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * GUI 持有器。用 instanceof 判断界面类型,避免依赖标题字符串。
 */
public class GuideHolder implements InventoryHolder {

    public enum View {
        /** 物品列表 */
        BROWSER,
        /** 单条配方详情 */
        RECIPE
    }

    private final View view;
    /** 浏览页当前页码(从 0 开始)。 */
    private int page;
    /** 当前浏览的物品 key 列表快照。 */
    private java.util.List<String> keys = java.util.List.of();
    /** 搜索关键词(null 表示非搜索视图)。 */
    private String query;
    /** 详情页展示的物品 key 与配方下标。 */
    private String detailKey;
    private int recipeIndex;
    /** 详情页返回时应该回到的页码。 */
    private int returnPage;
    /** 详情页返回时应该恢复的搜索关键词(null 表示全部物品)。 */
    private String returnQuery;
    /** 详情页返回时应该恢复的物品列表快照。 */
    private java.util.List<String> returnKeys = java.util.List.of();

    private Inventory inventory;

    public GuideHolder(View view) {
        this.view = view;
    }

    public View view() {
        return view;
    }

    public int page() {
        return page;
    }

    public void page(int page) {
        this.page = page;
    }

    public java.util.List<String> keys() {
        return keys;
    }

    public void keys(java.util.List<String> keys) {
        this.keys = keys;
    }

    public String query() {
        return query;
    }

    public void query(String query) {
        this.query = query;
    }

    public String detailKey() {
        return detailKey;
    }

    public void detailKey(String detailKey) {
        this.detailKey = detailKey;
    }

    public int recipeIndex() {
        return recipeIndex;
    }

    public void recipeIndex(int recipeIndex) {
        this.recipeIndex = recipeIndex;
    }

    public int returnPage() {
        return returnPage;
    }

    public void returnPage(int returnPage) {
        this.returnPage = returnPage;
    }

    public String returnQuery() {
        return returnQuery;
    }

    public java.util.List<String> returnKeys() {
        return returnKeys;
    }

    /** 记录返回列表时应该恢复的浏览状态。 */
    public void setReturnState(java.util.List<String> keys, String query, int page) {
        this.returnKeys = java.util.List.copyOf(keys);
        this.returnQuery = query;
        this.returnPage = page;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }
}
