package com.mygame;

import com.jme3.app.Application;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

/**
 * Gestiona todos los elementos de texto del HUD durante el juego:
 * contador de colectables, timer, nombre del nivel, carry hint,
 * pantalla de victoria y pantalla de captura.
 */
public class GameHud {

    private final Node guiNode;
    private final int  screenW;

    private BitmapText collectiblesText;
    private BitmapText timerText;
    private BitmapText levelNameText;
    private BitmapText carryText;
    private BitmapText victoryText;
    private BitmapText victoryStarsText;
    private BitmapText victoryStatsText;
    private BitmapText victorySubText;
    private BitmapText capturedText;
    private BitmapText capturedSubText;

    private static final ColorRGBA COLOR_GOLD = new ColorRGBA(1f, 0.9f, 0f, 1f);

    public GameHud(Application app, Node guiNode, int levelIndex,
                   String levelName, boolean hasNextLevel) {
        this.guiNode  = guiNode;
        this.screenW  = app.getCamera().getWidth();
        int h = app.getCamera().getHeight();
        BitmapFont font = app.getAssetManager().loadFont("Interface/Fonts/Default.fnt");
        float base = font.getCharSet().getRenderedSize();

        collectiblesText = inline(font, base * 1.3f, ColorRGBA.White, 15, h - 15);
        timerText        = inline(font, base * 1.3f, ColorRGBA.White, screenW - 80, h - 15);
        levelNameText    = inline(font, base * 1.0f, new ColorRGBA(0.7f, 0.7f, 0.9f, 1f), 15, h - 40);
        carryText        = inline(font, base * 1.0f, new ColorRGBA(0.7f, 0.4f, 1.0f, 1f), 15, h - 65);

        timerText.setText("0:00");
        levelNameText.setText("Nivel " + (levelIndex + 1) + ": " + levelName);

        guiNode.attachChild(collectiblesText);
        guiNode.attachChild(timerText);
        guiNode.attachChild(levelNameText);
        guiNode.attachChild(carryText);

        // Pantalla de victoria
        String nextPrompt = hasNextLevel
                ? "[ENTER] Siguiente nivel   [R] Reiniciar"
                : "[ENTER] Seleccion de niveles   [R] Reiniciar";
        victoryText      = centered(font, "SIMULACION SUPERADA",
                new ColorRGBA(0.95f, 0.85f, 0.1f, 1f), base * 2.5f, h / 2f + 70f);
        victoryStarsText = centered(font, "[ * * * ]", COLOR_GOLD,  base * 2.0f, h / 2f + 20f);
        victoryStatsText = centered(font, "",          ColorRGBA.White, base * 1.1f, h / 2f - 20f);
        victorySubText   = centered(font, nextPrompt,  ColorRGBA.White, base * 1.1f, h / 2f - 55f);

        // Pantalla de captura
        capturedText    = centered(font, "CAPTURADO",
                new ColorRGBA(0.9f, 0.1f, 0.1f, 1f), base * 2.5f, h / 2f + 40f);
        capturedSubText = centered(font, "[R] Reiniciar nivel",
                ColorRGBA.White, base * 1.3f, h / 2f - 10f);

        hideEndScreens();
        guiNode.attachChild(victoryText);
        guiNode.attachChild(victoryStarsText);
        guiNode.attachChild(victoryStatsText);
        guiNode.attachChild(victorySubText);
        guiNode.attachChild(capturedText);
        guiNode.attachChild(capturedSubText);
    }

    // ── Actualizaciones de HUD ────────────────────────────────────────────────

    public void updateCollectibles(int keysCollected, int keysTotal,
                                   boolean goalLocked, int coinsCollected, int coinsTotal) {
        String keys  = goalLocked ? "Llaves: " + keysCollected + "/" + keysTotal + "  " : "Llaves: OK  ";
        collectiblesText.setText(keys + "Monedas: " + coinsCollected + "/" + coinsTotal);
    }

    public void updateTimer(float levelTime) {
        timerText.setText(String.format("%d:%02d", (int)(levelTime / 60), (int)(levelTime % 60)));
    }

    public void updateCarry(boolean carrying) {
        carryText.setText(carrying ? "[E] Colocar cubo" : "");
    }

    // ── Pantallas de fin ──────────────────────────────────────────────────────

    public void showVictory(int stars, float levelTime, int coinsCollected, int coinsTotal) {
        String starsLabel = switch (stars) {
            case 3 -> "[ * * * ]";
            case 2 -> "[ *  *   ]";
            default -> "[ *      ]";
        };
        setCentered(victoryStarsText, starsLabel);
        victoryStarsText.setColor(stars == 3 ? COLOR_GOLD : new ColorRGBA(0.8f, 0.8f, 0.8f, 1f));
        setCentered(victoryStatsText, String.format("Tiempo: %d:%02d   Monedas: %d/%d",
                (int)(levelTime / 60), (int)(levelTime % 60), coinsCollected, coinsTotal));
        victoryText.setCullHint(Spatial.CullHint.Never);
        victoryStarsText.setCullHint(Spatial.CullHint.Never);
        victoryStatsText.setCullHint(Spatial.CullHint.Never);
        victorySubText.setCullHint(Spatial.CullHint.Never);
    }

    public void showCapture() {
        capturedText.setCullHint(Spatial.CullHint.Never);
        capturedSubText.setCullHint(Spatial.CullHint.Never);
    }

    public void hideEndScreens() {
        for (BitmapText t : new BitmapText[]{
                victoryText, victoryStarsText, victoryStatsText, victorySubText,
                capturedText, capturedSubText})
            if (t != null) t.setCullHint(Spatial.CullHint.Always);
    }

    // ── Limpieza ──────────────────────────────────────────────────────────────

    public void cleanup() {
        for (BitmapText t : new BitmapText[]{
                collectiblesText, timerText, levelNameText, carryText,
                victoryText, victoryStarsText, victoryStatsText, victorySubText,
                capturedText, capturedSubText})
            if (t != null) guiNode.detachChild(t);
    }

    // ── Helpers privados ──────────────────────────────────────────────────────

    private BitmapText inline(BitmapFont font, float size, ColorRGBA color, float x, float y) {
        BitmapText t = new BitmapText(font, false);
        t.setSize(size);
        t.setColor(color);
        t.setLocalTranslation(x, y, 0);
        return t;
    }

    private BitmapText centered(BitmapFont font, String text, ColorRGBA color, float size, float y) {
        BitmapText t = new BitmapText(font, false);
        t.setSize(size);
        t.setColor(color);
        t.setText(text);
        t.setLocalTranslation((screenW - t.getLineWidth()) / 2f, y, 0);
        return t;
    }

    private void setCentered(BitmapText t, String text) {
        t.setText(text);
        t.setLocalTranslation((screenW - t.getLineWidth()) / 2f, t.getLocalTranslation().y, 0);
    }
}
