package com.mygame;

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
    private final GridLevel level;

    // ── IA: modo y timer de caza ──────────────────────────────────────────────
    private enum Mode { PATROL, CHASE }
    private Mode mode = Mode.PATROL;

    /** Ticks que el enemigo sigue buscando al jugador después de perderlo de vista. */
    private static final int HUNT_TICKS = 3;
    private int huntTicksLeft = 0;
    private int lastKnownPlayerX, lastKnownPlayerZ;

    // ── Geometría ─────────────────────────────────────────────────────────────
    private Geometry geometry;

    // ── Timer de movimiento independiente ────────────────────────────────────
    private float moveInterval;
    private float moveTimer = 0f;

    public Enemy(int startX, int startZ,
                 int initFacingDX, int initFacingDZ,
                 int visionRange, int[][] patrolPath,
                 GridLevel level) {
        this.initX        = startX;
        this.initZ        = startZ;
        this.initFacingDX = initFacingDX;
        this.initFacingDZ = initFacingDZ;
        this.gridX        = startX;
        this.gridZ        = startZ;
        this.facingDX     = initFacingDX;
        this.facingDZ     = initFacingDZ;
        this.visionRange  = visionRange;
        this.patrolPath   = patrolPath;
        this.patrolIndex  = 0;
        this.level        = level;
        this.moveInterval = 1.8f;
    }

    // ── Accesores ─────────────────────────────────────────────────────────────
    public void     setGeometry(Geometry g)        { this.geometry     = g;       }
    public Geometry getGeometry()                  { return geometry;             }
    public int      getGridX()                     { return gridX;                }
    public int      getGridZ()                     { return gridZ;                }
    public int      getFacingDX()                  { return facingDX;             }
    public int      getFacingDZ()                  { return facingDZ;             }
    public int      getVisionRange()               { return visionRange;          }
    public void     setMoveInterval(float seconds) { this.moveInterval = seconds; }
    public float    getMoveInterval()              { return moveInterval;         }

    // ── Timer independiente ───────────────────────────────────────────────────

    /**
     * Llamado cada frame. Acumula tiempo y ejecuta un paso cuando toca.
     * @return true si el enemigo se movió en este frame
     */
    public boolean tickUpdate(float tpf, int playerX, int playerZ) {
        moveTimer += tpf;
        if (moveTimer >= moveInterval) {
            moveTimer -= moveInterval;
            takeTurn(playerX, playerZ);
            return true;
        }
        return false;
    }

    // ── Lógica de decisión y movimiento ───────────────────────────────────────

    private void takeTurn(int playerX, int playerZ) {
        boolean sees = canSeePlayer(playerX, playerZ);

        if (sees) {
            mode             = Mode.CHASE;
            huntTicksLeft    = HUNT_TICKS;
            lastKnownPlayerX = playerX;
            lastKnownPlayerZ = playerZ;
        } else if (mode == Mode.CHASE) {
            huntTicksLeft--;
            if (huntTicksLeft <= 0) mode = Mode.PATROL;
        }

        int targetX, targetZ;

        if (mode == Mode.CHASE) {
            // Perseguir última posición conocida del jugador
            targetX = lastKnownPlayerX;
            targetZ = lastKnownPlayerZ;
        } else {
            // Patrulla: avanzar al siguiente waypoint
            if (patrolPath == null || patrolPath.length == 0) return;
            targetX = patrolPath[patrolIndex][0];
            targetZ = patrolPath[patrolIndex][1];
            if (gridX == targetX && gridZ == targetZ) {
                patrolIndex = (patrolIndex + 1) % patrolPath.length;
                targetX = patrolPath[patrolIndex][0];
                targetZ = patrolPath[patrolIndex][1];
            }
        }

        // A*: calcular camino completo, dar un solo paso
        List<int[]> path = Pathfinder.findPath(level, gridX, gridZ, targetX, targetZ);
        if (path.isEmpty()) return;

        int nextX = path.get(0)[0];
        int nextZ = path.get(0)[1];

        facingDX = Integer.compare(nextX, gridX);
        facingDZ = Integer.compare(nextZ, gridZ);
        gridX    = nextX;
        gridZ    = nextZ;

        if (geometry != null) {
            geometry.setLocalTranslation(level.toPlayerPos(gridX, gridZ));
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
        moveTimer     = 0f;
        if (geometry != null) {
            geometry.setLocalTranslation(level.toPlayerPos(gridX, gridZ));
        }
    }
}
