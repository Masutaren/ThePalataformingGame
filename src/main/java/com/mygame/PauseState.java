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

public class PauseState extends BaseAppState {

    private Node guiNode;
    private BitmapText titleText;
    private BitmapText resumeText;
    private BitmapText restartText;
    private BitmapText menuText;

    private static final String ACT_RESUME  = "PauseResume";
    private static final String ACT_RESTART = "PauseRestart";
    private static final String ACT_MENU    = "PauseMenu";

    private final ActionListener listener = (name, isPressed, tpf) -> {
        if (!isPressed) return;
        switch (name) {
            case ACT_RESUME  -> resume();
            case ACT_RESTART -> restart();
            case ACT_MENU    -> goToMenu();
        }
    };

    @Override
    protected void initialize(Application app) {
        SimpleApplication sa = (SimpleApplication) app;
        guiNode = sa.getGuiNode();
        BitmapFont font = sa.getAssetManager().loadFont("Interface/Fonts/Default.fnt");

        int w = app.getCamera().getWidth();
        int h = app.getCamera().getHeight();

        titleText   = makeText(font, "-- PAUSA --",          28f, ColorRGBA.Yellow);
        resumeText  = makeText(font, "[ESC / ENTER]  Continuar",    20f, ColorRGBA.Green);
        restartText = makeText(font, "[R]            Reiniciar Nivel", 20f, ColorRGBA.Orange);
        menuText    = makeText(font, "[M]            Menu Principal",  20f, ColorRGBA.Red);

        float cx = w / 2f;
        float cy = h / 2f;

        titleText.setLocalTranslation(cx   - titleText.getLineWidth()   / 2f, cy + 120f, 0);
        resumeText.setLocalTranslation(cx  - resumeText.getLineWidth()  / 2f, cy +  60f, 0);
        restartText.setLocalTranslation(cx - restartText.getLineWidth() / 2f, cy +  10f, 0);
        menuText.setLocalTranslation(cx    - menuText.getLineWidth()    / 2f, cy -  40f, 0);

        app.getInputManager().addMapping(ACT_RESUME,
                new KeyTrigger(KeyInput.KEY_ESCAPE),
                new KeyTrigger(KeyInput.KEY_RETURN));
        app.getInputManager().addMapping(ACT_RESTART, new KeyTrigger(KeyInput.KEY_R));
        app.getInputManager().addMapping(ACT_MENU,    new KeyTrigger(KeyInput.KEY_M));
        app.getInputManager().addListener(listener, ACT_RESUME, ACT_RESTART, ACT_MENU);
    }

    private BitmapText makeText(BitmapFont font, String text, float size, ColorRGBA color) {
        BitmapText bt = new BitmapText(font);
        bt.setSize(size);
        bt.setColor(color);
        bt.setText(text);
        return bt;
    }

    private void resume() {
        GameState gs = getStateManager().getState(GameState.class);
        if (gs != null) gs.resume();
        getStateManager().detach(this);
    }

    private void restart() {
        GameState gs = getStateManager().getState(GameState.class);
        if (gs != null) {
            gs.restartLevel();
            gs.resume();
        }
        getStateManager().detach(this);
    }

    private void goToMenu() {
        GameState gs = getStateManager().getState(GameState.class);
        if (gs != null) getStateManager().detach(gs);
        getStateManager().detach(this);
        getStateManager().attach(new MenuState());
    }

    @Override
    protected void onEnable() {
        guiNode.attachChild(titleText);
        guiNode.attachChild(resumeText);
        guiNode.attachChild(restartText);
        guiNode.attachChild(menuText);
        getApplication().getInputManager().setCursorVisible(false);
    }

    @Override
    protected void onDisable() {
        titleText.removeFromParent();
        resumeText.removeFromParent();
        restartText.removeFromParent();
        menuText.removeFromParent();
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(listener);
        if (app.getInputManager().hasMapping(ACT_RESUME))  app.getInputManager().deleteMapping(ACT_RESUME);
        if (app.getInputManager().hasMapping(ACT_RESTART)) app.getInputManager().deleteMapping(ACT_RESTART);
        if (app.getInputManager().hasMapping(ACT_MENU))    app.getInputManager().deleteMapping(ACT_MENU);
    }
}
