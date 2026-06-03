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
 * Pantalla de seleccion de nivel con desbloqueo progresivo.
 * Navegacion: A / flecha izq  ->  nivel anterior
 *             D / flecha der  ->  nivel siguiente
 *             ENTER           ->  jugar nivel seleccionado (si esta desbloqueado)
 *             ESC             ->  volver al menu principal
 */
public class LevelSelectState extends BaseAppState implements ActionListener {

    private Node      guiNode;
    private BitmapFont font;
    private Geometry  background;
    private Geometry  separator;

    private BitmapText titleText;
    private BitmapText hintText;
    private BitmapText selectHintText;

    // Cada tarjeta: [numero, nombre, estrellas, estado]
    private final List<BitmapText[]> cards = new ArrayList<>();

    private int selectedLevel = 0;

    // ── Ciclo de vida ─────────────────────────────────────────────────────────

    @Override
    protected void initialize(Application app) {
        SimpleApplication sa = (SimpleApplication) app;
        guiNode = sa.getGuiNode();
        font    = app.getAssetManager().loadFont("Interface/Fonts/Default.fnt");

        int w = app.getCamera().getWidth();
        int h = app.getCamera().getHeight();

        // Partir desde el primer nivel desbloqueado no completado, o el 0
        selectedLevel = 0;
        for (int i = 0; i < GridLevel.LEVEL_COUNT; i++) {
            if (SaveData.isUnlocked(i) && SaveData.getStars(i) == 0) { selectedLevel = i; break; }
        }

        // Fondo
        background = Shapes.quad(app.getAssetManager(), "LSBg", w, h,
                new ColorRGBA(0.04f, 0.04f, 0.10f, 1f));
        background.setLocalTranslation(0, 0, -2);
        guiNode.attachChild(background);

        // Separador
        separator = Shapes.quad(app.getAssetManager(), "LSSep", w * 0.5f, 2f,
                new ColorRGBA(0.95f, 0.85f, 0.1f, 1f));
        separator.setLocalTranslation(w / 2f - w * 0.25f, h - 56f, -1);
        guiNode.attachChild(separator);

        // Titulo
        titleText = bt("SELECCION DE SIMULACION", 2.2f, new ColorRGBA(0.95f, 0.85f, 0.1f, 1f));
        titleText.setLocalTranslation((w - titleText.getLineWidth()) / 2f, h - 28f, 0);
        guiNode.attachChild(titleText);

        // Hint de navegacion
        hintText = bt("< A / [izq]   navegar   D / [der] >", 1.0f,
                new ColorRGBA(0.55f, 0.55f, 0.65f, 1f));
        hintText.setLocalTranslation((w - hintText.getLineWidth()) / 2f, 55f, 0);
        guiNode.attachChild(hintText);

        // Hint de accion
        selectHintText = bt("[ENTER] Jugar   [ESC] Menu principal", 1.0f,
                new ColorRGBA(0.55f, 0.55f, 0.65f, 1f));
        selectHintText.setLocalTranslation((w - selectHintText.getLineWidth()) / 2f, 28f, 0);
        guiNode.attachChild(selectHintText);

        buildCards(w, h);
        setupInput(app);
        refreshCards();
        SoundManager.startMusic();
    }

    /** Construye las tarjetas de nivel (textos, sin colores definitivos aun). */
    private void buildCards(int w, int h) {
        int   count = GridLevel.LEVEL_COUNT;
        float cardW = (w - 60f) / count;
        float baseY = h / 2f + 80f;

        for (int i = 0; i < count; i++) {
            boolean unlocked = SaveData.isUnlocked(i);
            int     stars    = SaveData.getStars(i);
            String  name     = unlocked ? GridLevel.createLevel(i).getName() : "???";

            BitmapText numTx    = bt("Nivel " + (i + 1), 1.1f, ColorRGBA.White);
            BitmapText nameTx   = bt(name,                1.0f, ColorRGBA.White);
            BitmapText starsTx  = bt(starsLabel(stars),   1.5f, new ColorRGBA(1f, 0.9f, 0.1f, 1f));
            BitmapText statusTx = bt(statusLabel(unlocked, stars), 0.9f, ColorRGBA.White);

            float cx = 30f + cardW * i + cardW / 2f;
            numTx.setLocalTranslation(   cx - numTx.getLineWidth()    / 2f, baseY,        0);
            nameTx.setLocalTranslation(  cx - nameTx.getLineWidth()   / 2f, baseY - 30f,  0);
            starsTx.setLocalTranslation( cx - starsTx.getLineWidth()  / 2f, baseY - 62f,  0);
            statusTx.setLocalTranslation(cx - statusTx.getLineWidth() / 2f, baseY - 90f,  0);

            guiNode.attachChild(numTx);
            guiNode.attachChild(nameTx);
            guiNode.attachChild(starsTx);
            guiNode.attachChild(statusTx);

            cards.add(new BitmapText[]{numTx, nameTx, starsTx, statusTx});
        }
    }

