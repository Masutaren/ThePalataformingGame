package com.mygame;

import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import java.util.ArrayList;
import java.util.List;

/**
 * Enemigo con IA basada en A* sobre el grid.
 *
 * Modos:
 *  PATROL — recorre waypoints usando A* (navega obstáculos libremente)
 *  CHASE  — persigue al jugador con A* mientras lo detecta; vuelve a
 *            PATROL tras HUNT_TICKS ticks sin visión (comportamiento "cazador")
 *
 * Visión: cono frontal bloqueado por plataformas elevadas y por VOID.
 * Detección de contacto: captura inmediata si comparte celda con el jugador.
 */
public class Enemy {

    // ── Estado persistente (para reset) ──────────────────────────────────────
    private final int initX, initZ;
    private final int initFacingDX, initFacingDZ;

    // ── Posición y orientación actuales ──────────────────────────────────────
    private int gridX, gridZ;
    private int facingDX, facingDZ;

    // ── Parámetros de visión y patrulla ──────────────────────────────────────
    private final int      visionRange;
    private final int[][]  patrolPath;
    private int            patrolIndex;
    private int            patrolDir = 1;   // +1 avanza, -1 retrocede entre waypoints
    private final GridLevel level;

    // ── Bloqueador de celdas (objetos movibles) ───────────────────────────────
    /** Devuelve true si la celda (x,z) esta ocupada por un objeto movible. */
    public interface CellBlocker { boolean isBlocked(int x, int z); }
    private CellBlocker cellBlocker;

    // ── IA: modo y timer de caza ──────────────────────────────────────────────
    public enum Mode { PATROL, CHASE }
    private Mode mode = Mode.PATROL;

    /** Ticks que el enemigo sigue buscando al jugador después de perderlo de vista. */
    private static final int HUNT_TICKS = 6;
    private int huntTicksLeft = 0;
    private int lastKnownPlayerX, lastKnownPlayerZ;

    // ── Geometría ─────────────────────────────────────────────────────────────
    private Geometry geometry;

    // ── Timer de movimiento independiente ────────────────────────────────────
    private final float patrolInterval;  // segundos por paso en patrulla (lento)
    private final float chaseInterval;   // segundos por paso en persecucion (rapido)
    private float moveTimer = 0f;

    // ── Animacion visual suavizada (smoothstep) ───────────────────────────────
    private static final float ANIM_DURATION = 0.22f;
    private final Vector3f animStart  = new Vector3f();
    private final Vector3f animTarget = new Vector3f();
    private final Vector3f animTemp   = new Vector3f();
    private float   animTimer   = 0f;
    private boolean isAnimating = false;

    public Enemy(int startX, int startZ,
                 int initFacingDX, int initFacingDZ,
                 int visionRange, int[][] patrolPath,
                 GridLevel level,
                 float patrolInterval, float chaseInterval) {
        this.initX          = startX;
        this.initZ          = startZ;
        this.initFacingDX   = initFacingDX;
        this.initFacingDZ   = initFacingDZ;
        this.gridX          = startX;
        this.gridZ          = startZ;
        this.facingDX       = initFacingDX;
        this.facingDZ       = initFacingDZ;
        this.visionRange    = visionRange;
        this.patrolPath     = patrolPath;
        this.patrolIndex    = 0;
        this.level          = level;
        this.patrolInterval = patrolInterval;
        this.chaseInterval  = chaseInterval;
    }

    // ── Accesores ─────────────────────────────────────────────────────────────
    public void     setGeometry(Geometry g) { this.geometry  = g;       }
    public Geometry getGeometry()          { return geometry;          }
    public int      getGridX()             { return gridX;             }
    public int      getGridZ()             { return gridZ;             }
    public int      getFacingDX()          { return facingDX;          }
    public int      getFacingDZ()          { return facingDZ;          }
    public int      getVisionRange()       { return visionRange;       }
    public Mode     getMode()              { return mode;              }
    public boolean  isAnimating()          { return isAnimating;       }
    public void     setCellBlocker(CellBlocker cb) { this.cellBlocker = cb; }

    // ── Timer independiente ───────────────────────────────────────────────────

    /**
     * Llamado cada frame. Acumula tiempo y ejecuta un paso cuando toca.
     * @return true si el enemigo se movió en este frame
     */
    public boolean tickUpdate(float tpf, int playerX, int playerZ) {
        // Avanzar animacion visual con smoothstep
        if (isAnimating) {
            animTimer += tpf;
            float t      = Math.min(animTimer / ANIM_DURATION, 1f);
            float smooth = t * t * (3f - 2f * t);
            animTemp.set(animStart);
            animTemp.interpolateLocal(animTarget, smooth);
            if (geometry != null) geometry.setLocalTranslation(animTemp);
            if (t >= 1f) isAnimating = false;
        }

        // Timer de turno: usa el intervalo del modo actual
        float interval = (mode == Mode.CHASE) ? chaseInterval : patrolInterval;
        moveTimer += tpf;
        if (moveTimer >= interval) {
            moveTimer -= interval;
            takeTurn(playerX, playerZ);
            return true;
        }
        return false;
    }

    // ── Lógica de decisión y movimiento ───────────────────────────────────────

