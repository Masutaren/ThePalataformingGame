package com.mygame;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import java.util.ArrayList;
import java.util.List;

/**
 * Estado principal del juego. Orquesta el nivel, el jugador, los colectables,
 * los enemigos, la cámara, el HUD y las condiciones de victoria/derrota.
 */
public class GameState extends BaseAppState implements ActionListener {

    // Indice del nivel actual (0-based)
    private final int levelIndex;

    public GameState()              { this(0); }
    public GameState(int levelIndex){ this.levelIndex = levelIndex; }

    private Node rootNode;
    private Node guiNode;
    private Node levelNode;
    private Camera cam;

    private GridLevel currentLevel;
    private Player player;
    private Geometry playerGeom;
    private GridMovementControl movementControl;

    // ── Colectables ───────────────────────────────────────────────────────────
    private final List<Geometry> collectibleGeoms = new ArrayList<>();
    private boolean[] collected;
    private int collectedCount = 0;

    // ── Enemigos ──────────────────────────────────────────────────────────────
    private final List<Enemy>    enemies         = new ArrayList<>();
    private final List<Geometry> visionMarkers   = new ArrayList<>();

    // ── Estado del juego ──────────────────────────────────────────────────────
    private boolean gameWon  = false;
    private boolean gameLost = false;

    // ── HUD ───────────────────────────────────────────────────────────────────
    private BitmapText hudText;
    private BitmapText levelNameText;
    private BitmapText victoryText;
    private BitmapText victorySubText;
    private BitmapText capturedText;
    private BitmapText capturedSubText;

    private static final Vector3f CAM_OFFSET = new Vector3f(0f, 14f, 12f);

    // ── Inicialización ────────────────────────────────────────────────────────

    @Override
    protected void initialize(Application app) {
        SimpleApplication sa = (SimpleApplication) app;
        this.rootNode = sa.getRootNode();
        this.guiNode  = sa.getGuiNode();
        this.cam      = app.getCamera();

        levelNode    = new Node("LevelNode");
        currentLevel = GridLevel.createLevel(levelIndex);
        player       = new Player(currentLevel.getStartX(), currentLevel.getStartZ());

        buildLevelGeometry(app);
        buildPlayerGeometry(app);
        buildCollectibles(app);
        buildEnemies(app);
        setupLights();
        setupInput(app);
        setupHUD(app);
    }

    // ── Construcción del nivel ────────────────────────────────────────────────

    private void buildLevelGeometry(Application app) {
        float halfCell = GridLevel.CELL_SIZE / 2f - 0.06f;

        for (int z = 0; z < currentLevel.getDepth(); z++) {
            for (int x = 0; x < currentLevel.getWidth(); x++) {
                CellType type = currentLevel.getCell(x, z);
                if (type == CellType.VOID) continue;

                float worldX   = x * GridLevel.CELL_SIZE;
                float surfaceY = currentLevel.getSurfaceY(x, z);
                float worldZ   = z * GridLevel.CELL_SIZE;

                if (type == CellType.RAISED) {
                    Geometry pillar = makeBox(app, "pillar_" + x + "_" + z,
                            halfCell, GridLevel.CELL_HEIGHT / 2f, halfCell,
                            new ColorRGBA(0.25f, 0.35f, 0.6f, 1f));
                    pillar.setLocalTranslation(worldX, GridLevel.CELL_HEIGHT / 2f, worldZ);
                    levelNode.attachChild(pillar);
                }

                ColorRGBA tileColor = switch (type) {
                    case RAISED -> new ColorRGBA(0.4f,  0.6f,  0.9f,  1f);
                    case GOAL   -> new ColorRGBA(0.95f, 0.85f, 0.1f,  1f);
                    default     -> new ColorRGBA(0.45f, 0.45f, 0.5f,  1f);
                };

                Geometry tile = makeBox(app, "tile_" + x + "_" + z,
                        halfCell, GridLevel.TILE_H / 2f, halfCell, tileColor);
                tile.setLocalTranslation(worldX, surfaceY + GridLevel.TILE_H / 2f, worldZ);
                levelNode.attachChild(tile);
            }
        }
    }

