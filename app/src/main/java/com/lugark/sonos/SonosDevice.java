package com.lugark.sonos;

public final class SonosDevice {
    private final String name;
    private final String model;
    private final String location;
    private final String udn;
    private final String avTransportUrl;
    private final String avTransportServiceType;
    private final String renderingControlUrl;
    private final String renderingControlServiceType;

    public SonosDevice(
            String name,
            String model,
            String location,
            String udn,
            String avTransportUrl,
            String avTransportServiceType,
            String renderingControlUrl,
            String renderingControlServiceType) {
        this.name = name;
        this.model = model;
        this.location = location;
        this.udn = udn;
        this.avTransportUrl = avTransportUrl;
        this.avTransportServiceType = avTransportServiceType;
        this.renderingControlUrl = renderingControlUrl;
        this.renderingControlServiceType = renderingControlServiceType;
    }

    public String getName() {
        return name;
    }

    public String getModel() {
        return model;
    }

    public String getLocation() {
        return location;
    }

    public String getUdn() {
        return udn;
    }

    public String getAvTransportUrl() {
        return avTransportUrl;
    }

    public String getAvTransportServiceType() {
        return avTransportServiceType;
    }

    public String getRenderingControlUrl() {
        return renderingControlUrl;
    }

    public String getRenderingControlServiceType() {
        return renderingControlServiceType;
    }

    @Override
    public String toString() {
        if (model == null || model.trim().isEmpty()) {
            return name;
        }
        return name + " · " + model;
    }
}
