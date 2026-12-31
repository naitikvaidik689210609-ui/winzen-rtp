package com.winzen.winzenrtp.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public final class TextUtil {

    private static final String SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";
    private static volatile boolean smallCaps = true;

    public static void setSmallCaps(boolean enabled) {
        smallCaps = enabled;
    }

    /** Converts letters to small caps, leaving MiniMessage tags and color codes untouched. */
    public static String style(String text) {
        if (!smallCaps) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int end = c == '<' ? text.indexOf('>', i) : -1;
            if (end >= 0) {
                out.append(text, i, end + 1);
                i = end;
            } else if (c == '&' && i + 1 < text.length()) {
                out.append(c).append(text.charAt(++i));
            } else {
                char lower = Character.toLowerCase(c);
                out.append(lower >= 'a' && lower <= 'z' ? SMALL.charAt(lower - 'a') : c);
            }
        }
        return out.toString();
    }

    private TextUtil() {
    }

    /** pairs: name1, value1, name2, value2 ... */
    public static Component parse(String raw, String... pairs) {
        TagResolver.Builder resolvers = TagResolver.builder();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            resolvers.resolver(Placeholder.unparsed(pairs[i],
                    pairs[i].equals("usage") ? pairs[i + 1] : style(pairs[i + 1])));
        }
        raw = style(raw.replace("{phase}", "0"));
        if (raw.indexOf('&') >= 0 && raw.indexOf('<') < 0) {
            return LegacyComponentSerializer.legacyAmpersand().deserialize(raw);
        }
        return MiniMessage.miniMessage().deserialize(raw, resolvers.build());
    }

    public static Component item(String raw, String... pairs) {
        return parse(raw, pairs).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
