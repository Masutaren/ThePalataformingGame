package com.mygame;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;

public class MenuState extends BaseAppState {

    private Node      guiNode;
    private Geometry  background;
    private Geometry  separator;
    private BitmapText titleText;
    private BitmapText subtitleText;
    private BitmapText playText;
    private BitmapText quitText;
    private BitmapText controlsText;

    private static final String ACT_PLAY = "MenuPlay";
    private static final String ACT_QUIT = "MenuQuit";

    private final ActionListener listener = (name, isPressed, tpf) -> {
        if (!isPressed) return;
        SoundManager.playUI();
        if (ACT_PLAY.equals(name)) {
            getStateManager().detach(this);
            getStateManager().attach(new LevelSelectState());
        } else if (ACT_QUIT.equals(name)) {
            getApplication().stop();
        }
    };

    @Override
    protected void initialize(Application app) {
        SimpleApplication sa  = (SimpleApplication) app;
        guiNode               = sa.getGuiNode();
        AssetManager am       = app.getAssetManager();
        BitmapFont font        = am.loadFont("Interface/Fonts/Default.fnt");
        float base             = font.getCharSet().getRenderedSize();

        int w = app.getCamera().getWidth();
        int h = app.getCamera().getHeight();
        float cx = w / 2f, cy = h / 2f;

        // ── Fondo ─────────────────────────────────────────────────────────────
        background = Shapes.quad(am, "MenuBg", w, h,
                new ColorRGBA(0.04f, 0.04f, 0.10f, 1f));
        background.setLocalTranslation(0, 0, -2);

        // ── Separador decorativo ──────────────────────────────────────────────
        separator = Shapes.quad(am, "MenuSep", w * 0.5f, 2f,
                new ColorRGBA(0.3f, 0.5f, 0.9f, 1f));
        separator.setLocalTranslation(cx - w * 0.25f, cy + 75f, -1);

        // ── Titulo ────────────────────────────────────────────────────────────
        titleText = bt(font, "Cubic IQ", base * 3.2f,
                new ColorRGBA(0.35f, 0.75f, 1.0f, 1f));
        titleText.setLocalTranslation(cx - titleText.getLineWidth() / 2f, cy + 160f, 0);

        // ── Subtitulo ─────────────────────────────────────────────────────────
        subtitleText = bt(font, "Demuestra tu inteligencia en geometria basica...", base * 1.1f,
                new ColorRGBA(0.55f, 0.65f, 0.80f, 1f));
        subtitleText.setLocalTranslation(cx - subtitleText.getLineWidth() / 2f, cy + 108f, 0);

        // ── Opciones ──────────────────────────────────────────────────────────
        playText = bt(font, "[  ENTER  ]   JUGAR", base * 1.8f,
                new ColorRGBA(0.25f, 0.90f, 0.45f, 1f));
        playText.setLocalTranslation(cx - playText.getLineWidth() / 2f, cy + 30f, 0);

        quitText = bt(font, "[  ESC  ]   SALIR", base * 1.4f,
                new ColorRGBA(0.75f, 0.25f, 0.25f, 1f));
        quitText.setLocalTranslation(cx - quitText.getLineWidth() / 2f, cy - 22f, 0);

        // ── Controles ─────────────────────────────────────────────────────────
        controlsText = bt(font,
                "WASD: Mover   |   Flechas [izq/der]: Rotar camara   |   E: Interactuar   |   R: Reiniciar",
                base * 0.85f, new ColorRGBA(0.35f, 0.35f, 0.45f, 1f));
        controlsText.setLocalTranslation(cx - controlsText.getLineWidth() / 2f, 28f, 0);

        // ── Input ─────────────────────────────────────────────────────────────
        app.getInputManager().addMapping(ACT_PLAY,
                new KeyTrigger(KeyInput.KEY_RETURN), new KeyTrigger(KeyInput.KEY_NUMPADENTER));
        app.getInputManager().addMapping(ACT_QUIT, new KeyTrigger(KeyInput.KEY_ESCAPE));
        app.getInputManager().addListener(listener, ACT_PLAY, ACT_QUIT);
        app.getInputManager().setCursorVisible(false);
    }

    @Override
    protected void onEnable() {
        guiNode.attachChild(background);
        guiNode.attachChild(separator);
        guiNode.attachChild(titleText);
        guiNode.attachChild(subtitleText);
        guiNode.attachChild(playText);
        guiNode.attachChild(quitText);
        guiNode.attachChild(controlsText);
        SoundManager.startMusic();
    }

    @Override
    protected void onDisable() {
        background.removeFromParent();
        separator.removeFromParent();
        titleText.removeFromParent();
        subtitleText.removeFromParent();
        playText.removeFromParent();
        quitText.removeFromParent();
        controlsText.removeFromParent();
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(listener);
        if (app.getInputManager().hasMapping(ACT_PLAY)) app.getInputManager().deleteMapping(ACT_PLAY);
        if (app.getInputManager().hasMapping(ACT_QUIT)) app.getInputManager().deleteMapping(ACT_QUIT);
    }

    private BitmapText bt(BitmapFont font, String text, float size, ColorRGBA color) {
        BitmapText t = new BitmapText(font, false);
        t.setSize(size);
        t.setColor(color);
        t.setText(text);
        return t;
    }
}
