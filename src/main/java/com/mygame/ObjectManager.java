package com.mygame;

import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import java.util.ArrayList;
import java.util.List;

/**
 * Gestiona los objetos movibles del nivel: construccion, empuje, levantamiento,
 * animacion y reset. Se comunica con GameState via callbacks minimos.
 */
public class ObjectManager {

    private final GridLevel  level;
    private final Node       levelNode;
    private final AssetManager assetManager;

    private final List<MovableObject> objects = new ArrayList<>();
    private MovableObject carried = null;

    public ObjectManager(GridLevel level, Node levelNode, AssetManager assetManager) {
        this.level        = level;
        this.levelNode    = levelNode;
        this.assetManager = assetManager;
    }

    // ── Construccion ──────────────────────────────────────────────────────────

    public void build() {
        for (GridLevel.ObjectDef def : level.getObjects()) {
            MovableObject obj  = new MovableObject(def.x, def.z);
            Geometry      geom = Shapes.box(assetManager, "Obj_" + objects.size(),
                    GridLevel.OBJ_HALF, GridLevel.OBJ_HALF_Y, GridLevel.OBJ_HALF,
                    new ColorRGBA(0.70f, 0.48f, 0.18f, 1f));
            geom.setLocalTranslation(worldPos(def.x, def.z));
            obj.setGeometry(geom);
            objects.add(obj);
            levelNode.attachChild(geom);
        }
    }

    // ── Consultas publicas ────────────────────────────────────────────────────

    public boolean isCarrying()              { return carried != null; }
    public boolean isCellBlocked(int x, int z) { return getAt(x, z) != null; }

    // ── Logica de movimiento del jugador ──────────────────────────────────────

    /**
     * Interceptor de GridMovementControl: decide si el jugador puede moverse a (toX,toZ).
     * Gestiona empuje de bloques y cruce de puentes (objeto sobre VOID).
     */
    public boolean interceptMove(int fromX, int fromZ, int toX, int toZ, int dx, int dz) {
        MovableObject obj = getAt(toX, toZ);
        if (obj == null) return level.canMoveTo(fromX, fromZ, toX, toZ);
        if (obj.isAnimating()) return false;

        if (level.getCell(toX, toZ) == CellType.VOID) return true; // puente

        int bx = toX + dx, bz = toZ + dz;
        if (canPushTo(toX, toZ, bx, bz) && level.canMoveTo(fromX, fromZ, toX, toZ)) {
            obj.setGridPosition(bx, bz);
            obj.startAnimation(worldPos(toX, toZ), worldPos(bx, bz));
            return true;
        }
        return false;
    }

    /**
     * Accion E del jugador: levantar o colocar el objeto en (px+dx, pz+dz).
     * @param playerTranslation posicion world actual del playerGeom (para la altura al cargar)
     */
    public void handleInteract(int dx, int dz, int px, int pz, Vector3f playerTranslation) {
        int tx = px + dx, tz = pz + dz;
        if (carried != null) {
            if (canPlaceAt(tx, tz)) {
                Vector3f from = carried.getGeometry() != null
                        ? carried.getGeometry().getLocalTranslation().clone()
                        : worldPos(tx, tz);
                carried.setGridPosition(tx, tz);
                carried.setCarried(false);
                carried.startAnimation(from, worldPos(tx, tz));
                carried = null;
            }
        } else {
            MovableObject adj = getAt(tx, tz);
            if (adj != null && !adj.isAnimating()) {
                Vector3f from = adj.getGeometry() != null
                        ? adj.getGeometry().getLocalTranslation().clone()
                        : worldPos(tx, tz);
                Vector3f to = playerTranslation.add(0f, GridLevel.OBJ_CARRY_Y, 0f);
                carried = adj;
                adj.setCarried(true);
                adj.startAnimation(from, to);
            }
        }
    }

    // ── Tick de animacion ─────────────────────────────────────────────────────

    /**
     * Llamado cada frame: avanza animaciones de objetos y mantiene el objeto
     * cargado sobre la cabeza del jugador.
     */
    public void tick(float tpf, Vector3f playerTranslation) {
        for (MovableObject obj : objects) obj.tickAnimation(tpf);

        if (carried != null && !carried.isAnimating() && carried.getGeometry() != null) {
            carried.getGeometry().setLocalTranslation(
                    playerTranslation.x,
                    playerTranslation.y + GridLevel.OBJ_CARRY_Y,
                    playerTranslation.z);
        }
    }

    // ── Reset ─────────────────────────────────────────────────────────────────

    public void reset() {
        carried = null;
        for (MovableObject obj : objects) {
            obj.reset();
            if (obj.getGeometry() != null) {
                obj.getGeometry().setLocalTranslation(worldPos(obj.getGridX(), obj.getGridZ()));
                obj.getGeometry().setCullHint(com.jme3.scene.Spatial.CullHint.Never);
            }
        }
    }

    // ── Privados ──────────────────────────────────────────────────────────────

    Vector3f worldPos(int x, int z) {
        float centerY = (level.getCell(x, z) == CellType.VOID)
                ? (GridLevel.TILE_H - GridLevel.VISUAL_DEPTH) / 2f
                : level.getSurfaceY(x, z) + GridLevel.TILE_H + GridLevel.OBJ_HALF_Y;
        return new Vector3f(x * GridLevel.CELL_SIZE, centerY, z * GridLevel.CELL_SIZE);
    }

    private MovableObject getAt(int x, int z) {
        for (MovableObject obj : objects)
            if (!obj.isCarried() && obj.getGridX() == x && obj.getGridZ() == z) return obj;
        return null;
    }

    private boolean canPushTo(int fromX, int fromZ, int toX, int toZ) {
        if (toX < 0 || toZ < 0 || toX >= level.getWidth() || toZ >= level.getDepth()) return false;
        CellType dest = level.getCell(toX, toZ);
        if (dest == CellType.GOAL) return false;
        if (getAt(toX, toZ) != null) return false;
        if (dest != CellType.VOID) {
            float diff = Math.abs(level.getSurfaceY(toX, toZ) - level.getSurfaceY(fromX, fromZ));
            if (diff > GridLevel.CELL_HEIGHT + 0.01f) return false;
        }
        return true;
    }

    private boolean canPlaceAt(int x, int z) {
        if (x < 0 || z < 0 || x >= level.getWidth() || z >= level.getDepth()) return false;
        return getAt(x, z) == null;
    }
}
