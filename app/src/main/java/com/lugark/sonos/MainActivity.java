package com.lugark.sonos;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<SonosDevice> devices = new ArrayList<>();
    private final List<RadioStation> stations = new ArrayList<>();

    private Spinner deviceSpinner;
    private Spinner stationSpinner;
    private ArrayAdapter<SonosDevice> deviceAdapter;
    private ArrayAdapter<RadioStation> stationAdapter;
    private Button scanButton;
    private TextView statusText;
    private EditText stationNameInput;
    private EditText streamUrlInput;
    private SsdpDiscovery discovery;
    private RadioStationStore stationStore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        deviceSpinner = findViewById(R.id.deviceSpinner);
        stationSpinner = findViewById(R.id.stationSpinner);
        scanButton = findViewById(R.id.scanButton);
        statusText = findViewById(R.id.statusText);
        stationNameInput = findViewById(R.id.stationNameInput);
        streamUrlInput = findViewById(R.id.streamUrlInput);
        Button addStationButton = findViewById(R.id.addStationButton);
        Button playRadioButton = findViewById(R.id.playRadioButton);
        Button playButton = findViewById(R.id.playButton);
        Button pauseButton = findViewById(R.id.pauseButton);
        Button stopButton = findViewById(R.id.stopButton);
        Button volumeDownButton = findViewById(R.id.volumeDownButton);
        Button volumeUpButton = findViewById(R.id.volumeUpButton);
        Button muteButton = findViewById(R.id.muteButton);

        deviceAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, devices);
        deviceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        deviceSpinner.setAdapter(deviceAdapter);

        stationStore = new RadioStationStore(this);
        stations.addAll(stationStore.load());
        stationAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, stations);
        stationAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        stationSpinner.setAdapter(stationAdapter);

        discovery = new SsdpDiscovery(this);

        scanButton.setOnClickListener(v -> scanDevices());
        addStationButton.setOnClickListener(v -> addStation());
        playRadioButton.setOnClickListener(v -> playRadio());
        playButton.setOnClickListener(v -> {
            SonosDevice device = selectedDevice();
            if (device != null) {
                runControl(device, control -> {
                    control.play();
                    return "Wiedergabe gestartet";
                });
            }
        });
        pauseButton.setOnClickListener(v -> {
            SonosDevice device = selectedDevice();
            if (device != null) {
                runControl(device, control -> {
                    control.pause();
                    return "Pausiert";
                });
            }
        });
        stopButton.setOnClickListener(v -> {
            SonosDevice device = selectedDevice();
            if (device != null) {
                runControl(device, control -> {
                    control.stop();
                    return "Gestoppt";
                });
            }
        });
        volumeDownButton.setOnClickListener(v -> {
            SonosDevice device = selectedDevice();
            if (device != null) {
                runControl(device, control -> "Lautstärke: " + control.volumeDown());
            }
        });
        volumeUpButton.setOnClickListener(v -> {
            SonosDevice device = selectedDevice();
            if (device != null) {
                runControl(device, control -> "Lautstärke: " + control.volumeUp());
            }
        });
        muteButton.setOnClickListener(v -> {
            SonosDevice device = selectedDevice();
            if (device != null) {
                runControl(device, control -> control.toggleMute() ? "Stummgeschaltet" : "Ton eingeschaltet");
            }
        });

        scanDevices();
    }

    private void scanDevices() {
        scanButton.setEnabled(false);
        statusText.setText("Suche nach Sonos S1…");
        executor.execute(() -> {
            try {
                List<SonosDevice> found = discovery.discover();
                mainHandler.post(() -> {
                    devices.clear();
                    devices.addAll(found);
                    deviceAdapter.notifyDataSetChanged();
                    scanButton.setEnabled(true);
                    statusText.setText(found.isEmpty()
                            ? "Keine Sonos S1 Geräte gefunden"
                            : found.size() + " Sonos Gerät(e) gefunden");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    scanButton.setEnabled(true);
                    statusText.setText("Fehler bei der Suche: " + errorMessage(e));
                });
            }
        });
    }

    private void addStation() {
        String name = stationNameInput.getText().toString().trim();
        String url = streamUrlInput.getText().toString().trim();
        if (!isValidStreamUrl(url)) {
            statusText.setText("Bitte eine gültige HTTP/HTTPS Stream URL eingeben");
            return;
        }
        if (name.isEmpty()) {
            name = Uri.parse(url).getHost();
        }
        stations.add(new RadioStation(name, url));
        stationAdapter.notifyDataSetChanged();
        stationStore.save(stations);
        stationSpinner.setSelection(stations.size() - 1);
        stationNameInput.setText("");
        streamUrlInput.setText("");
        statusText.setText("Sender gespeichert: " + name);
    }

    private void playRadio() {
        RadioStation station = (RadioStation) stationSpinner.getSelectedItem();
        if (station == null) {
            statusText.setText("Bitte zuerst einen Internetradiosender speichern");
            return;
        }
        SonosDevice device = selectedDevice();
        if (device != null) {
            runControl(device, control -> {
                control.playRadio(station.getUrl());
                return "Radio gestartet: " + station.getName();
            });
        }
    }

    private SonosDevice selectedDevice() {
        SonosDevice device = (SonosDevice) deviceSpinner.getSelectedItem();
        if (device == null) {
            statusText.setText("Bitte zuerst ein Sonos Gerät auswählen");
        }
        return device;
    }

    private void runControl(SonosDevice device, ControlAction action) {
        statusText.setText("Befehl wird an Sonos gesendet…");
        executor.execute(() -> {
            try {
                String result = action.run(new SonosControl(device));
                mainHandler.post(() -> statusText.setText(result));
            } catch (Exception e) {
                mainHandler.post(() -> statusText.setText("Sonos Fehler: " + errorMessage(e)));
            }
        });
    }

    private static boolean isValidStreamUrl(String value) {
        try {
            Uri uri = Uri.parse(value);
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && uri.getHost() != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static String errorMessage(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private interface ControlAction {
        String run(SonosControl control) throws Exception;
    }
}