    private void buildPlayerGeometry(Application app) {
        float ph = GridLevel.PLAYER_HALF;
        playerGeom = makeBox(app, "Player", ph - 0.1f, ph, ph - 0.1f,
                new ColorRGBA(0.95f, 0.6f, 0.1f, 1f));
        playerGeom.setLocalTranslation(
                currentLevel.toPlayerPos(player.getGridX(), player.getGridZ()));

        movementControl = new GridMovementControl(player, currentLevel);
        movementControl.setMoveListener(this::onPlayerMoved);
        playerGeom.addControl(movementControl);
        levelNode.attachChild(playerGeom);
    }

    private void buildCollectibles(Application app) {
        List<int[]> positions = currentLevel.getCollectibles();
        collected = new boolean[positions.size()];
        collectibleGeoms.clear();
        collectedCount = 0;

        for (int i = 0; i < positions.size(); i++) {
            int cx = positions.get(i)[0];
            int cz = positions.get(i)[1];
            Geometry gem = makeBox(app, "collectible_" + i,
                    0.2f, 0.2f, 0.2f,
                    new ColorRGBA(1f, 0.9f, 0f, 1f));
            gem.setLocalTranslation(currentLevel.toCollectiblePos(cx, cz));
            collectibleGeoms.add(gem);
            levelNode.attachChild(gem);
        }
    }

    private void buildEnemies(Application app) {
        float halfCell = GridLevel.CELL_SIZE / 2f - 0.06f;

        for (GridLevel.EnemyDef def : currentLevel.getEnemies()) {
            Enemy enemy = new Enemy(
                    def.startX, def.startZ,
                    def.facingDX, def.facingDZ,
                    def.visionRange, def.patrolPath,
                    currentLevel);

            float ph = GridLevel.PLAYER_HALF;
            Geometry geom = makeBox(app, "Enemy_" + enemies.size(),
                    ph - 0.1f, ph, ph - 0.1f,
                    new ColorRGBA(0.9f, 0.15f, 0.15f, 1f)); // rojo
            geom.setLocalTranslation(currentLevel.toPlayerPos(def.startX, def.startZ));
            enemy.setGeometry(geom);
            enemies.add(enemy);
            levelNode.attachChild(geom);

            // Pre-crear marcadores de visión para este enemigo (uno por celda máxima)
            for (int i = 0; i < def.visionRange; i++) {
                Geometry marker = new Geometry("vision_" + visionMarkers.size(),
                        new Box(halfCell, 0.02f, halfCell));
                Material mat = new Material(app.getAssetManager(),
                        "Common/MatDefs/Misc/Unshaded.j3md");
                mat.setColor("Color", new ColorRGBA(1f, 0.1f, 0.1f, 0.5f));
                mat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
                mat.getAdditionalRenderState().setDepthWrite(false);
                marker.setMaterial(mat);
                marker.setQueueBucket(RenderQueue.Bucket.Transparent);
                marker.setCullHint(Spatial.CullHint.Always);
                visionMarkers.add(marker);
                levelNode.attachChild(marker);
            }
        }

        updateVisionMarkers();
    }

    // ── Visión de enemigos ────────────────────────────────────────────────────

    private void updateVisionMarkers() {
        // Ocultar todos los marcadores
        for (Geometry marker : visionMarkers) {
            marker.setCullHint(Spatial.CullHint.Always);
        }

        int markerIndex = 0;
        for (Enemy enemy : enemies) {
            List<int[]> cells = enemy.getVisionCells();
            for (int[] cell : cells) {
                if (markerIndex >= visionMarkers.size()) break;
                float worldX   = cell[0] * GridLevel.CELL_SIZE;
                float surfaceY = currentLevel.getSurfaceY(cell[0], cell[1]);
                float worldZ   = cell[1] * GridLevel.CELL_SIZE;
                Geometry marker = visionMarkers.get(markerIndex);
                marker.setLocalTranslation(worldX, surfaceY + GridLevel.TILE_H + 0.02f, worldZ);
                marker.setCullHint(Spatial.CullHint.Never);
                markerIndex++;
            }
        }
    }