    private void takeTurn(int playerX, int playerZ) {
        boolean sees = canSeePlayer(playerX, playerZ);
        // Deteccion por proximidad: solo celda adyacente (distancia Manhattan = 1)
        int dist = Math.abs(gridX - playerX) + Math.abs(gridZ - playerZ);
        boolean adjacent = dist <= 1;

        if (sees || adjacent) {
            // Detectado por visión o por proximidad: iniciar/mantener persecución
            mode             = Mode.CHASE;
            huntTicksLeft    = HUNT_TICKS;
            lastKnownPlayerX = playerX;
            lastKnownPlayerZ = playerZ;
        } else if (mode == Mode.CHASE) {
            // Sin visión ni proximidad: seguir persiguiendo posición real N ticks más
            lastKnownPlayerX = playerX;
            lastKnownPlayerZ = playerZ;
            huntTicksLeft--;
            if (huntTicksLeft <= 0) mode = Mode.PATROL;
        }

        int targetX, targetZ;

        if (mode == Mode.CHASE) {
            // Perseguir posición actual del jugador (no solo la última vista)
            targetX = lastKnownPlayerX;
            targetZ = lastKnownPlayerZ;
        } else {
            // Patrulla: avanzar al siguiente waypoint en la direccion actual
            if (patrolPath == null || patrolPath.length == 0) return;
            targetX = patrolPath[patrolIndex][0];
            targetZ = patrolPath[patrolIndex][1];
            if (gridX == targetX && gridZ == targetZ) {
                patrolIndex = Math.floorMod(patrolIndex + patrolDir, patrolPath.length);
                targetX = patrolPath[patrolIndex][0];
                targetZ = patrolPath[patrolIndex][1];
            }
        }

        // A*: calcular camino completo, dar un solo paso
        List<int[]> path = Pathfinder.findPath(level, gridX, gridZ, targetX, targetZ);

        // Si no hay camino o el primer paso esta bloqueado por un objeto movible:
        // revertir direccion Y avanzar al waypoint anterior para que el proximo
        // turno ya tenga un destino alcanzable en lugar de reintentar el bloqueado.
        if (path.isEmpty() || (cellBlocker != null && cellBlocker.isBlocked(path.get(0)[0], path.get(0)[1]))) {
            patrolDir     = -patrolDir;
            patrolIndex   = Math.floorMod(patrolIndex + patrolDir, patrolPath != null ? patrolPath.length : 1);
            mode          = Mode.PATROL;
            huntTicksLeft = 0;
            return;
        }

        int nextX = path.get(0)[0];
        int nextZ = path.get(0)[1];

        facingDX = Integer.compare(nextX, gridX);
        facingDZ = Integer.compare(nextZ, gridZ);
        gridX    = nextX;
        gridZ    = nextZ;

        // Iniciar animacion suavizada hacia la nueva posicion
        if (geometry != null) {
            animStart.set(geometry.getLocalTranslation());
            animTarget.set(level.toPlayerPos(gridX, gridZ));
            animTimer   = 0f;
            isAnimating = true;
        }
    }

    // ── Visión ────────────────────────────────────────────────────────────────

    /**
     * Cono frontal bloqueado por VOID y por plataformas más altas que el enemigo.
     * Un enemigo en FLOOR no puede ver a través de una celda RAISED (actúa como muro).
     * Un enemigo en RAISED sí puede ver celdas a su mismo nivel o más bajas.
     * Además, solo detecta al jugador si está a la misma altura de suelo.
     */
    public boolean canSeePlayer(int playerX, int playerZ) {
        float enemyFloor  = level.getSurfaceY(gridX, gridZ);
        float playerFloor = level.getSurfaceY(playerX, playerZ);

        // El enemigo solo detecta al jugador en su mismo nivel de suelo
        if (Math.abs(enemyFloor - playerFloor) > GridLevel.CELL_HEIGHT * 0.5f) return false;

        for (int i = 1; i <= visionRange; i++) {
            int checkX = gridX + facingDX * i;
            int checkZ = gridZ + facingDZ * i;

            if (level.getCell(checkX, checkZ) == CellType.VOID) break;

            // Una celda más alta que el enemigo bloquea la línea de visión
            float cellFloor = level.getSurfaceY(checkX, checkZ);
            if (cellFloor > enemyFloor + 0.01f) break;

            if (checkX == playerX && checkZ == playerZ) return true;
        }
        return false;
    }

    /**
     * Celdas actualmente visibles (para los marcadores rojos del HUD).
     * Mismas reglas de bloqueo que canSeePlayer.
     */
    public List<int[]> getVisionCells() {
        float enemyFloor = level.getSurfaceY(gridX, gridZ);
        List<int[]> cells = new ArrayList<>();

        for (int i = 1; i <= visionRange; i++) {
            int checkX = gridX + facingDX * i;
            int checkZ = gridZ + facingDZ * i;

            if (level.getCell(checkX, checkZ) == CellType.VOID) break;

            float cellFloor = level.getSurfaceY(checkX, checkZ);
            if (cellFloor > enemyFloor + 0.01f) break;

            cells.add(new int[]{checkX, checkZ});
        }
        return cells;
    }

    // ── Reset ─────────────────────────────────────────────────────────────────

    public void reset() {
        gridX         = initX;
        gridZ         = initZ;
        facingDX      = initFacingDX;
        facingDZ      = initFacingDZ;
        patrolIndex   = 0;
        mode          = Mode.PATROL;
        huntTicksLeft = 0;
        patrolDir     = 1;
        moveTimer     = 0f;
        isAnimating   = false;
        animTimer     = 0f;
        if (geometry != null) {
            geometry.setLocalTranslation(level.toPlayerPos(gridX, gridZ));
        }
    }
}
