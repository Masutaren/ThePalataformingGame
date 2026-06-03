package com.mygame;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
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
 * los enemigos, la camara, el HUD y las condiciones de victoria/derrota.
 *
 * La logica de objetos movibles esta en ObjectManager.
 * La logica del HUD esta en GameHud.
 */
public class GameState extends BaseAppState implements ActionListener {

    private final int levelIndex;

    public GameState()               { this(0); }
    public GameState(int levelIndex) { this.levelIndex = levelIndex; }

    // ── Escena ────────────────────────────────────────────────────────────────
    private Node       rootNode, guiNode, levelNode;
    private Camera     cam;
    private GridLevel  currentLevel;
    private Player     player;
    private Geometry   playerGeom;
    private GridMovementControl movementControl;

    // ── Subsistemas ───────────────────────────────────────────────────────────
    private ObjectManager objects;
    private GameHud       hud;

    // ── Colectables ───────────────────────────────────────────────────────────
    private final List<Geometry> collectibleGeoms = new ArrayList<>();
    private boolean[] collected;
    private int keysCollected, keysTotal, coinsCollected, coinsTotal;
    private boolean goalLocked;
    private Geometry goalTileGeom;

    private static final ColorRGBA GOAL_LOCKED   = new ColorRGBA(0.4f,  0.08f, 0.08f, 1f);
    private static final ColorRGBA GOAL_UNLOCKED = new ColorRGBA(0.95f, 0.85f, 0.1f,  1f);

    // ── Enemigos ──────────────────────────────────────────────────────────────
    private final List<Enemy>    enemies       = new ArrayList<>();
    private final List<Geometry> visionMarkers = new ArrayList<>();

    // ── Estado del juego ──────────────────────────────────────────────────────
    private boolean gameWon, gameLost;
    private float   levelTime;

    // ── Camara ────────────────────────────────────────────────────────────────
    private static final float CAM_BEHIND    = 9f;
    private static final float CAM_HEIGHT    = 7f;
    private static final float CAM_ROT_SPEED = 8f;
    private float camTargetAngle  = 0f;
    private float camCurrentAngle = 0f;
    private final Vector3f camBehindDir = new Vector3f(0f, 0f, -1f);

    // ── Inicializacion ────────────────────────────────────────────────────────

    @Override
    protected void initialize(Application app) {
        SimpleApplication sa = (SimpleApplication) app;
        rootNode     = sa.getRootNode();
        guiNode      = sa.getGuiNode();
        cam          = app.getCamera();

        levelNode    = new Node("LevelNode");
        currentLevel = GridLevel.createLevel(levelIndex);
        player       = new Player(currentLevel.getStartX(), currentLevel.getStartZ());

        objects = new ObjectManager(currentLevel, levelNode, app.getAssetManager());

        buildLevelGeometry(app);
        buildPlayerGeometry(app);
        buildCollectibles(app);
        objects.build();
        buildEnemies(app);
        setupLights();
        setupInput(app);

        hud = new GameHud(app, guiNode, levelIndex, currentLevel.getName(),
                (levelIndex + 1) < GridLevel.LEVEL_COUNT);
        hud.updateCollectibles(keysCollected, keysTotal, goalLocked, coinsCollected, coinsTotal);
    }

    // ── Construccion del nivel ────────────────────────────────────────────────

    private void buildLevelGeometry(Application app) {
        for (int z = 0; z < currentLevel.getDepth(); z++) {
            for (int x = 0; x < currentLevel.getWidth(); x++) {
                CellType type = currentLevel.getCell(x, z);
                if (type == CellType.VOID) continue;

                float sy      = currentLevel.getSurfaceY(x, z);
                float halfH   = (GridLevel.VISUAL_DEPTH + sy + GridLevel.TILE_H) / 2f;
                float centerY = (sy + GridLevel.TILE_H - GridLevel.VISUAL_DEPTH) / 2f;

                ColorRGBA color = switch (type) {
                    case RAISED -> new ColorRGBA(0.40f, 0.60f, 0.90f, 1f);
                    case GOAL   -> GOAL_LOCKED;
                    default     -> new ColorRGBA(0.42f, 0.42f, 0.48f, 1f);
                };

                Geometry tile = Shapes.box(app.getAssetManager(),
                        "tile_" + x + "_" + z, GridLevel.OBJ_HALF, halfH, GridLevel.OBJ_HALF, color);
                tile.setLocalTranslation(x * GridLevel.CELL_SIZE, centerY, z * GridLevel.CELL_SIZE);
                levelNode.attachChild(tile);
                if (type == CellType.GOAL) goalTileGeom = tile;
            }
        }
    }

