package com.lugark.sonos;

public final class RadioStation {
    private final String name;
    private final String url;

    public RadioStation(String name, String url) {
        this.name = name;
        this.url = url;
    }

    public String getName() {
        return name;
    }

    public String getUrl() {
        return url;
    }

    @Override
    public String toString() {
        return name;
    }
}
