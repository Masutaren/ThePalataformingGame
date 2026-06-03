package com.mygame;

import com.jme3.asset.AssetManager;
import com.jme3.audio.AudioData;
import com.jme3.audio.AudioNode;
import com.jme3.scene.Node;

/**
 * Gestor estatico de sonido. Se inicializa una vez en Main y permanece
 * activo durante toda la sesion. Todos los AudioNode son ambientales
 * (no posicionales) para simplicidad.
 */
public class SoundManager {

    private static AudioNode sfxCollect;
    private static AudioNode sfxCompleted;
    private static AudioNode sfxUI;
    private static AudioNode sfxFailed;
    private static AudioNode bgMusic;

    private static Node audioRoot;
    private static boolean ready = false;

    // ── Inicializacion ────────────────────────────────────────────────────────

    public static void init(Node rootNode, AssetManager am) {
        audioRoot = new Node("AudioRoot");

        sfxCollect  = sfx(am, "Sounds/collect.ogg",   1.0f);
        sfxCompleted= sfx(am, "Sounds/completed.ogg",  1.0f);
        sfxUI       = sfx(am, "Sounds/ui_sound.ogg",   0.8f);
        sfxFailed   = sfx(am, "Sounds/failed.ogg",     1.0f);
        bgMusic     = music(am, "Sounds/title_music.ogg", 0.5f);

        audioRoot.attachChild(sfxCollect);
        audioRoot.attachChild(sfxCompleted);
        audioRoot.attachChild(sfxUI);
        audioRoot.attachChild(sfxFailed);
        audioRoot.attachChild(bgMusic);
        rootNode.attachChild(audioRoot);

        ready = true;
    }

    // ── SFX ───────────────────────────────────────────────────────────────────

    public static void playCollect()   { play(sfxCollect);   }
    public static void playCompleted() { play(sfxCompleted); }
    public static void playUI()        { play(sfxUI);        }
    public static void playFailed()    { play(sfxFailed);    }

    // ── Musica de fondo ───────────────────────────────────────────────────────

    public static void startMusic() {
        if (!ready || bgMusic == null) return;
        if (bgMusic.getStatus() != com.jme3.audio.AudioSource.Status.Playing) bgMusic.play();
    }

    public static void stopMusic() {
        if (!ready || bgMusic == null) return;
        bgMusic.stop();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static void play(AudioNode node) {
        if (!ready || node == null) return;
        node.playInstance();
    }

    private static AudioNode sfx(AssetManager am, String path, float volume) {
        try {
            AudioNode n = new AudioNode(am, path, AudioData.DataType.Buffer);
            n.setPositional(false);
            n.setLooping(false);
            n.setVolume(volume);
            return n;
        } catch (Exception e) {
            System.err.println("SoundManager: no se pudo cargar " + path);
            return null;
        }
    }

    private static AudioNode music(AssetManager am, String path, float volume) {
        try {
            AudioNode n = new AudioNode(am, path, AudioData.DataType.Stream);
            n.setPositional(false);
            n.setLooping(true);
            n.setVolume(volume);
            return n;
        } catch (Exception e) {
            System.err.println("SoundManager: no se pudo cargar " + path);
            return null;
        }
    }
}