    private void buildPlayerGeometry(Application app) {
        float ph = GridLevel.PLAYER_HALF;
        playerGeom = Shapes.box(app.getAssetManager(), "Player",
                ph - 0.1f, ph, ph - 0.1f, new ColorRGBA(0.95f, 0.6f, 0.1f, 1f));
        playerGeom.setLocalTranslation(
                currentLevel.toPlayerPos(player.getGridX(), player.getGridZ()));

        movementControl = new GridMovementControl(player, currentLevel);
        movementControl.setMoveListener(this::onPlayerMoved);
        movementControl.setMoveInterceptor(objects::interceptMove);
        movementControl.setDirectionMapper(this::mapDirection);
        playerGeom.addControl(movementControl);
        levelNode.attachChild(playerGeom);
    }

    private void buildCollectibles(Application app) {
        List<GridLevel.CollectibleDef> defs = currentLevel.getCollectibles();
        collected = new boolean[defs.size()];
        keysCollected = 0; keysTotal = 0; coinsCollected = 0; coinsTotal = 0;

        for (int i = 0; i < defs.size(); i++) {
            GridLevel.CollectibleDef def = defs.get(i);
            boolean isKey = def.type == CollectibleType.KEY;
            float   size  = isKey ? 0.3f : 0.2f;
            ColorRGBA color = isKey
                    ? new ColorRGBA(0.1f, 0.95f, 1.0f, 1f)
                    : new ColorRGBA(1.0f, 0.85f, 0.0f, 1f);

            Geometry gem = Shapes.box(app.getAssetManager(), "col_" + i, size, size, size, color);
            gem.setLocalTranslation(currentLevel.toCollectiblePos(def.x, def.z));
            collectibleGeoms.add(gem);
            levelNode.attachChild(gem);
            if (isKey) keysTotal++; else coinsTotal++;
        }
        goalLocked = keysTotal > 0;
        if (!goalLocked) unlockGoal();
        SoundManager.stopMusic();
    }

