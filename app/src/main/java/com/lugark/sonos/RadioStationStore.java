package com.lugark.sonos;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class RadioStationStore {
    private static final String PREFERENCES_NAME = "radio_stations";
    private static final String KEY_STATIONS = "stations";

    private final SharedPreferences preferences;

    public RadioStationStore(Context context) {
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    public List<RadioStation> load() {
        List<RadioStation> stations = new ArrayList<>();
        String value = preferences.getString(KEY_STATIONS, "");
        if (value == null || value.isEmpty()) {
            return stations;
        }
        try {
            JSONArray array = new JSONArray(value);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.getJSONObject(i);
                String name = object.optString("name", "");
                String url = object.optString("url", "");
                if (!name.isEmpty() && !url.isEmpty()) {
                    stations.add(new RadioStation(name, url));
                }
            }
        } catch (JSONException ignored) {
        }
        return stations;
    }

    public void save(List<RadioStation> stations) {
        JSONArray array = new JSONArray();
        try {
            for (RadioStation station : stations) {
                JSONObject object = new JSONObject();
                object.put("name", station.getName());
                object.put("url", station.getUrl());
                array.put(object);
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        preferences.edit().putString(KEY_STATIONS, array.toString()).apply();
    }
}
