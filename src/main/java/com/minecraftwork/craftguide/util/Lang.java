package com.minecraftwork.craftguide.util;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 语言文件管理器。语言文件放在插件数据目录的 lang/ 下,首次运行会从 jar 内释放。
 */
public class Lang {

    private final JavaPlugin plugin;
    private FileConfiguration config;
    private FileConfiguration fallback;
    private String language = "zh_CN";

    public Lang(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** 加载指定语言文件。 */
    public void load(String language) {
        this.language = language == null || language.isBlank() ? "zh_CN" : language;

        File langDir = new File(plugin.getDataFolder(), "lang");
        if (!langDir.exists() && !langDir.mkdirs()) {
            plugin.getLogger().warning("无法创建语言文件夹: " + langDir.getAbsolutePath());
        }

        File file = new File(langDir, this.language + ".yml");
        if (!file.exists()) {
            // 从 jar 内释放默认语言文件
            String resource = "lang/" + this.language + ".yml";
            if (plugin.getResource(resource) != null) {
                plugin.saveResource(resource, false);
            } else {
                plugin.getLogger().warning("未知的语言 '" + this.language + "',回退到 zh_CN。");
                this.language = "zh_CN";
                file = new File(langDir, "zh_CN.yml");
                if (!file.exists()) {
                    plugin.saveResource("lang/zh_CN.yml", false);
                }
            }
        }

        this.config = YamlConfiguration.loadConfiguration(file);
        this.fallback = loadInternal("lang/zh_CN.yml");

        // 用 jar 内的默认值补齐玩家可能删掉的键
        FileConfiguration defaults = loadInternal("lang/" + this.language + ".yml");
        if (defaults != null) {
            this.config.setDefaults(defaults);
            this.config.options().copyDefaults(true);
        }
    }

    private FileConfiguration loadInternal(String resource) {
        InputStream in = plugin.getResource(resource);
        if (in == null) {
            return null;
        }
        return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    public String language() {
        return language;
    }

    /**
     * 取一条消息并翻译颜色代码。找不到时回退到内置中文,再找不到返回 key 本身。
     */
    public String raw(String key) {
        String value = config != null ? config.getString(key) : null;
        if (value == null && fallback != null) {
            value = fallback.getString(key);
        }
        return value == null ? key : value;
    }

    /** 取一条消息(带前缀)。 */
    public String msg(String key) {
        return Text.color(raw("prefix") + raw(key));
    }

    /** 取一条消息,不带前缀。 */
    public String plain(String key) {
        return Text.color(raw(key));
    }

    /**
     * 取一组 lore 行。同时兼容 YAML 列表和单行字符串(含换行的块标量)。
     */
    public List<String> lore(String key) {
        List<String> lines = config != null ? config.getStringList(key) : List.of();
        if (lines.isEmpty() && config != null && config.isString(key)) {
            lines = splitLines(config.getString(key, ""));
        }
        if (lines.isEmpty() && fallback != null) {
            lines = fallback.getStringList(key);
            if (lines.isEmpty() && fallback.isString(key)) {
                lines = splitLines(fallback.getString(key, ""));
            }
        }
        return Text.color(lines);
    }

    private List<String> splitLines(String raw) {
        List<String> out = new java.util.ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (String line : raw.split("\\R")) {
            out.add(line);
        }
        return out;
    }

    /** 占位符替换。 */
    public static String replace(String text, Object... pairs) {
        String out = text;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            out = out.replace("{" + pairs[i] + "}", String.valueOf(pairs[i + 1]));
        }
        return out;
    }
}
