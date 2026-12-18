package com.minecraftwork.craftguide.util;

import org.bukkit.ChatColor;

import java.util.ArrayList;
import java.util.List;

/**
 * 颜色代码与文本处理工具。
 */
public final class Text {

    private Text() {
    }

    /** 翻译 &amp; 颜色代码。 */
    public static String color(String input) {
        if (input == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', input);
    }

    /** 批量翻译颜色代码。 */
    public static List<String> color(List<String> input) {
        List<String> out = new ArrayList<>(input.size());
        for (String line : input) {
            out.add(color(line));
        }
        return out;
    }

    /** 去掉所有颜色代码,用于搜索匹配。 */
    public static String stripColor(String input) {
        if (input == null) {
            return "";
        }
        return ChatColor.stripColor(color(input));
    }

    /**
     * 把名字规范化成便于搜索的形式: 转小写,去掉颜色代码、空格、下划线和连字符。
     */
    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String s = stripColor(input).toLowerCase();
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '_' || c == '-' || c == '\'' || c == '.') {
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }
}