    private void buildEnemies(Application app) {
        float hc = GridLevel.CELL_SIZE / 2f - 0.06f;
        float ph = GridLevel.PLAYER_HALF;

        for (GridLevel.EnemyDef def : currentLevel.getEnemies()) {
            Enemy enemy = new Enemy(def.startX, def.startZ, def.facingDX, def.facingDZ,
                    def.visionRange, def.patrolPath, currentLevel,
                    def.patrolInterval, def.chaseInterval);
            enemy.setCellBlocker(objects::isCellBlocked);

            Geometry geom = Shapes.box(app.getAssetManager(), "Enemy_" + enemies.size(),
                    ph - 0.1f, ph, ph - 0.1f, new ColorRGBA(0.9f, 0.15f, 0.15f, 1f));
            geom.setLocalTranslation(currentLevel.toPlayerPos(def.startX, def.startZ));
            enemy.setGeometry(geom);
            enemies.add(enemy);
            levelNode.attachChild(geom);

            for (int i = 0; i < def.visionRange; i++) {
                Geometry marker = new Geometry("vision_" + visionMarkers.size(),
                        new Box(hc, 0.02f, hc));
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

    private void setupLights() {
        levelNode.addLight(new AmbientLight(ColorRGBA.White.mult(0.5f)));
        levelNode.addLight(new DirectionalLight(
                new Vector3f(-1f, -2f, -1f).normalizeLocal(), ColorRGBA.White));
    }

    // ── Vision de enemigos ────────────────────────────────────────────────────

    private void updateVisionMarkers() {
        visionMarkers.forEach(m -> m.setCullHint(Spatial.CullHint.Always));
        int idx = 0;
        for (Enemy enemy : enemies) {
            for (int[] cell : enemy.getVisionCells()) {
                if (idx >= visionMarkers.size()) break;
                Geometry m = visionMarkers.get(idx++);
                m.setLocalTranslation(
                        cell[0] * GridLevel.CELL_SIZE,
                        currentLevel.getSurfaceY(cell[0], cell[1]) + GridLevel.TILE_H + 0.02f,
                        cell[1] * GridLevel.CELL_SIZE);
                m.setCullHint(Spatial.CullHint.Never);
            }
        }
    }

    // ── Logica de juego ───────────────────────────────────────────────────────

    private void onPlayerMoved(int x, int z) {
        if (gameWon || gameLost) return;
        checkCollectible(x, z);
        checkGoal(x, z);
        if (!gameWon) checkEnemyDetection();
    }

    private void checkCollectible(int x, int z) {
        List<GridLevel.CollectibleDef> defs = currentLevel.getCollectibles();
        for (int i = 0; i < defs.size(); i++) {
            GridLevel.CollectibleDef def = defs.get(i);
            if (!collected[i] && def.x == x && def.z == z) {
                collected[i] = true;
                collectibleGeoms.get(i).setCullHint(Spatial.CullHint.Always);
                if (def.type == CollectibleType.KEY) {
                    keysCollected++;
                    if (keysCollected >= keysTotal) unlockGoal();
                } else {
                    coinsCollected++;
                }
                SoundManager.playCollect();
                hud.updateCollectibles(keysCollected, keysTotal, goalLocked, coinsCollected, coinsTotal);
                break;
            }
        }
    }

    private void unlockGoal() {
        goalLocked = false;
        if (goalTileGeom != null)
            goalTileGeom.setMaterial(Shapes.litMat(getApplication().getAssetManager(), GOAL_UNLOCKED));
    }

    private void checkGoal(int x, int z) {
        if (!gameWon && !goalLocked
                && x == currentLevel.getGoalX() && z == currentLevel.getGoalZ())
            triggerVictory();
    }

    private void checkEnemyDetection() {
        if (gameLost) return;
        int px = player.getGridX(), pz = player.getGridZ();
        for (Enemy enemy : enemies) {
            int ex = enemy.getGridX(), ez = enemy.getGridZ();
            boolean sameCell = (ex == px && ez == pz);
            boolean inFront  = !enemy.isAnimating()
                    && ex + enemy.getFacingDX() == px
                    && ez + enemy.getFacingDZ() == pz;
            if (sameCell || inFront) { triggerCapture(); return; }
        }
    }

    private int calculateStars() {
        boolean allCoins = coinsTotal == 0 || coinsCollected >= coinsTotal;
        boolean gold     = levelTime <= currentLevel.getGoldTime();
        boolean silver   = levelTime <= currentLevel.getSilverTime();
        if (gold && allCoins) return 3;
        if (silver || allCoins) return 2;
        return 1;
    }

    private void triggerVictory() {
        gameWon = true;
        movementControl.setEnabled(false);
        int stars = calculateStars();
        SaveData.completeLevel(levelIndex, stars);
        SoundManager.playCompleted();
        hud.showVictory(stars, levelTime, coinsCollected, coinsTotal);
    }

    private void triggerCapture() {
        gameLost = true;
        movementControl.setEnabled(false);
        SoundManager.playFailed();
        hud.showCapture();
    }

    public void restartLevel() {
        player.setGridPosition(currentLevel.getStartX(), currentLevel.getStartZ());
        playerGeom.setLocalTranslation(
                currentLevel.toPlayerPos(player.getGridX(), player.getGridZ()));

        for (int i = 0; i < collected.length; i++) {
            collected[i] = false;
            collectibleGeoms.get(i).setCullHint(Spatial.CullHint.Never);
        }
        keysCollected = 0; coinsCollected = 0; levelTime = 0f;

        if (keysTotal > 0 && goalTileGeom != null) {
            goalLocked = true;
            goalTileGeom.setMaterial(Shapes.litMat(getApplication().getAssetManager(), GOAL_LOCKED));
        }

        enemies.forEach(Enemy::reset);
        updateVisionMarkers();
        objects.reset();

        gameWon = false; gameLost = false;
        movementControl.setEnabled(true);
        hud.hideEndScreens();
        hud.updateCollectibles(keysCollected, keysTotal, goalLocked, coinsCollected, coinsTotal);
        hud.updateCarry(false);
    }

    /** Llamado por PauseState al continuar. */
    public void resume() {
        getApplication().getInputManager().setCursorVisible(false);
        if (!gameWon && !gameLost) movementControl.setEnabled(true);
    }

    // ── Camara ────────────────────────────────────────────────────────────────

    private int[] mapDirection(String name) {
        float fx = -(float)Math.sin(camTargetAngle);
        float fz =  (float)Math.cos(camTargetAngle);
        int cfx, cfz;
        if (Math.abs(fx) >= Math.abs(fz)) { cfx = fx >= 0 ? 1 : -1; cfz = 0; }
        else                              { cfx = 0; cfz = fz >= 0 ? 1 : -1; }
        return switch (name) {
            case "MoveNorth" -> new int[]{ cfx,  cfz};
            case "MoveSouth" -> new int[]{-cfx, -cfz};
            case "MoveWest"  -> new int[]{ cfz, -cfx};
            case "MoveEast"  -> new int[]{-cfz,  cfx};
            default          -> new int[]{0, 0};
        };
    }

    // ── Input ─────────────────────────────────────────────────────────────────

    private void setupInput(Application app) {
        app.getInputManager().addMapping("MoveNorth",
                new KeyTrigger(KeyInput.KEY_W), new KeyTrigger(KeyInput.KEY_UP));
        app.getInputManager().addMapping("MoveSouth",
                new KeyTrigger(KeyInput.KEY_S), new KeyTrigger(KeyInput.KEY_DOWN));
        app.getInputManager().addMapping("MoveWest",  new KeyTrigger(KeyInput.KEY_A));
        app.getInputManager().addMapping("MoveEast",  new KeyTrigger(KeyInput.KEY_D));
        app.getInputManager().addMapping("CamLeft",   new KeyTrigger(KeyInput.KEY_LEFT));
        app.getInputManager().addMapping("CamRight",  new KeyTrigger(KeyInput.KEY_RIGHT));
        app.getInputManager().addMapping("Restart",   new KeyTrigger(KeyInput.KEY_R));
        app.getInputManager().addMapping("Pause",     new KeyTrigger(KeyInput.KEY_ESCAPE));
        app.getInputManager().addMapping("NextLevel",
                new KeyTrigger(KeyInput.KEY_RETURN), new KeyTrigger(KeyInput.KEY_NUMPADENTER));
        app.getInputManager().addMapping("Interact",  new KeyTrigger(KeyInput.KEY_E));

        app.getInputManager().addListener(movementControl,
                "MoveNorth", "MoveSouth", "MoveWest", "MoveEast");
        app.getInputManager().addListener(this,
                "Restart", "Pause", "NextLevel", "Interact", "CamLeft", "CamRight");
        app.getInputManager().setCursorVisible(false);
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed) return;
        switch (name) {
            case "Pause" -> {
                if (!gameWon && !gameLost
                        && getStateManager().getState(PauseState.class) == null) {
                    movementControl.setEnabled(false);
                    getStateManager().attach(new PauseState());
                }
            }
            case "Restart" -> {
                if (getStateManager().getState(PauseState.class) == null) restartLevel();
            }
            case "NextLevel" -> {
                if (!gameWon) return;
                int next = levelIndex + 1;
                getStateManager().detach(this);
                getStateManager().attach(next < GridLevel.LEVEL_COUNT
                        ? new GameState(next) : new LevelSelectState());
            }
            case "Interact" -> {
                if (gameWon || gameLost || !movementControl.isEnabled()) return;
                if (getStateManager().getState(PauseState.class) != null) return;
                int[] dir = mapDirection("MoveNorth");
                objects.handleInteract(dir[0], dir[1],
                        player.getGridX(), player.getGridZ(),
                        playerGeom.getLocalTranslation());
                hud.updateCarry(objects.isCarrying());
            }
            case "CamLeft"  -> camTargetAngle -= (float)(Math.PI / 2);
            case "CamRight" -> camTargetAngle += (float)(Math.PI / 2);
        }
    }

    // ── Ciclo de vida ─────────────────────────────────────────────────────────

    @Override
    public void update(float tpf) {
        super.update(tpf);

        // Camara
        Vector3f playerPos = playerGeom.getWorldTranslation();
        float diff = camTargetAngle - camCurrentAngle;
        while (diff >  Math.PI) diff -= 2f * (float)Math.PI;
        while (diff < -Math.PI) diff += 2f * (float)Math.PI;
        camCurrentAngle += diff * Math.min(tpf * CAM_ROT_SPEED, 1f);
        camBehindDir.set((float)Math.sin(camCurrentAngle), 0f, -(float)Math.cos(camCurrentAngle));
        cam.setLocation(playerPos.clone()
                .addLocal(camBehindDir.mult(CAM_BEHIND)).addLocal(0f, CAM_HEIGHT, 0f));
        cam.lookAt(playerPos.add(0f, 1f, 0f), Vector3f.UNIT_Y);

        // Colectables girando
        for (int i = 0; i < collectibleGeoms.size(); i++)
            if (!collected[i]) collectibleGeoms.get(i).rotate(0, tpf * 2f, 0);

        // Objetos movibles y objeto cargado
        objects.tick(tpf, playerGeom.getLocalTranslation());

        // Timer y enemigos (pausado si hay pausa o fin de partida)
        if (gameWon || gameLost || getStateManager().getState(PauseState.class) != null) return;

        levelTime += tpf;
        hud.updateTimer(levelTime);

        int px = player.getGridX(), pz = player.getGridZ();
        boolean anyMoved = false;
        for (Enemy enemy : enemies)
            if (enemy.tickUpdate(tpf, px, pz)) anyMoved = true;
        if (anyMoved) { updateVisionMarkers(); checkEnemyDetection(); }
    }

    @Override protected void onEnable()  { rootNode.attachChild(levelNode); }
    @Override protected void onDisable() { levelNode.removeFromParent(); }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(movementControl);
        app.getInputManager().removeListener(this);
        for (String m : new String[]{
                "MoveNorth","MoveSouth","MoveWest","MoveEast",
                "Restart","Pause","NextLevel","Interact","CamLeft","CamRight"})
            if (app.getInputManager().hasMapping(m)) app.getInputManager().deleteMapping(m);
        if (hud != null) hud.cleanup();
    }
}
