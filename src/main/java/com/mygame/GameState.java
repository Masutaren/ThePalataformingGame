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

    // ── Objetos movibles ──────────────────────────────────────────────────────
    private final List<MovableObject> movableObjects = new ArrayList<>();
    private MovableObject carriedObject = null;

    // ── Colectables ───────────────────────────────────────────────────────────
    private final List<Geometry> collectibleGeoms = new ArrayList<>();
    private boolean[] collected;
    private int keysCollected  = 0;
    private int keysTotal      = 0;
    private int coinsCollected = 0;
    private int coinsTotal     = 0;
    private boolean goalLocked = false;
    private Geometry goalTileGeom; // referencia para cambiar color al desbloquear

    // ── Timer y calificacion ──────────────────────────────────────────────────
    private float levelTime = 0f;

    // ── Materiales reutilizables para la META ─────────────────────────────────
    private static final ColorRGBA GOAL_LOCKED_COLOR   = new ColorRGBA(0.4f, 0.08f, 0.08f, 1f);
    private static final ColorRGBA GOAL_UNLOCKED_COLOR = new ColorRGBA(0.95f, 0.85f, 0.1f,  1f);

    // ── Enemigos ──────────────────────────────────────────────────────────────
    private final List<Enemy>    enemies         = new ArrayList<>();
    private final List<Geometry> visionMarkers   = new ArrayList<>();

    // ── Estado del juego ──────────────────────────────────────────────────────
    private boolean gameWon  = false;
    private boolean gameLost = false;

    // ── HUD ───────────────────────────────────────────────────────────────────
    private BitmapText hudText;
    private BitmapText timerText;
    private BitmapText levelNameText;
    private BitmapText victoryText;
    private BitmapText victoryStarsText;
    private BitmapText victoryStatsText;
    private BitmapText victorySubText;
    private BitmapText capturedText;
    private BitmapText capturedSubText;
    private BitmapText carryHudText;

    private static final Vector3f CAM_OFFSET = new Vector3f(0f, 14f, 12f);
    private com.jme3.asset.AssetManager assetManager;

    // ── Inicialización ────────────────────────────────────────────────────────

    @Override
    protected void initialize(Application app) {
        SimpleApplication sa = (SimpleApplication) app;
        this.rootNode     = sa.getRootNode();
        this.guiNode      = sa.getGuiNode();
        this.cam          = app.getCamera();
        this.assetManager = app.getAssetManager();

        levelNode    = new Node("LevelNode");
        currentLevel = GridLevel.createLevel(levelIndex);
        player       = new Player(currentLevel.getStartX(), currentLevel.getStartZ());

        buildLevelGeometry(app);
        buildPlayerGeometry(app);
        buildCollectibles(app);
        buildObjects(app);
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
                    case GOAL   -> GOAL_LOCKED_COLOR; // empieza bloqueada; se desbloquea al tener llaves
                    default     -> new ColorRGBA(0.45f, 0.45f, 0.5f,  1f);
                };

                Geometry tile = makeBox(app, "tile_" + x + "_" + z,
                        halfCell, GridLevel.TILE_H / 2f, halfCell, tileColor);
                tile.setLocalTranslation(worldX, surfaceY + GridLevel.TILE_H / 2f, worldZ);
                levelNode.attachChild(tile);

                if (type == CellType.GOAL) goalTileGeom = tile;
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
        movementControl.setMoveInterceptor(this::interceptMove);
        playerGeom.addControl(movementControl);
        levelNode.attachChild(playerGeom);
    }

    private void buildCollectibles(Application app) {
        List<GridLevel.CollectibleDef> defs = currentLevel.getCollectibles();
        collected = new boolean[defs.size()];
        collectibleGeoms.clear();
        keysCollected = 0; keysTotal = 0;
        coinsCollected = 0; coinsTotal = 0;

        for (int i = 0; i < defs.size(); i++) {
            GridLevel.CollectibleDef def = defs.get(i);
            boolean isKey = def.type == CollectibleType.KEY;

            // Llave: cubo cyan mas grande. Moneda: cubo dorado pequeño.
            float size  = isKey ? 0.3f : 0.2f;
            ColorRGBA color = isKey
                    ? new ColorRGBA(0.1f, 0.95f, 1.0f, 1f)   // cyan
                    : new ColorRGBA(1.0f, 0.85f, 0.0f, 1f);  // dorado

            Geometry gem = makeBox(app, "collectible_" + i, size, size, size, color);
            gem.setLocalTranslation(currentLevel.toCollectiblePos(def.x, def.z));
            collectibleGeoms.add(gem);
            levelNode.attachChild(gem);

            if (isKey) keysTotal++; else coinsTotal++;
        }

        // Si no hay llaves, la meta ya esta abierta desde el principio
        goalLocked = keysTotal > 0;
        if (!goalLocked) unlockGoal();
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

    // ── Objetos movibles ──────────────────────────────────────────────────────
    // Todos los objetos son empujables (caminar hacia ellos) Y levantables (tecla E).
    // Tamanio y desplazamiento de "cargado" encima del jugador.
    private static final float OBJ_HALF   = 0.55f;
    private static final float OBJ_CARRY_Y = GridLevel.PLAYER_HALF + OBJ_HALF + 0.15f;

    private void buildObjects(Application app) {
        for (GridLevel.ObjectDef def : currentLevel.getObjects()) {
            MovableObject obj  = new MovableObject(def.x, def.z);
            ColorRGBA     color = new ColorRGBA(0.60f, 0.42f, 0.18f, 1f); // ocre/marron unificado
            Geometry      geom  = makeBox(app, "Obj_" + movableObjects.size(),
                                          OBJ_HALF, OBJ_HALF, OBJ_HALF, color);
            geom.setLocalTranslation(objectWorldPos(def.x, def.z));
            obj.setGeometry(geom);
            movableObjects.add(obj);
            levelNode.attachChild(geom);
        }
    }

    /** Posicion world del centro de un objeto posado sobre la celda (x, z). */
    private Vector3f objectWorldPos(int x, int z) {
        float surfY = currentLevel.getSurfaceY(x, z);
        return new Vector3f(x * GridLevel.CELL_SIZE, surfY + GridLevel.TILE_H + OBJ_HALF,
                            z * GridLevel.CELL_SIZE);
    }

    private MovableObject getObjectAt(int x, int z) {
        for (MovableObject obj : movableObjects) {
            if (!obj.isCarried() && obj.getGridX() == x && obj.getGridZ() == z) return obj;
        }
        return null;
    }

    /**
     * Destino valido para empujar: dentro del grid, no VOID y sin objeto.
     * Respeta la diferencia de altura maxima igual que el movimiento normal.
     */
    private boolean canPushTo(int fromX, int fromZ, int toX, int toZ) {
        if (toX < 0 || toZ < 0 || toX >= currentLevel.getWidth() || toZ >= currentLevel.getDepth())
            return false;
        if (currentLevel.getCell(toX, toZ) == CellType.VOID) return false;
        if (getObjectAt(toX, toZ) != null) return false;
        float diff = Math.abs(currentLevel.getSurfaceY(toX, toZ) - currentLevel.getSurfaceY(fromX, fromZ));
        return diff <= GridLevel.CELL_HEIGHT + 0.01f;
    }

    /** Destino valido para colocar con E: cualquier celda del grid (incluida VOID = puente). */
    private boolean canPlaceAt(int x, int z) {
        if (x < 0 || z < 0 || x >= currentLevel.getWidth() || z >= currentLevel.getDepth())
            return false;
        return getObjectAt(x, z) == null;
    }

    /**
     * Interceptor de movimiento del jugador:
     *  - Objeto sobre celda solida -> intenta empujar con animacion smoothstep.
     *  - Objeto sobre celda VOID   -> puente; el jugador cruza sin interactuar.
     *  - Sin objeto                -> comprobacion normal del grid.
     */
    private boolean interceptMove(int fromX, int fromZ, int toX, int toZ, int dx, int dz) {
        MovableObject obj = getObjectAt(toX, toZ);

        if (obj != null) {
            if (obj.isAnimating()) return false; // esperar a que termine la animacion previa

            CellType objCell = currentLevel.getCell(toX, toZ);
            if (objCell == CellType.VOID) {
                // Objeto sobre VOID = puente: el jugador cruza encima
                return true;
            }

            // Intentar empujar: verificar destino del bloque Y acceso del jugador
            int bx = toX + dx, bz = toZ + dz;
            if (canPushTo(toX, toZ, bx, bz) && currentLevel.canMoveTo(fromX, fromZ, toX, toZ)) {
                // Actualizar posicion logica y lanzar animacion visual del bloque
                Vector3f animFrom = objectWorldPos(toX, toZ);
                Vector3f animTo   = objectWorldPos(bx, bz);
                obj.setGridPosition(bx, bz);
                obj.startAnimation(animFrom, animTo);
                return true;  // el jugador se mueve al lugar donde estaba el bloque
            }
            return false; // no se puede empujar; bloquear al jugador
        }

        return currentLevel.canMoveTo(fromX, fromZ, toX, toZ);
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
                updateHUD();
                break;
            }
        }
    }

    private void unlockGoal() {
        goalLocked = false;
        if (goalTileGeom != null) {
            Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
            mat.setColor("Color", GOAL_UNLOCKED_COLOR);
            goalTileGeom.setMaterial(mat);
        }
    }

    private void checkGoal(int x, int z) {
        if (!gameWon && !goalLocked
                && x == currentLevel.getGoalX() && z == currentLevel.getGoalZ()) {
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

        int stars  = calculateStars();
        int w      = getApplication().getCamera().getWidth();
        String starSymbols = "* * *".substring(0, stars * 2 - 1); // "* * *" / "* *" / "*"
        String filled = switch (stars) {
            case 3 -> "[ * * * ]";
            case 2 -> "[ *  *   ]";
            default -> "[ *      ]";
        };
        int mins = (int)(levelTime / 60);
        int secs = (int)(levelTime % 60);
        String statsStr = String.format("Tiempo: %d:%02d   Monedas: %d/%d",
                mins, secs, coinsCollected, coinsTotal);

        setCenteredText(victoryStarsText, filled, w);
        victoryStarsText.setColor(stars == 3
                ? new ColorRGBA(1f, 0.9f, 0f, 1f)
                : new ColorRGBA(0.8f, 0.8f, 0.8f, 1f));

        setCenteredText(victoryStatsText, statsStr, w);

        victoryText.setCullHint(Spatial.CullHint.Never);
        victoryStarsText.setCullHint(Spatial.CullHint.Never);
        victoryStatsText.setCullHint(Spatial.CullHint.Never);
        victorySubText.setCullHint(Spatial.CullHint.Never);
    }

    private void triggerCapture() {
        gameLost = true;
        movementControl.setEnabled(false);
        capturedText.setCullHint(Spatial.CullHint.Never);
        capturedSubText.setCullHint(Spatial.CullHint.Never);
    }

    public void restartLevel() {
        player.setGridPosition(currentLevel.getStartX(), currentLevel.getStartZ());
        playerGeom.setLocalTranslation(
                currentLevel.toPlayerPos(player.getGridX(), player.getGridZ()));

        for (int i = 0; i < collected.length; i++) {
            collected[i] = false;
            collectibleGeoms.get(i).setCullHint(Spatial.CullHint.Never);
        }
        keysCollected = 0; coinsCollected = 0;
        levelTime = 0f;

        // Re-bloquear la meta si habia llaves
        if (keysTotal > 0 && goalTileGeom != null) {
            goalLocked = true;
            Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
            mat.setColor("Color", GOAL_LOCKED_COLOR);
            goalTileGeom.setMaterial(mat);
        }

        for (Enemy enemy : enemies) enemy.reset();
        updateVisionMarkers();

        carriedObject = null;
        for (MovableObject obj : movableObjects) {
            obj.reset();
            if (obj.getGeometry() != null) {
                obj.getGeometry().setLocalTranslation(objectWorldPos(obj.getGridX(), obj.getGridZ()));
                obj.getGeometry().setCullHint(Spatial.CullHint.Never);
            }
        }
        updateCarryHUD();

        gameWon  = false;
        gameLost = false;
        movementControl.setEnabled(true);
        victoryText.setCullHint(Spatial.CullHint.Always);
        victoryStarsText.setCullHint(Spatial.CullHint.Always);
        victoryStatsText.setCullHint(Spatial.CullHint.Always);
        victorySubText.setCullHint(Spatial.CullHint.Always);
        capturedText.setCullHint(Spatial.CullHint.Always);
        capturedSubText.setCullHint(Spatial.CullHint.Always);
        updateHUD();
    }

    // ── HUD ───────────────────────────────────────────────────────────────────

    /** Actualiza la traduccion X para mantener un BitmapText centrado tras cambiar su texto. */
    private void setCenteredText(BitmapText bt, String text, int screenW) {
        bt.setText(text);
        float x = (screenW - bt.getLineWidth()) / 2f;
        bt.setLocalTranslation(x, bt.getLocalTranslation().y, 0);
    }

    private void setupHUD(Application app) {
        BitmapFont font = app.getAssetManager().loadFont("Interface/Fonts/Default.fnt");
        int w = app.getCamera().getWidth();
        int h = app.getCamera().getHeight();

        // ── Llaves y monedas (esquina sup-izq) ───
        hudText = new BitmapText(font, false);
        hudText.setSize(font.getCharSet().getRenderedSize() * 1.3f);
        hudText.setColor(ColorRGBA.White);
        hudText.setLocalTranslation(15, h - 15, 0);
        guiNode.attachChild(hudText);

        // ── Timer (esquina sup-der) ───
        timerText = new BitmapText(font, false);
        timerText.setSize(font.getCharSet().getRenderedSize() * 1.3f);
        timerText.setColor(ColorRGBA.White);
        timerText.setText("0:00");
        timerText.setLocalTranslation(w - 80, h - 15, 0);
        guiNode.attachChild(timerText);

        // ── Nombre del nivel ───
        levelNameText = new BitmapText(font, false);
        levelNameText.setSize(font.getCharSet().getRenderedSize() * 1.0f);
        levelNameText.setColor(new ColorRGBA(0.7f, 0.7f, 0.9f, 1f));
        levelNameText.setText("Nivel " + (levelIndex + 1) + ": " + currentLevel.getName());
        levelNameText.setLocalTranslation(15, h - 40, 0);
        guiNode.attachChild(levelNameText);

        // ── Estado de objeto cargado (muestra hint de interaccion) ───
        carryHudText = new BitmapText(font, false);
        carryHudText.setSize(font.getCharSet().getRenderedSize() * 1.0f);
        carryHudText.setColor(new ColorRGBA(0.7f, 0.4f, 1.0f, 1f));
        carryHudText.setText("");
        carryHudText.setLocalTranslation(15, h - 65, 0);
        guiNode.attachChild(carryHudText);

        // ── Victoria ──
        boolean hasNext = (levelIndex + 1) < GridLevel.LEVEL_COUNT;
        String nextPrompt = hasNext
                ? "[ENTER] Siguiente nivel   [R] Reiniciar"
                : "[ENTER] Menu Principal   [R] Reiniciar";
        victoryText      = makeCenteredText(font, "SIMULACION SUPERADA",
                new ColorRGBA(0.95f, 0.85f, 0.1f, 1f), 2.5f, w, h / 2f + 70f);
        victoryStarsText = makeCenteredText(font, "[ * * * ]",
                new ColorRGBA(1f, 0.9f, 0f, 1f), 2.0f, w, h / 2f + 20f);
        victoryStatsText = makeCenteredText(font, "",
                ColorRGBA.White, 1.1f, w, h / 2f - 20f);
        victorySubText   = makeCenteredText(font, nextPrompt,
                ColorRGBA.White, 1.1f, w, h / 2f - 55f);
        victoryText.setCullHint(Spatial.CullHint.Always);
        victoryStarsText.setCullHint(Spatial.CullHint.Always);
        victoryStatsText.setCullHint(Spatial.CullHint.Always);
        victorySubText.setCullHint(Spatial.CullHint.Always);

        // ── Capturado ──
        capturedText = makeCenteredText(font, "CAPTURADO",
                new ColorRGBA(0.9f, 0.1f, 0.1f, 1f), 2.5f, w, h / 2f + 40f);
        capturedSubText = makeCenteredText(font, "[R] Reiniciar nivel",
                ColorRGBA.White, 1.3f, w, h / 2f - 10f);
        capturedText.setCullHint(Spatial.CullHint.Always);
        capturedSubText.setCullHint(Spatial.CullHint.Always);

        guiNode.attachChild(victoryText);
        guiNode.attachChild(victoryStarsText);
        guiNode.attachChild(victoryStatsText);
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
        String keyStr  = goalLocked
                ? "Llaves: " + keysCollected + "/" + keysTotal + "  "
                : "Llaves: OK  ";
        String coinStr = "Monedas: " + coinsCollected + "/" + coinsTotal;
        hudText.setText(keyStr + coinStr);
    }

    private void updateCarryHUD() {
        if (carryHudText == null) return;
        carryHudText.setText(carriedObject != null ? "[E] Colocar cubo" : "");
    }

    private void updateTimerHUD() {
        int mins = (int)(levelTime / 60);
        int secs = (int)(levelTime % 60);
        timerText.setText(String.format("%d:%02d", mins, secs));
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
        app.getInputManager().addMapping("Interact",
                new KeyTrigger(KeyInput.KEY_E));

        app.getInputManager().addListener(movementControl,
                "MoveNorth", "MoveSouth", "MoveWest", "MoveEast");
        app.getInputManager().addListener(this, "Restart", "Pause", "NextLevel", "Interact");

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
            case "Interact" -> {
                if (gameWon || gameLost || !movementControl.isEnabled()) return;
                if (getStateManager().getState(PauseState.class) != null) return;
                handleInteract();
            }
        }
    }

    private void handleInteract() {
        int dx = movementControl.getLastDX();
        int dz = movementControl.getLastDZ();
        int px = player.getGridX(), pz = player.getGridZ();
        int tx = px + dx, tz = pz + dz;

        if (carriedObject != null) {
            // ── Colocar: animar desde posicion actual hasta el suelo del destino ──
            if (canPlaceAt(tx, tz)) {
                Vector3f from = (carriedObject.getGeometry() != null)
                        ? carriedObject.getGeometry().getLocalTranslation().clone()
                        : objectWorldPos(tx, tz);
                Vector3f to   = objectWorldPos(tx, tz);
                carriedObject.setGridPosition(tx, tz);
                carriedObject.setCarried(false);
                carriedObject.startAnimation(from, to);
                carriedObject = null;
                updateCarryHUD();
            }
        } else {
            // ── Levantar: animar desde suelo hasta encima del jugador ──
            MovableObject adj = getObjectAt(tx, tz);
            if (adj != null && !adj.isAnimating()) {
                Vector3f from = (adj.getGeometry() != null)
                        ? adj.getGeometry().getLocalTranslation().clone()
                        : objectWorldPos(tx, tz);
                Vector3f to   = playerGeom.getLocalTranslation().add(0f, OBJ_CARRY_Y, 0f);
                carriedObject = adj;
                adj.setCarried(true);
                adj.startAnimation(from, to);
                updateCarryHUD();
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

        // Avanzar animaciones de todos los objetos movibles (empuje, levantamiento, colocacion)
        for (MovableObject obj : movableObjects) {
            obj.tickAnimation(tpf);
        }

        // Objeto cargado sigue al jugador (smoothstep incluido) una vez terminada la animacion de levante
        if (carriedObject != null && !carriedObject.isAnimating()
                && carriedObject.getGeometry() != null) {
            Vector3f pp = playerGeom.getLocalTranslation();
            carriedObject.getGeometry().setLocalTranslation(pp.x, pp.y + OBJ_CARRY_Y, pp.z);
        }

        // Timer del nivel + enemigos — se congela si hay pausa o el juego termino
        if (gameWon || gameLost || getStateManager().getState(PauseState.class) != null) return;

        levelTime += tpf;
        updateTimerHUD();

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
        if (app.getInputManager().hasMapping("Interact"))
            app.getInputManager().deleteMapping("Interact");

        if (hudText         != null) guiNode.detachChild(hudText);
        if (timerText       != null) guiNode.detachChild(timerText);
        if (levelNameText   != null) guiNode.detachChild(levelNameText);
        if (victoryText     != null) guiNode.detachChild(victoryText);
        if (victoryStarsText!= null) guiNode.detachChild(victoryStarsText);
        if (victoryStatsText!= null) guiNode.detachChild(victoryStatsText);
        if (victorySubText  != null) guiNode.detachChild(victorySubText);
        if (capturedText    != null) guiNode.detachChild(capturedText);
        if (capturedSubText != null) guiNode.detachChild(capturedSubText);
        if (carryHudText    != null) guiNode.detachChild(carryHudText);
    }
}
