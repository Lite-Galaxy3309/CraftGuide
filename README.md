# CraftGuide — 合成配方查询菜单（Paper 1.20.1）

用 `/craftguide` 打开一个箱子界面，浏览服务器上**所有可合成物品**的配方：
点物品进详情页，看到 3×3 摆位、产出数量、配方类型（工作台 / 熔炉 / 营火 / 锻造…）。

- **服务端**：Paper 1.20.1（`api-version: 1.20`）
- **构建**：Maven，产物 `target/CraftGuide-1.0.0.jar`
- **前置**：无

---

## 指令

| 指令 | 说明 |
|---|---|
| `/craftguide` | 打开配方查询菜单 |
| `/craftguide <物品名>` | 直接搜索并跳转到该物品 |
| `/craftguide reload` | 重载 `config.yml` 与语言文件 |
| `/cg`、`/recipes`、`/recipe` | 别名 |

## 权限

| 节点 | 默认 | 说明 |
|---|---|---|
| `craftguide.use` | true | 允许打开菜单 |
| `craftguide.reload` | op | 允许重载配置 |

---

## 配置

`plugins/CraftGuide/config.yml`：

| 键 | 说明 |
|---|---|
| `language` | `zh_CN` / `en_US`，对应 `lang/*.yml` |
| `gui.title` | 菜单标题（支持 `&` 颜色代码） |
| `gui.items-per-page` | 每页物品数，必须是 7 的倍数（推荐 28 / 35 / 42） |
| `gui.show-recipe-count` | 图标上是否显示该物品的配方数量 |
| `gui.only-craftable` | `true` 只显示能合成的；`false` 连原材料也显示 |
| `recipe.show-recipe-type` / `recipe.show-result-amount` | 详情页是否显示配方类型 / 产出数量 |
| `recipe.filler-material` | 详情页填充玻璃板材质 |
| `command.allow-reload` | 是否允许 `/craftguide reload` |
| `search.max-results` | 搜索结果上限 |

语言文本在 `lang/zh_CN.yml`、`lang/en_US.yml`，可直接改，不会因重载被覆盖。

---

## 实现要点

- `RecipeIndex` 在启用时把 Bukkit 的 `CraftingRecipe` / `FurnaceRecipe` / `CampfireRecipe` 等
  全部索引成 `RecipeEntry`，按产物 `Material` 分组。
- `BrowserGui` 分页渲染物品列表，`RecipeGui` 用 3×3 + 结果槽的版式还原配方摆位。
- 装饰用的填充物品名是两个 `&r`（只含格式码、没有可见字符）——刻意不用空字符串，
  否则 `hasDisplayName()` 为 false，客户端会退化成显示默认名。
- `GuiListener` 拦截菜单内的所有点击，防止玩家把 GUI 里的展示物品拿出来。

---

## 参考项目

本插件为原创实现，未移植任何上游代码；以下为本工作区内被参考/配套的项目：

- [GunSystem](https://github.com/Lite-Galaxy3309/GunSystem) — 同为 Paper 1.20.1、纯 Bukkit API 的箱子菜单插件，
  本插件的 GUI 分页与监听器写法与之保持一致。
- [Guide](https://github.com/Lite-Galaxy3309/Guide) — 通过软依赖 `CraftGuideHook` 把本插件的菜单挂进 `/guide` 便民菜单。
- [RecipeBook](https://minecraft.wiki/w/Recipe_book)（原版机制）— 菜单的交互参照原版配方书。

---

## 构建

```bat
mvn -f plugins\CraftGuide\pom.xml package
```

离线构建用工作区本地仓库：

```bat
mvn -s plugins\CraftGuide\maven-settings.xml -Dmaven.repo.local=tools\repos\m2repo package
```