    // ── Lógica de juego ───────────────────────────────────────────────────────

    /** Llamado por GridMovementControl al terminar cada movimiento del jugador. */
    private void onPlayerMoved(int x, int z) {
        if (gameWon || gameLost) return;

        checkCollectible(x, z);
        checkGoal(x, z);
        if (gameWon) return;

        // Detectar inmediatamente si el jugador entró en la visión de un enemigo
        checkEnemyDetection();
    }

    private void checkCollectible(int x, int z) {
        List<int[]> positions = currentLevel.getCollectibles();
        for (int i = 0; i < positions.size(); i++) {
            if (!collected[i]
                    && positions.get(i)[0] == x
                    && positions.get(i)[1] == z) {
                collected[i] = true;
                collectedCount++;
                collectibleGeoms.get(i).setCullHint(Spatial.CullHint.Always);
                updateHUD();
                break;
            }
        }
    }

    private void checkGoal(int x, int z) {
        if (!gameWon && x == currentLevel.getGoalX() && z == currentLevel.getGoalZ()) {
            triggerVictory();
        }
    }

    private void checkEnemyDetection() {
        if (gameLost) return;
        for (Enemy enemy : enemies) {
            boolean sameCell = enemy.getGridX() == player.getGridX()
                            && enemy.getGridZ() == player.getGridZ();
            if (sameCell || enemy.canSeePlayer(player.getGridX(), player.getGridZ())) {
                triggerCapture();
                return;
            }
        }
    }

    private void triggerVictory() {
        gameWon = true;
        movementControl.setEnabled(false);
        victoryText.setCullHint(Spatial.CullHint.Never);
        victorySubText.setCullHint(Spatial.CullHint.Never);
    }

    private void triggerCapture() {
        gameLost = true;
        movementControl.setEnabled(false);
        capturedText.setCullHint(Spatial.CullHint.Never);
        capturedSubText.setCullHint(Spatial.CullHint.Never);
    }

    public void restartLevel() {
        // Reposicionar jugador
        player.setGridPosition(currentLevel.getStartX(), currentLevel.getStartZ());
        playerGeom.setLocalTranslation(
                currentLevel.toPlayerPos(player.getGridX(), player.getGridZ()));

        // Restaurar colectables
        for (int i = 0; i < collected.length; i++) {
            collected[i] = false;
            collectibleGeoms.get(i).setCullHint(Spatial.CullHint.Never);
        }
        collectedCount = 0;

        // Restaurar enemigos
        for (Enemy enemy : enemies) {
            enemy.reset();
        }
        updateVisionMarkers();

        // Restaurar estado
        gameWon  = false;
        gameLost = false;
        movementControl.setEnabled(true);
        victoryText.setCullHint(Spatial.CullHint.Always);
        victorySubText.setCullHint(Spatial.CullHint.Always);
        capturedText.setCullHint(Spatial.CullHint.Always);
        capturedSubText.setCullHint(Spatial.CullHint.Always);
        updateHUD();
    }

    // ── HUD ───────────────────────────────────────────────────────────────────

