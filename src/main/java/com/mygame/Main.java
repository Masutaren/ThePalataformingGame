package com.mygame;

import com.jme3.app.SimpleApplication;
import com.jme3.math.ColorRGBA;
import com.jme3.system.AppSettings;

public class Main extends SimpleApplication {

    public static void main(String[] args) {
        Main app = new Main();

        AppSettings settings = new AppSettings(true);
        settings.setTitle("CUBIC IQ");
        settings.setResolution(1280, 720);
        settings.setFrameRate(60);
        settings.setSamples(4);

        app.setSettings(settings);
        app.setShowSettings(false);
        app.start();
    }

    @Override
    public void simpleInitApp() {
        inputManager.deleteMapping(INPUT_MAPPING_EXIT);
        flyCam.setEnabled(false);
        viewPort.setBackgroundColor(new ColorRGBA(0.05f, 0.05f, 0.1f, 1f));
        setDisplayStatView(false);
        setDisplayFps(false);
        SoundManager.init(getRootNode(), getAssetManager());
        stateManager.attach(new MenuState());
    }
}
