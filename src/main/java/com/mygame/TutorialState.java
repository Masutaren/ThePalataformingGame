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
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import java.util.ArrayList;
import java.util.List;

/**
 * Pantalla de tutorial mostrada antes del primer nivel.
 * Explica controles, mecanicas, peligros y da un consejo final.
 * [ENTER] inicia la simulacion   |   [ESC] vuelve a seleccion de nivel.
 */
public class TutorialState extends BaseAppState implements ActionListener {

    private Node           guiNode;
    private Geometry       background;
    private Geometry       separator;
    private final List<BitmapText> texts = new ArrayList<>();

    private static final String ACT_START = "TUT_Start";
    private static final String ACT_BACK  = "TUT_Back";

    // ── Ciclo de vida ─────────────────────────────────────────────────────────

    @Override
    protected void initialize(Application app) {
        SimpleApplication sa = (SimpleApplication) app;
        guiNode = sa.getGuiNode();
        BitmapFont font = app.getAssetManager().loadFont("Interface/Fonts/Default.fnt");
        float base = font.getCharSet().getRenderedSize();

        int w = app.getCamera().getWidth();
        int h = app.getCamera().getHeight();
        float cx = w / 2f;

        // Fondo
        background = Shapes.quad(app.getAssetManager(), "TutBg", w, h,
                new ColorRGBA(0.04f, 0.04f, 0.10f, 1f));
        background.setLocalTranslation(0, 0, -2);

        // Separador bajo el titulo
        separator = Shapes.quad(app.getAssetManager(), "TutSep", w * 0.6f, 2f,
                new ColorRGBA(0.35f, 0.75f, 1.0f, 1f));
        separator.setLocalTranslation(cx - w * 0.3f, h - 62f, -1);

        // ── Titulo ────────────────────────────────────────────────────────────
        add(font, "GUIA DE LA SIMULACION", base * 2.4f,
                new ColorRGBA(0.35f, 0.75f, 1.0f, 1f), cx, h - 35f, true);

        // ── CONTROLES ─────────────────────────────────────────────────────────
        float y = h - 95f;
        add(font, "CONTROLES", base * 1.3f, new ColorRGBA(0.95f, 0.85f, 0.1f, 1f), cx, y, true);
        y -= 26f;
        add(font, "W A S D   Mover el cubo en la direccion de la camara",
                base, ColorRGBA.White, cx, y, true);
        y -= 22f;
        add(font, "Flechas  [<]  [>]    Rotar la camara 90 grados",
                base, ColorRGBA.White, cx, y, true);
        y -= 22f;
        add(font, "[E]    Levantar objeto frente a ti   Colocarlo en la casilla que miras",
                base, ColorRGBA.White, cx, y, true);
        y -= 22f;
        add(font, "[R]    Reiniciar la simulacion actual",
                base, ColorRGBA.White, cx, y, true);
        y -= 22f;
        add(font, "[ESC]    Pausar",
                base, ColorRGBA.White, cx, y, true);

        // ── MECANICAS ─────────────────────────────────────────────────────────
        y -= 38f;
        add(font, "MECANICAS", base * 1.3f, new ColorRGBA(0.95f, 0.85f, 0.1f, 1f), cx, y, true);
        y -= 26f;
        add(font, "Recoge las llaves  [cyan]  para desbloquear la meta  [dorada]",
                base, new ColorRGBA(0.75f, 0.95f, 1.0f, 1f), cx, y, true);
        y -= 22f;
        add(font, "Empuja los cubos  [naranja]  caminando hacia ellos",
                base, new ColorRGBA(1.0f, 0.75f, 0.3f, 1f), cx, y, true);
        y -= 22f;
        add(font, "Las monedas  [amarillo]  son opcionales; a mas recolectes, mas estrellas",
                base, new ColorRGBA(1.0f, 0.9f, 0.2f, 1f), cx, y, true);

        // ── CUIDADO ───────────────────────────────────────────────────────────
        y -= 38f;
        add(font, "CUIDADO", base * 1.3f, new ColorRGBA(0.95f, 0.3f, 0.3f, 1f), cx, y, true);
        y -= 26f;
        add(font, "Los enemigos  [rojo]  patrullan el nivel, si te ven te perseguiran",
                base, new ColorRGBA(1.0f, 0.6f, 0.6f, 1f), cx, y, true);
        y -= 22f;
        add(font, "Solo te capturan si estan directamente frente a ti; usa eso a tu favor",
                base, new ColorRGBA(1.0f, 0.6f, 0.6f, 1f), cx, y, true);
        y -= 22f;
        add(font, "Puedes bloquear su camino colocando un cubo en su ruta de patrulla",
                base, new ColorRGBA(1.0f, 0.6f, 0.6f, 1f), cx, y, true);

        // ── CONSEJO ───────────────────────────────────────────────────────────
        y -= 38f;
        add(font, "CONSEJO",  base * 1.3f, new ColorRGBA(0.5f, 0.95f, 0.6f, 1f), cx, y, true);
        y -= 26f;
        add(font, "Rota la camara para ver el nivel completo antes de moverte.",
                base, new ColorRGBA(0.7f, 1.0f, 0.75f, 1f), cx, y, true);
        y -= 22f;
        add(font, "Buena suerte, cubiano. La simulacion geometrica te espera.",
                base, new ColorRGBA(0.7f, 1.0f, 0.75f, 1f), cx, y, true);

        // ── Footer ────────────────────────────────────────────────────────────
        add(font, "[ENTER]  Iniciar simulacion          [ESC]  Volver a seleccion",
                base * 1.05f, new ColorRGBA(0.5f, 0.5f, 0.65f, 1f), cx, 28f, true);

        setupInput(app);
    }

    // ── Input ─────────────────────────────────────────────────────────────────

    private void setupInput(Application app) {
        app.getInputManager().addMapping(ACT_START,
                new KeyTrigger(KeyInput.KEY_RETURN), new KeyTrigger(KeyInput.KEY_NUMPADENTER));
        app.getInputManager().addMapping(ACT_BACK, new KeyTrigger(KeyInput.KEY_ESCAPE));
        app.getInputManager().addListener(this, ACT_START, ACT_BACK);
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed) return;
        SoundManager.playUI();
        switch (name) {
            case "TUT_Start" -> {
                getStateManager().detach(this);
                getStateManager().attach(new GameState(0));
            }
            case "TUT_Back" -> {
                getStateManager().detach(this);
                getStateManager().attach(new LevelSelectState());
            }
        }
    }

    // ── Render ────────────────────────────────────────────────────────────────

    @Override
    protected void onEnable() {
        guiNode.attachChild(background);
        guiNode.attachChild(separator);
        texts.forEach(guiNode::attachChild);
    }

    @Override
    protected void onDisable() {
        background.removeFromParent();
        separator.removeFromParent();
        texts.forEach(com.jme3.scene.Spatial::removeFromParent);
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        if (app.getInputManager().hasMapping(ACT_START)) app.getInputManager().deleteMapping(ACT_START);
        if (app.getInputManager().hasMapping(ACT_BACK))  app.getInputManager().deleteMapping(ACT_BACK);
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private void add(BitmapFont font, String text, float size, ColorRGBA color,
                     float cx, float y, boolean centered) {
        BitmapText bt = new BitmapText(font, false);
        bt.setSize(size);
        bt.setColor(color);
        bt.setText(text);
        float x = centered ? cx - bt.getLineWidth() / 2f : cx;
        bt.setLocalTranslation(x, y, 0);
        texts.add(bt);
    }
}
