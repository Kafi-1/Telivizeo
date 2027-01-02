package com.kafi.tvplayer;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class M3UParser {
    private static final Pattern LOGO = Pattern.compile("tvg-logo=\"([^\"]*)\"");
    private static final Pattern GROUP = Pattern.compile("group-title=\"([^\"]*)\"");
    private static final Pattern TVG_NAME = Pattern.compile("tvg-name=\"([^\"]*)\"");

    public static List<Channel> parse(String text) {
        List<Channel> list = new ArrayList<>();
        if (text == null) return list;
        String[] lines = text.split("\\r?\\n");
        String curName = null;
        String curLogo = "";
        String curGroup = "";
        String curUa = "";
        String curRef = "";
        String curCookie = "";
        String curLicense = "";
        String curLicenseHeaders = "";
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
                if (curName.isEmpty()) {
                    Matcher n = TVG_NAME.matcher(line);
                    curName = n.find() ? n.group(1) : "";
                }
            } else if (line.startsWith("#EXTGRP:")) {
                if (curGroup.isEmpty()) curGroup = line.substring("#EXTGRP:".length()).trim();
            } else if (line.startsWith("#EXTVLCOPT:")) {
                String opt = line.substring("#EXTVLCOPT:".length()).trim();
                String lower = opt.toLowerCase();
                if (lower.startsWith("http-user-agent=")) {
                    curUa = opt.substring("http-user-agent=".length()).trim();
                } else if (lower.startsWith("http-referrer=")) {
                    curRef = opt.substring("http-referrer=".length()).trim();
                } else if (lower.startsWith("http-referer=")) {
                    curRef = opt.substring("http-referer=".length()).trim();
                } else if (lower.startsWith("http-cookie=")) {
                    curCookie = opt.substring("http-cookie=".length()).trim();
                }
            } else if (line.startsWith("#EXTHTTP:")) {
                String json = line.substring("#EXTHTTP:".length()).trim();
                try {
                    JSONObject o = new JSONObject(json);
                    Iterator<String> it = o.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        String v = o.optString(k, "");
                        if (v.isEmpty()) continue;
                        String kl = k.toLowerCase();
                        if (kl.equals("user-agent") || kl.equals("user_agent")) curUa = v;
                        else if (kl.equals("referer") || kl.equals("referrer")) curRef = v;
                        else if (kl.equals("cookie")) curCookie = v;
                    }
                } catch (Exception ignored) {
                }
            } else if (line.startsWith("#KODIPROP:")) {
                String prop = line.substring("#KODIPROP:".length()).trim();
                String lower = prop.toLowerCase();
                if (lower.startsWith("inputstream.adaptive.license_key=")) {
                    String val = prop.substring("inputstream.adaptive.license_key=".length()).trim();
                    String[] parts = val.split("\\|");
                    if (parts.length > 0) {
                        String u = parts[0].trim();
                        if (u.startsWith("http://") || u.startsWith("https://")) {
                            curLicense = u;
                            StringBuilder hb = new StringBuilder();
                            for (int i = 1; i < parts.length; i++) {
                                String p = parts[i].trim();
                                if (p.isEmpty() || p.contains(":")) {
                                    if (p.contains(":")) {
                                        if (hb.length() > 0) hb.append('|');
                                        hb.append(p);
                                    }
                                }
                            }
                            curLicenseHeaders = hb.toString();
                        }
                    }
                }
            } else if (line.startsWith("#")) {
                // skip other directives (#EXTM3U, comments)
            } else if (line.contains("://") || line.startsWith("/")) {
                Channel ch = (curName != null)
                        ? new Channel(curName, curLogo, curGroup, line, null)
                        : new Channel(line, "", "", line, null);
                ch.userAgent = curUa;
                ch.referer = curRef;
                ch.cookie = curCookie;
                ch.licenseUrl = curLicense;
                ch.licenseHeaders = curLicenseHeaders;
                list.add(ch);
                curName = null;
                curLogo = "";
                curGroup = "";
                curUa = "";
                curRef = "";
                curCookie = "";
                curLicense = "";
                curLicenseHeaders = "";
            }
        }
        return list;
    }
}