    /** Actualiza colores de las tarjetas segun seleccion y estado. */
    private void refreshCards() {
        for (int i = 0; i < cards.size(); i++) {
            boolean sel      = (i == selectedLevel);
            boolean unlocked = SaveData.isUnlocked(i);
            int     stars    = SaveData.getStars(i);
            BitmapText[] c   = cards.get(i);

            if (!unlocked) {
                c[0].setColor(new ColorRGBA(0.35f, 0.35f, 0.45f, 1f));
                c[1].setColor(new ColorRGBA(0.35f, 0.35f, 0.45f, 1f));
                c[2].setColor(new ColorRGBA(0.35f, 0.35f, 0.45f, 1f));
                c[3].setColor(sel ? new ColorRGBA(0.9f, 0.3f, 0.3f, 1f)
                                  : new ColorRGBA(0.5f, 0.25f, 0.25f, 1f));
            } else if (sel) {
                c[0].setColor(new ColorRGBA(1f, 0.9f, 0.1f, 1f));
                c[1].setColor(ColorRGBA.White);
                c[2].setColor(new ColorRGBA(1f, 0.9f, 0.1f, 1f));
                c[3].setColor(stars == 0
                        ? new ColorRGBA(0.5f, 0.9f, 0.5f, 1f)
                        : new ColorRGBA(0.7f, 0.7f, 0.8f, 1f));
            } else {
                c[0].setColor(new ColorRGBA(0.7f, 0.7f, 0.8f, 1f));
                c[1].setColor(new ColorRGBA(0.55f, 0.55f, 0.65f, 1f));
                c[2].setColor(new ColorRGBA(0.75f, 0.68f, 0.1f, 1f));
                c[3].setColor(new ColorRGBA(0.45f, 0.45f, 0.55f, 1f));
            }
        }
    }

    // ── Input ─────────────────────────────────────────────────────────────────

    private void setupInput(Application app) {
        app.getInputManager().addMapping("LS_Prev",
                new KeyTrigger(KeyInput.KEY_LEFT), new KeyTrigger(KeyInput.KEY_A));
        app.getInputManager().addMapping("LS_Next",
                new KeyTrigger(KeyInput.KEY_RIGHT), new KeyTrigger(KeyInput.KEY_D));
        app.getInputManager().addMapping("LS_Enter",
                new KeyTrigger(KeyInput.KEY_RETURN), new KeyTrigger(KeyInput.KEY_NUMPADENTER));
        app.getInputManager().addMapping("LS_Back",
                new KeyTrigger(KeyInput.KEY_ESCAPE));
        app.getInputManager().addListener(this, "LS_Prev", "LS_Next", "LS_Enter", "LS_Back");
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed) return;
        switch (name) {
            case "LS_Prev" -> {
                if (selectedLevel > 0) { selectedLevel--; refreshCards(); SoundManager.playUI(); }
            }
            case "LS_Next" -> {
                if (selectedLevel < GridLevel.LEVEL_COUNT - 1) { selectedLevel++; refreshCards(); SoundManager.playUI(); }
            }
            case "LS_Enter" -> {
                if (SaveData.isUnlocked(selectedLevel)) {
                    SoundManager.playUI();
                    getStateManager().detach(this);
                    // Nivel 0: mostrar tutorial antes de la primera simulacion
                    getStateManager().attach(selectedLevel == 0
                            ? new TutorialState()
                            : new GameState(selectedLevel));
                }
            }
            case "LS_Back" -> {
                SoundManager.playUI();
                getStateManager().detach(this);
                getStateManager().attach(new MenuState());
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static String starsLabel(int stars) {
        return switch (stars) {
            case 3 -> "* * *";
            case 2 -> "*  *";
            case 1 -> "*";
            default -> "- - -";
        };
    }

    private static String statusLabel(boolean unlocked, int stars) {
        if (!unlocked)  return "[ BLOQUEADO ]";
        if (stars == 0) return "[ Sin completar ]";
        return "";
    }

    private BitmapText bt(String text, float sizeMult, ColorRGBA color) {
        BitmapText t = new BitmapText(font, false);
        t.setSize(font.getCharSet().getRenderedSize() * sizeMult);
        t.setColor(color);
        t.setText(text);
        return t;
    }

    // ── Limpieza ──────────────────────────────────────────────────────────────

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        for (String m : new String[]{"LS_Prev","LS_Next","LS_Enter","LS_Back"})
            if (app.getInputManager().hasMapping(m)) app.getInputManager().deleteMapping(m);

        if (background    != null) guiNode.detachChild(background);
        if (separator     != null) guiNode.detachChild(separator);
        if (titleText     != null) guiNode.detachChild(titleText);
        if (hintText      != null) guiNode.detachChild(hintText);
        if (selectHintText!= null) guiNode.detachChild(selectHintText);
        for (BitmapText[] card : cards)
            for (BitmapText t : card) guiNode.detachChild(t);
    }

    @Override protected void onEnable()  {}
    @Override protected void onDisable() {}
}
