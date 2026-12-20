package com.lugark.sonos;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class SonosControl {
    private final SonosDevice device;

    public SonosControl(SonosDevice device) {
        this.device = device;
    }

    public static SonosDevice loadDevice(String location) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(location).openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.setRequestMethod("GET");
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                return null;
            }
            String xml;
            try (InputStream input = connection.getInputStream()) {
                xml = readFully(input);
            }
            return parseDeviceDescription(location, xml);
        } finally {
            connection.disconnect();
        }
    }

    public void playRadio(String streamUrl) throws IOException {
        setAvTransportUri("x-rincon-mp3radio://" + streamUrl);
        play();
    }

    public void play() throws IOException {
        soap(device.getAvTransportUrl(), device.getAvTransportServiceType(), "Play",
                "<InstanceID>0</InstanceID><Speed>1</Speed>");
    }

    public void pause() throws IOException {
        soap(device.getAvTransportUrl(), device.getAvTransportServiceType(), "Pause",
                "<InstanceID>0</InstanceID>");
    }

    public void stop() throws IOException {
        soap(device.getAvTransportUrl(), device.getAvTransportServiceType(), "Stop",
                "<InstanceID>0</InstanceID>");
    }

    public int volumeUp() throws IOException {
        int volume = Math.min(100, getVolume() + 5);
        setVolume(volume);
        return volume;
    }

    public int volumeDown() throws IOException {
        int volume = Math.max(0, getVolume() - 5);
        setVolume(volume);
        return volume;
    }

    public boolean toggleMute() throws IOException {
        boolean muted = !getMute();
        setMute(muted);
        return muted;
    }

    public int getVolume() throws IOException {
        String response = soap(device.getRenderingControlUrl(), device.getRenderingControlServiceType(), "GetVolume",
                "<InstanceID>0</InstanceID><Channel>Master</Channel>");
        String value = firstText(response, "Volume");
        if (value == null) {
            throw new IOException("Sonos lieferte keine Lautstärke");
        }
        return Integer.parseInt(value.trim());
    }

    public void setVolume(int volume) throws IOException {
        int clamped = Math.max(0, Math.min(100, volume));
        soap(device.getRenderingControlUrl(), device.getRenderingControlServiceType(), "SetVolume",
                "<InstanceID>0</InstanceID><Channel>Master</Channel><DesiredVolume>" + clamped + "</DesiredVolume>");
    }

    public boolean getMute() throws IOException {
        String response = soap(device.getRenderingControlUrl(), device.getRenderingControlServiceType(), "GetMute",
                "<InstanceID>0</InstanceID><Channel>Master</Channel>");
        String value = firstText(response, "Mute");
        if (value == null) {
            throw new IOException("Sonos lieferte keinen Stumm-Status");
        }
        return "1".equals(value.trim());
    }

    public void setMute(boolean muted) throws IOException {
        soap(device.getRenderingControlUrl(), device.getRenderingControlServiceType(), "SetMute",
                "<InstanceID>0</InstanceID><Channel>Master</Channel><DesiredMute>" + (muted ? "1" : "0") + "</DesiredMute>");
    }

    private void setAvTransportUri(String uri) throws IOException {
        soap(device.getAvTransportUrl(), device.getAvTransportServiceType(), "SetAVTransportURI",
                "<InstanceID>0</InstanceID><CurrentURI>" + escape(uri) + "</CurrentURI><CurrentURIMetaData></CurrentURIMetaData>");
    }

    private static SonosDevice parseDeviceDescription(String location, String xml) throws Exception {
        XmlPullParser parser = newParser(xml);
        String name = null;
        String model = null;
        String udn = null;
        String avTransportUrl = null;
        String avTransportServiceType = null;
        String renderingControlUrl = null;
        String renderingControlServiceType = null;
        String serviceType = "";
        String controlUrl = "";
        int event = parser.getEventType();
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                String tag = parser.getName();
                if ("service".equals(tag)) {
                    serviceType = "";
                    controlUrl = "";
                } else if ("friendlyName".equals(tag)) {
                    name = parser.nextText();
                } else if ("modelName".equals(tag)) {
                    model = parser.nextText();
                } else if ("UDN".equals(tag)) {
                    udn = parser.nextText();
                } else if ("serviceType".equals(tag)) {
                    serviceType = parser.nextText();
                } else if ("controlURL".equals(tag)) {
                    controlUrl = parser.nextText();
                }
            } else if (event == XmlPullParser.END_TAG && "service".equals(parser.getName())) {
                if (serviceType.contains(":service:AVTransport:")) {
                    avTransportUrl = resolve(location, controlUrl);
                    avTransportServiceType = serviceType;
                } else if (serviceType.contains(":service:RenderingControl:")) {
                    renderingControlUrl = resolve(location, controlUrl);
                    renderingControlServiceType = serviceType;
                }
            }
            event = parser.next();
        }
        boolean sonos = (udn != null && udn.toUpperCase(Locale.US).contains("RINCON"))
                || (model != null && model.toLowerCase(Locale.US).contains("sonos"));
        if (!sonos || avTransportUrl == null || renderingControlUrl == null) {
            return null;
        }
        if (name == null || name.trim().isEmpty()) {
            name = "Sonos";
        }
        return new SonosDevice(name, model, location, udn, avTransportUrl, avTransportServiceType,
                renderingControlUrl, renderingControlServiceType);
    }

    private static String resolve(String base, String value) throws MalformedURLException {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return new URL(new URL(base), value.trim()).toString();
    }

    private static String soap(String controlUrl, String serviceType, String action, String arguments) throws IOException {
        String body = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                + "<s:Body><u:" + action + " xmlns:u=\"" + serviceType + "\">"
                + arguments
                + "</u:" + action + "></s:Body></s:Envelope>";
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        HttpURLConnection connection = (HttpURLConnection) new URL(controlUrl).openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
        connection.setRequestProperty("SOAPACTION", "\"" + serviceType + "#" + action + "\"");
        connection.setFixedLengthStreamingMode(bytes.length);
        try {
            try (OutputStream output = connection.getOutputStream()) {
                output.write(bytes);
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String response = "";
            if (stream != null) {
                try (InputStream input = stream) {
                    response = readFully(input);
                }
            }
            if (status < 200 || status >= 300) {
                throw new IOException("Sonos SOAP Fehler " + status + ": " + response);
            }
            return response;
        } finally {
            connection.disconnect();
        }
    }

    private static String firstText(String xml, String wantedTag) throws IOException {
        try {
            XmlPullParser parser = newParser(xml);
            int event = parser.getEventType();
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && wantedTag.equals(parser.getName())) {
                    return parser.nextText();
                }
                event = parser.next();
            }
            return null;
        } catch (Exception e) {
            throw new IOException("Sonos Antwort konnte nicht gelesen werden", e);
        }
    }

    private static XmlPullParser newParser(String xml) throws Exception {
        XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
        factory.setNamespaceAware(true);
        XmlPullParser parser = factory.newPullParser();
        parser.setInput(new StringReader(xml));
        return parser;
    }

    private static String readFully(InputStream input) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();
        char[] buffer = new char[4096];
        int count;
        while ((count = reader.read(buffer)) != -1) {
            result.append(buffer, 0, count);
        }
        return result.toString();
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