    private void setupHUD(Application app) {
        BitmapFont font = app.getAssetManager().loadFont("Interface/Fonts/Default.fnt");
        int w = app.getCamera().getWidth();
        int h = app.getCamera().getHeight();
        int total = currentLevel.getCollectibles().size();

        // Contador de colectables
        hudText = new BitmapText(font, false);
        hudText.setSize(font.getCharSet().getRenderedSize() * 1.4f);
        hudText.setColor(ColorRGBA.White);
        hudText.setLocalTranslation(15, h - 15, 0);
        hudText.setText("Colectables: 0 / " + total);
        guiNode.attachChild(hudText);

        // Nombre del nivel — esquina sup-izq bajo el contador
        levelNameText = new BitmapText(font, false);
        levelNameText.setSize(font.getCharSet().getRenderedSize() * 1.0f);
        levelNameText.setColor(new ColorRGBA(0.7f, 0.7f, 0.9f, 1f));
        levelNameText.setText("Nivel " + (levelIndex + 1) + ": " + currentLevel.getName());
        levelNameText.setLocalTranslation(15, h - 40, 0);
        guiNode.attachChild(levelNameText);

        // ── Victoria ──
        boolean hasNext = (levelIndex + 1) < GridLevel.LEVEL_COUNT;
        String nextPrompt = hasNext
                ? "[ENTER] Siguiente nivel   [R] Reiniciar"
                : "[ENTER] Menu Principal   [R] Reiniciar";
        victoryText = makeCenteredText(font, "SIMULACION SUPERADA",
                new ColorRGBA(0.95f, 0.85f, 0.1f, 1f), 2.5f, w, h / 2f + 40f);
        victorySubText = makeCenteredText(font, nextPrompt,
                ColorRGBA.White, 1.1f, w, h / 2f - 10f);
        victoryText.setCullHint(Spatial.CullHint.Always);
        victorySubText.setCullHint(Spatial.CullHint.Always);

        // ── Capturado ──
        capturedText = makeCenteredText(font, "CAPTURADO",
                new ColorRGBA(0.9f, 0.1f, 0.1f, 1f), 2.5f, w, h / 2f + 40f);
        capturedSubText = makeCenteredText(font, "[R] Reiniciar nivel",
                ColorRGBA.White, 1.3f, w, h / 2f - 10f);
        capturedText.setCullHint(Spatial.CullHint.Always);
        capturedSubText.setCullHint(Spatial.CullHint.Always);

        guiNode.attachChild(victoryText);
        guiNode.attachChild(victorySubText);
        guiNode.attachChild(capturedText);
        guiNode.attachChild(capturedSubText);
    }

    private BitmapText makeCenteredText(BitmapFont font, String text,
                                         ColorRGBA color, float sizeMult,
                                         int screenW, float y) {
        BitmapText bt = new BitmapText(font, false);
        bt.setSize(font.getCharSet().getRenderedSize() * sizeMult);
        bt.setColor(color);
        bt.setText(text);
        bt.setLocalTranslation((screenW - bt.getLineWidth()) / 2f, y, 0);
        return bt;
    }

    private void updateHUD() {
        int total = currentLevel.getCollectibles().size();
        hudText.setText("Colectables: " + collectedCount + " / " + total);
    }

    // ── Luces ─────────────────────────────────────────────────────────────────

    private void setupLights() {
        levelNode.addLight(new AmbientLight(ColorRGBA.White.mult(0.5f)));
        levelNode.addLight(new DirectionalLight(
                new Vector3f(-1f, -2f, -1f).normalizeLocal(),
                ColorRGBA.White.mult(1.0f)));
    }

    // ── Input ─────────────────────────────────────────────────────────────────

    private void setupInput(Application app) {
        app.getInputManager().addMapping("MoveNorth",
                new KeyTrigger(KeyInput.KEY_W), new KeyTrigger(KeyInput.KEY_UP));
        app.getInputManager().addMapping("MoveSouth",
                new KeyTrigger(KeyInput.KEY_S), new KeyTrigger(KeyInput.KEY_DOWN));
        app.getInputManager().addMapping("MoveWest",
                new KeyTrigger(KeyInput.KEY_A), new KeyTrigger(KeyInput.KEY_LEFT));
        app.getInputManager().addMapping("MoveEast",
                new KeyTrigger(KeyInput.KEY_D), new KeyTrigger(KeyInput.KEY_RIGHT));
        app.getInputManager().addMapping("Restart",
                new KeyTrigger(KeyInput.KEY_R));
        app.getInputManager().addMapping("Pause",
                new KeyTrigger(KeyInput.KEY_ESCAPE));
        app.getInputManager().addMapping("NextLevel",
                new KeyTrigger(KeyInput.KEY_RETURN),
                new KeyTrigger(KeyInput.KEY_NUMPADENTER));

        app.getInputManager().addListener(movementControl,
                "MoveNorth", "MoveSouth", "MoveWest", "MoveEast");
        app.getInputManager().addListener(this, "Restart", "Pause", "NextLevel");

        // Ocultar cursor del sistema operativo durante el juego
        app.getInputManager().setCursorVisible(false);
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed) return;

