package com.kafi.tvplayer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class M3UParser {
    private static final Pattern LOGO = Pattern.compile("tvg-logo=\"([^\"]*)\"");
    private static final Pattern GROUP = Pattern.compile("group-title=\"([^\"]*)\"");

    public static List<Channel> parse(String text) {
        List<Channel> list = new ArrayList<>();
        String[] lines = text.split("\\r?\\n");
        String curName = null;
        String curLogo = "";
        String curGroup = "";
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF")) {
                Matcher m = LOGO.matcher(line);
                curLogo = m.find() ? m.group(1) : "";
                Matcher g = GROUP.matcher(line);
                curGroup = g.find() ? g.group(1) : "";
                int comma = line.lastIndexOf(',');
                curName = comma >= 0 ? line.substring(comma + 1).trim() : "";
            } else if (line.startsWith("#")) {
                // skip other directives
            } else if (line.startsWith("http")) {
                if (curName != null) {
                    list.add(new Channel(curName, curLogo, curGroup, line, null));
                } else {
                    list.add(new Channel(line, "", "", line, null));
                }
                curName = null;
                curLogo = "";
                curGroup = "";
            }
        }
        return list;
    }
}
