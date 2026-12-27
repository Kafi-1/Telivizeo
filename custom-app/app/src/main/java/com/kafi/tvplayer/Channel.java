package com.kafi.tvplayer;

public class Channel {
    public final String name;
    public final String logo;
    public final String group;
    public final String url;
    public final String fallbackUrl;

    public Channel(String name, String logo, String group, String url, String fallbackUrl) {
        this.name = name == null ? "" : name;
        this.logo = logo == null ? "" : logo;
        this.group = group == null ? "" : group;
        this.url = url;
        this.fallbackUrl = fallbackUrl;
    }
}