        switch (name) {
            case "Pause" -> {
                // Solo pausar si el juego está en curso y no hay ya un menú de pausa
                if (!gameWon && !gameLost
                        && getStateManager().getState(PauseState.class) == null) {
                    movementControl.setEnabled(false);
                    getStateManager().attach(new PauseState());
                }
            }
            case "Restart" -> {
                if (getStateManager().getState(PauseState.class) == null) {
                    restartLevel();
                }
            }
            case "NextLevel" -> {
                if (!gameWon) return; // solo actúa al ganar
                int next = levelIndex + 1;
                getStateManager().detach(this);
                if (next < GridLevel.LEVEL_COUNT) {
                    getStateManager().attach(new GameState(next));
                } else {
                    getStateManager().attach(new MenuState());
                }
            }
        }
    }

    /** Llamado por PauseState al continuar o reiniciar. Re-habilita el movimiento. */
    public void resume() {
        getApplication().getInputManager().setCursorVisible(false);
        // Solo re-habilitar movimiento si el juego aún no terminó
        if (!gameWon && !gameLost) {
            movementControl.setEnabled(true);
        }
    }

    // ── Utilidad ──────────────────────────────────────────────────────────────

    private Geometry makeBox(Application app, String name,
                             float hx, float hy, float hz, ColorRGBA color) {
        Geometry g = new Geometry(name, new Box(hx, hy, hz));
        Material mat = new Material(app.getAssetManager(),
                "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color);
        g.setMaterial(mat);
        return g;
    }

    // ── Ciclo de vida ─────────────────────────────────────────────────────────

    @Override
    public void update(float tpf) {
        super.update(tpf);

        // Cámara sigue al jugador
        Vector3f playerPos = playerGeom.getWorldTranslation();
        Vector3f lookAt    = playerPos.add(0f, 0.5f, 0f);
        cam.setLocation(lookAt.add(CAM_OFFSET));
        cam.lookAt(lookAt, Vector3f.UNIT_Y);

        // Animar colectables
        for (int i = 0; i < collectibleGeoms.size(); i++) {
            if (!collected[i]) {
                collectibleGeoms.get(i).rotate(0, tpf * 2f, 0);
            }
        }

        // Timer de enemigos — se congela si hay pausa o el juego terminó
        if (gameWon || gameLost || getStateManager().getState(PauseState.class) != null) return;

        boolean anyMoved = false;
        int px = player.getGridX(), pz = player.getGridZ();
        for (Enemy enemy : enemies) {
            if (enemy.tickUpdate(tpf, px, pz)) anyMoved = true;
        }
        if (anyMoved) {
            updateVisionMarkers();
            checkEnemyDetection();
        }
    }

    @Override
    protected void onEnable() {
        rootNode.attachChild(levelNode);
    }

    @Override
    protected void onDisable() {
        levelNode.removeFromParent();
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(movementControl);
        app.getInputManager().removeListener(this);
        app.getInputManager().deleteMapping("MoveNorth");
        app.getInputManager().deleteMapping("MoveSouth");
        app.getInputManager().deleteMapping("MoveWest");
        app.getInputManager().deleteMapping("MoveEast");
        app.getInputManager().deleteMapping("Restart");
        app.getInputManager().deleteMapping("Pause");
        if (app.getInputManager().hasMapping("NextLevel"))
            app.getInputManager().deleteMapping("NextLevel");

        if (hudText        != null) guiNode.detachChild(hudText);
        if (levelNameText  != null) guiNode.detachChild(levelNameText);
        if (victoryText    != null) guiNode.detachChild(victoryText);
        if (victorySubText != null) guiNode.detachChild(victorySubText);
        if (capturedText   != null) guiNode.detachChild(capturedText);
        if (capturedSubText!= null) guiNode.detachChild(capturedSubText);
    }
}
