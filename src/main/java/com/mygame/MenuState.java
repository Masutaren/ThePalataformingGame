package com.mygame;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Node;

public class MenuState extends BaseAppState {

    private Node guiNode;
    private BitmapText titleText;
    private BitmapText subtitleText;
    private BitmapText playText;
    private BitmapText quitText;
    private BitmapText controlsText;

    private static final String ACT_PLAY = "MenuPlay";
    private static final String ACT_QUIT = "MenuQuit";

    private final ActionListener listener = (name, isPressed, tpf) -> {
        if (!isPressed) return;
        if (ACT_PLAY.equals(name)) startGame();
        else if (ACT_QUIT.equals(name)) getApplication().stop();
    };

    @Override
    protected void initialize(Application app) {
        SimpleApplication sa = (SimpleApplication) app;
        guiNode = sa.getGuiNode();
        BitmapFont font = sa.getAssetManager().loadFont("Interface/Fonts/Default.fnt");

        int w = app.getCamera().getWidth();
        int h = app.getCamera().getHeight();

        titleText = makeText(font, "SIMULACION ALIENIGENA", 36f, ColorRGBA.Cyan);
        subtitleText = makeText(font, "Demuestra tu inteligencia para escapar...", 16f, ColorRGBA.LightGray);
        playText = makeText(font, "[ENTER]  JUGAR", 24f, ColorRGBA.Green);
        quitText = makeText(font, "[ESC]    SALIR", 24f, ColorRGBA.Red);
        controlsText = makeText(font,
                "WASD / Flechas: Mover   |   ESC: Pausa   |   R: Reiniciar", 13f, ColorRGBA.Gray);

        float cx = w / 2f;
        float cy = h / 2f;

        titleText.setLocalTranslation(cx - titleText.getLineWidth() / 2f, cy + 160f, 0);
        subtitleText.setLocalTranslation(cx - subtitleText.getLineWidth() / 2f, cy + 110f, 0);
        playText.setLocalTranslation(cx - playText.getLineWidth() / 2f, cy + 40f, 0);
        quitText.setLocalTranslation(cx - quitText.getLineWidth() / 2f, cy - 10f, 0);
        controlsText.setLocalTranslation(cx - controlsText.getLineWidth() / 2f, 30f, 0);

        app.getInputManager().addMapping(ACT_PLAY, new KeyTrigger(KeyInput.KEY_RETURN),
                                                   new KeyTrigger(KeyInput.KEY_NUMPADENTER));
        app.getInputManager().addMapping(ACT_QUIT, new KeyTrigger(KeyInput.KEY_ESCAPE));
        app.getInputManager().addListener(listener, ACT_PLAY, ACT_QUIT);

        app.getInputManager().setCursorVisible(false);
    }

    private BitmapText makeText(BitmapFont font, String text, float size, ColorRGBA color) {
        BitmapText bt = new BitmapText(font);
        bt.setSize(size);
        bt.setColor(color);
        bt.setText(text);
        return bt;
    }

    private void startGame() {
        getStateManager().detach(this);
        getStateManager().attach(new GameState());
    }

    @Override
    protected void onEnable() {
        guiNode.attachChild(titleText);
        guiNode.attachChild(subtitleText);
        guiNode.attachChild(playText);
        guiNode.attachChild(quitText);
        guiNode.attachChild(controlsText);
    }

    @Override
    protected void onDisable() {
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
}
