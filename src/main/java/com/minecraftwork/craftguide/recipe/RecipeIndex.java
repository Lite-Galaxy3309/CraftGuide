package com.minecraftwork.craftguide.recipe;

import com.minecraftwork.craftguide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ComplexRecipe;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.StonecuttingRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务器配方索引。启动时扫描 Bukkit 的全部配方并建立缓存,
 * 按产物物品分组,供 GUI 快速查询。
 */
public class RecipeIndex {

    private final JavaPlugin plugin;

    /** 产物 key(材料名 + 自定义名规范化) -> 配方列表。 */
    private final Map<String, List<RecipeEntry>> byResultKey = new LinkedHashMap<>();
    /** 可用于查询的物品图标,按产物 key 索引。 */
    private final Map<String, ItemStack> iconByKey = new LinkedHashMap<>();
    /** 全部可合成物品 key 的排序列表(按显示名拼音/字母排序)。 */
    private final List<String> sortedKeys = new ArrayList<>();

    public RecipeIndex(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** 重建索引。返回收录的配方总数。 */
    public int rebuild() {
        byResultKey.clear();
        iconByKey.clear();
        sortedKeys.clear();

        int recipeCount = 0;
        Iterator<Recipe> iterator = Bukkit.getServer().recipeIterator();
        while (iterator.hasNext()) {
            Recipe recipe = iterator.next();
            if (recipe == null) {
                continue;
            }
            ItemStack result = safeResult(recipe);
            if (result == null || result.getType().isAir()) {
                continue;
            }
            RecipeEntry entry = convert(recipe, result);
            if (entry == null) {
                continue;
            }
            String key = keyOf(result);
            byResultKey.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
            iconByKey.putIfAbsent(key, cleanIcon(result));
            recipeCount++;
        }

        sortedKeys.addAll(byResultKey.keySet());
        sortedKeys.sort(Comparator.comparing(this::displayNameOf, String.CASE_INSENSITIVE_ORDER));

        plugin.getLogger().info("已收录 " + recipeCount + " 条配方,涉及 " + sortedKeys.size() + " 种物品。");
        return recipeCount;
    }

    /** 某个产物对应的全部配方。 */
    public List<RecipeEntry> recipesOf(String key) {
        return byResultKey.getOrDefault(key, List.of());
    }

    /** 该产物图标。 */
    public ItemStack iconOf(String key) {
        ItemStack icon = iconByKey.get(key);
        return icon == null ? new ItemStack(Material.STONE) : icon.clone();
    }

    /** 所有可合成物品的 key(已排序)。 */
    public List<String> allKeys() {
        return sortedKeys;
    }

    /**
     * 按配置过滤后的物品 key 列表。
     *
     * @param onlyCraftable true 时只保留至少有一条配方的物品
     */
    public List<String> keys(boolean onlyCraftable) {
        if (!onlyCraftable) {
            return sortedKeys;
        }
        List<String> out = new ArrayList<>(sortedKeys.size());
        for (String key : sortedKeys) {
            if (!recipesOf(key).isEmpty()) {
                out.add(key);
            }
        }
        return out;
    }

    /** 物品显示名。 */
    public String displayNameOf(String key) {
        ItemStack icon = iconByKey.get(key);
        if (icon == null) {
            return key;
        }
        String name = displayName(icon);
        return name == null || name.isBlank() ? prettyMaterial(icon.getType()) : name;
    }

    /**
     * 关键词搜索。匹配显示名、材料名以及本地化名。
     *
     * @param onlyCraftable true 时只在有配方的物品里搜索
     */
    public List<String> search(String query, boolean onlyCraftable) {
        String q = Text.normalize(query);
        List<String> exact = new ArrayList<>();
        List<String> prefix = new ArrayList<>();
        List<String> contains = new ArrayList<>();
        if (q.isEmpty()) {
            return List.of();
        }
        for (String key : sortedKeys) {
            if (onlyCraftable && recipesOf(key).isEmpty()) {
                continue;
            }
            String display = Text.normalize(displayNameOf(key));
            String material = Text.normalize(key);
            String localized = Text.normalize(localizedName(key));
            if (display.equals(q) || material.equals(q) || localized.equals(q)) {
                exact.add(key);
            } else if (display.startsWith(q) || material.startsWith(q) || localized.startsWith(q)) {
                prefix.add(key);
            } else if (display.contains(q) || material.contains(q) || localized.contains(q)) {
                contains.add(key);
            }
        }
        List<String> out = new ArrayList<>(exact.size() + prefix.size() + contains.size());
        out.addAll(exact);
        out.addAll(prefix);
        out.addAll(contains);
        return out;
    }

    /**
     * 物品 key: 材料名(+ 自定义模型数据/自定义名,用于区分同材料不同物品)。
     */
    public static String keyOf(ItemStack stack) {
        StringBuilder sb = new StringBuilder(stack.getType().name());
        if (stack.hasItemMeta()) {
            var meta = stack.getItemMeta();
            if (meta != null) {
                if (meta.hasCustomModelData()) {
                    sb.append('#').append(meta.getCustomModelData());
                }
                if (meta.hasDisplayName()) {
                    sb.append('@').append(meta.getDisplayName());
                }
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // 内部实现
    // ------------------------------------------------------------------

    private String localizedName(String key) {
        ItemStack icon = iconByKey.get(key);
        if (icon == null) {
            return key;
        }
        try {
            return icon.getType().getKey().getKey();
        } catch (Throwable ignored) {
            return key;
        }
    }

    private RecipeEntry convert(Recipe recipe, ItemStack result) {
        // 特殊配方(烟火之星/烟火火箭/盔甲纹饰等)产物是运行时动态生成的,
        // 没有固定的网格摆放,展示为"特殊配方"。
        boolean complex = recipe instanceof ComplexRecipe;
        try {
            if (recipe instanceof ShapedRecipe shaped) {
                return fromShaped(shaped, result);
            }
            if (recipe instanceof ShapelessRecipe shapeless) {
                return fromShapeless(shapeless, result);
            }
            if (recipe instanceof StonecuttingRecipe stonecutting) {
                return fromStonecutting(stonecutting, result);
            }
            if (recipe instanceof SmithingTransformRecipe transform) {
                return fromSmithingTransform(transform, result);
            }
            if (recipe instanceof SmithingRecipe smithing) {
                return fromSmithing(smithing, result);
            }
            if (recipe instanceof CookingRecipe<?> cooking) {
                // FurnaceRecipe / BlastFurnaceRecipe / SmokerRecipe / CampfireRecipe 均继承 CookingRecipe
                return fromCooking(cooking, result, stationOf(cooking));
            }
            if (recipe instanceof FurnaceRecipe furnace) {
                return fromFurnace(furnace, result);
            }
            if (complex) {
                return fromComplex(result);
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("转换配方失败 (" + recipe.getClass().getSimpleName() + "): " + t);
        }
        // 兜底: 未知配方类型也不丢弃,以"特殊配方"形式收录,
        // 保证列表不会漏掉任何可合成物品。
        return fromComplex(result);
    }

    /**
     * 数据驱动的特殊配方。产物本身是模板物品,材料在合成时决定,
     * 因此只展示产物并给出提示。
     */
    private RecipeEntry fromComplex(ItemStack result) {
        ItemStack[] grid = new ItemStack[9];
        return new RecipeEntry(result.clone(), grid, List.of(), true, RecipeEntry.Station.SPECIAL);
    }

    /** 锻造台升级配方(下界合金等): 模板 + 基础物品 + 添加物。 */
    private RecipeEntry fromSmithingTransform(SmithingTransformRecipe recipe, ItemStack result) {
        ItemStack[] grid = new ItemStack[9];
        try {
            grid[0] = representChoice(recipe.getTemplate());
            grid[1] = representChoice(recipe.getBase());
            grid[2] = representChoice(recipe.getAddition());
        } catch (Throwable ignored) {
            // 方法不可用时退化为空网格
        }
        return new RecipeEntry(result.clone(), grid, collapse(grid), true,
                RecipeEntry.Station.SMITHING);
    }

    private ItemStack safeResult(Recipe recipe) {
        try {
            return recipe.getResult();
        } catch (Throwable t) {
            return null;
        }
    }

    private RecipeEntry fromShaped(ShapedRecipe recipe, ItemStack result) {
        ItemStack[] grid = new ItemStack[9];
        Map<Character, RecipeChoice> choiceMap = recipe.getChoiceMap();
        String[] shape = recipe.getShape();

        for (int row = 0; row < shape.length && row < 3; row++) {
            String line = shape[row];
            for (int col = 0; col < line.length() && col < 3; col++) {
                char c = line.charAt(col);
                if (c == ' ') {
                    continue;
                }
                RecipeChoice choice = choiceMap.get(c);
                ItemStack display = representChoice(choice);
                if (display != null) {
                    grid[row * 3 + col] = display;
                }
            }
        }

        // 居中 3x3 网格(很多配方写在 2x2 里,视觉上放到中间更好看)
        centerGrid(grid);

        List<ItemStack> ingredients = collapse(grid);
        return new RecipeEntry(result.clone(), grid, ingredients, false, RecipeEntry.Station.CRAFTING);
    }

    /** 如果网格只占用左上角,整体平移到中间。 */
    private void centerGrid(ItemStack[] grid) {
        int minRow = 3;
        int maxRow = -1;
        int minCol = 3;
        int maxCol = -1;
        for (int i = 0; i < 9; i++) {
            if (grid[i] != null) {
                int row = i / 3;
                int col = i % 3;
                minRow = Math.min(minRow, row);
                maxRow = Math.max(maxRow, row);
                minCol = Math.min(minCol, col);
                maxCol = Math.max(maxCol, col);
            }
        }
        if (maxRow < 0) {
            return;
        }
        int height = maxRow - minRow + 1;
        int width = maxCol - minCol + 1;
        if (height >= 3 && width >= 3) {
            return;
        }
        int offsetRow = (3 - height) / 2;
        int offsetCol = (3 - width) / 2;
        if (offsetRow == minRow && offsetCol == minCol) {
            return;
        }
        ItemStack[] moved = new ItemStack[9];
        for (int i = 0; i < 9; i++) {
            if (grid[i] == null) {
                continue;
            }
            int row = i / 3;
            int col = i % 3;
            int newRow = row - minRow + offsetRow;
            int newCol = col - minCol + offsetCol;
            if (newRow >= 0 && newRow < 3 && newCol >= 0 && newCol < 3) {
                moved[newRow * 3 + newCol] = grid[i];
            }
        }
        System.arraycopy(moved, 0, grid, 0, 9);
    }

    private RecipeEntry fromShapeless(ShapelessRecipe recipe, ItemStack result) {
        List<ItemStack> ingredientList = new ArrayList<>();
        for (RecipeChoice choice : recipe.getChoiceList()) {
            ItemStack display = representChoice(choice);
            if (display != null) {
                ingredientList.add(display);
            }
        }

        // 无序配方按顺序放进网格前几个格子,方便一眼看出需要什么
        ItemStack[] grid = new ItemStack[9];
        for (int i = 0; i < ingredientList.size() && i < 9; i++) {
            grid[i] = ingredientList.get(i).clone();
        }
        List<ItemStack> ingredients = collapse(grid);
        return new RecipeEntry(result.clone(), grid, ingredients, true, RecipeEntry.Station.CRAFTING);
    }

    private RecipeEntry fromStonecutting(StonecuttingRecipe recipe, ItemStack result) {
        ItemStack input = representChoice(recipe.getInputChoice());
        ItemStack[] grid = new ItemStack[9];
        grid[4] = input; // 放在正中间
        List<ItemStack> ingredients = collapse(grid);
        return new RecipeEntry(result.clone(), grid, ingredients, true, RecipeEntry.Station.STONECUTTING);
    }

    private RecipeEntry fromSmithing(SmithingRecipe recipe, ItemStack result) {
        ItemStack[] grid = new ItemStack[9];
        try {
            grid[0] = representChoice(recipe.getBase());
            grid[1] = representChoice(recipe.getAddition());
        } catch (Throwable ignored) {
            // 某些版本方法名不同,忽略
        }
        List<ItemStack> ingredients = collapse(grid);
        return new RecipeEntry(result.clone(), grid, ingredients, true, RecipeEntry.Station.SMITHING);
    }

    private RecipeEntry fromCooking(CookingRecipe<?> recipe, ItemStack result, RecipeEntry.Station station) {
        ItemStack input = representChoice(recipe.getInputChoice());
        ItemStack[] grid = new ItemStack[9];
        grid[4] = input;
        List<ItemStack> ingredients = collapse(grid);
        return new RecipeEntry(result.clone(), grid, ingredients, true, station);
    }

    private RecipeEntry fromFurnace(FurnaceRecipe recipe, ItemStack result) {
        ItemStack input = representChoice(recipe.getInputChoice());
        ItemStack[] grid = new ItemStack[9];
        grid[4] = input;
        List<ItemStack> ingredients = collapse(grid);
        return new RecipeEntry(result.clone(), grid, ingredients, true, RecipeEntry.Station.FURNACE);
    }

    private RecipeEntry.Station stationOf(CookingRecipe<?> cooking) {
        String simple = cooking.getClass().getSimpleName().toLowerCase();
        if (simple.contains("blast")) {
            return RecipeEntry.Station.BLAST_FURNACE;
        }
        if (simple.contains("smoker")) {
            return RecipeEntry.Station.SMOKER;
        }
        if (simple.contains("campfire")) {
            return RecipeEntry.Station.CAMPFIRE;
        }
        return RecipeEntry.Station.FURNACE;
    }

    /** 把 RecipeChoice 转成用于展示的代表物品。 */
    private ItemStack representChoice(RecipeChoice choice) {
        if (choice == null) {
            return null;
        }
        try {
            ItemStack stack = choice.getItemStack();
            if (stack != null && !stack.getType().isAir()) {
                return stack.clone();
            }
        } catch (Throwable ignored) {
            // MaterialChoice 之外的类型继续走下面
        }
        if (choice instanceof RecipeChoice.MaterialChoice materialChoice) {
            List<Material> materials = materialChoice.getChoices();
            if (!materials.isEmpty()) {
                return new ItemStack(materials.get(0));
            }
        }
        return null;
    }

    /** 把网格里的材料去重合并成"所需材料"列表。 */
    private List<ItemStack> collapse(ItemStack[] grid) {
        Map<String, ItemStack> merged = new LinkedHashMap<>();
        for (ItemStack stack : grid) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            String key = keyOf(stack);
            ItemStack existing = merged.get(key);
            if (existing == null) {
                ItemStack copy = stack.clone();
                copy.setAmount(1);
                merged.put(key, copy);
            } else {
                existing.setAmount(existing.getAmount() + 1);
            }
        }
        return new ArrayList<>(merged.values());
    }

    private ItemStack cleanIcon(ItemStack result) {
        ItemStack icon = result.clone();
        icon.setAmount(1);
        return icon;
    }

    /** 取物品显示名(自定义名优先,否则本地化名)。 */
    public static String displayName(ItemStack stack) {
        if (stack.hasItemMeta()) {
            var meta = stack.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                return meta.getDisplayName();
            }
        }
        return prettyMaterial(stack.getType());
    }

    /** 把材料名变成可读文本: OAK_PLANKS -> Oak Planks。 */
    public static String prettyMaterial(Material material) {
        String name = material.name().toLowerCase().replace('_', ' ');
        StringBuilder sb = new StringBuilder(name.length());
        boolean upper = true;
        for (char c : name.toCharArray()) {
            if (upper && Character.isLetter(c)) {
                sb.append(Character.toUpperCase(c));
                upper = false;
            } else {
                sb.append(c);
                if (c == ' ') {
                    upper = true;
                }
            }
        }
        return sb.toString();
    }
}
