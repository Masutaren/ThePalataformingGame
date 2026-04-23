package com.mygame;

import com.jme3.app.SimpleApplication;
import com.jme3.bullet.BulletAppState;
import com.jme3.system.AppSettings;

public class Main extends SimpleApplication {

    private BulletAppState bulletAppState;

    public static void main(String[] args) {
        Main app = new Main();
        app.start();
    }

    @Override
    public void simpleInitApp() {
        // 1. Configuramos la física
        bulletAppState = new BulletAppState();
        stateManager.attach(bulletAppState);

        // 2. Desactivamos flyCam (importante para que ChaseCam funcione)
        flyCam.setEnabled(false);

        // 3. Cargamos los estados
        stateManager.attach(new SceneState(bulletAppState));
        stateManager.attach(new GameState(bulletAppState));
    }
}