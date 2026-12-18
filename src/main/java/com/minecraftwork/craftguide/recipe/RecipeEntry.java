package com.minecraftwork.craftguide.recipe;

import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * 一条可展示的合成配方。
 */
public final class RecipeEntry {

    /** 配方所在的操作台类型。 */
    public enum Station {
        CRAFTING,
        FURNACE,
        BLAST_FURNACE,
        SMOKER,
        CAMPFIRE,
        STONECUTTING,
        SMITHING,
        /** 数据驱动的特殊配方(烟火之星、烟火火箭、盔甲纹饰等),材料在运行时确定。 */
        SPECIAL
    }

    /** 产物(数量已按配方设置好)。 */
    private final ItemStack result;
    /** 3x3 网格摆放: 索引 0..8 对应左上到右下,null 表示空。 */
    private final ItemStack[] grid;
    /** 所有材料(用于展示"所需材料"列表)。 */
    private final List<ItemStack> ingredients;
    /** 是否无序合成。 */
    private final boolean shapeless;
    private final Station station;

    public RecipeEntry(ItemStack result, ItemStack[] grid, List<ItemStack> ingredients,
                       boolean shapeless, Station station) {
        this.result = result;
        this.grid = grid;
        this.ingredients = ingredients;
        this.shapeless = shapeless;
        this.station = station;
    }

    public ItemStack result() {
        return result;
    }

    public ItemStack[] grid() {
        return grid;
    }

    public List<ItemStack> ingredients() {
        return ingredients;
    }

    public boolean shapeless() {
        return shapeless;
    }

    public Station station() {
        return station;
    }
}
