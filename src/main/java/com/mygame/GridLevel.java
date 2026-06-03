package com.mygame;

import com.jme3.math.Vector3f;
import java.util.List;

/**
 * Representa un nivel completo: grid 2D de CellType más las entidades
 * (inicio, meta, colectables y enemigos).
 *
 * Coordenadas: grid[z][x].  Z = profundidad, X = derecha.
 * Caracteres de mapa: F=FLOOR  R=RAISED  G=GOAL  cualquier otro=VOID.
 */
public class GridLevel {

    // ── Constantes de escala ──────────────────────────────────────────────────
    public static final float CELL_SIZE   = 2f;
    public static final float CELL_HEIGHT = 1f;
    public static final float TILE_H      = 0.2f;
    public static final float PLAYER_HALF = 0.5f;

    // Dimensiones de los bloques movibles y del suelo
    public static final float OBJ_HALF     = CELL_SIZE / 2f - 0.06f;          // 0.94f
    public static final float VISUAL_DEPTH = 2f * OBJ_HALF - TILE_H;          // 1.68f
    public static final float OBJ_HALF_Y   = OBJ_HALF;                        // 0.94f
    public static final float OBJ_CARRY_Y  = PLAYER_HALF + OBJ_HALF_Y + 0.2f;// 1.64f

    public static final int LEVEL_COUNT = 6;

    // ── Definición de colectable ──────────────────────────────────────────────
    public static class CollectibleDef {
        public final int x, z;
        public final CollectibleType type;

        public CollectibleDef(int x, int z, CollectibleType type) {
            this.x    = x;
            this.z    = z;
            this.type = type;
        }
    }

    // ── Definición de objeto movible ─────────────────────────────────────────
    // Todos los objetos son empujables Y levantables; no hay distincion de tipo.
    public static class ObjectDef {
        public final int x, z;

        public ObjectDef(int x, int z) {
            this.x = x;
            this.z = z;
        }
    }

    // ── Definición de enemigo ─────────────────────────────────────────────────
    public static class EnemyDef {
        public final int   startX, startZ;
        public final int   facingDX, facingDZ;
        public final int   visionRange;
        public final int[][] patrolPath;
        public final float patrolInterval;  // seg/paso en patrulla
        public final float chaseInterval;   // seg/paso en persecucion

        public EnemyDef(int startX, int startZ,
                        int facingDX, int facingDZ,
                        int visionRange, int[][] patrolPath,
                        float patrolInterval, float chaseInterval) {
            this.startX         = startX;
            this.startZ         = startZ;
            this.facingDX       = facingDX;
            this.facingDZ       = facingDZ;
            this.visionRange    = visionRange;
            this.patrolPath     = patrolPath;
            this.patrolInterval = patrolInterval;
            this.chaseInterval  = chaseInterval;
        }
    }

    // ── Campos ────────────────────────────────────────────────────────────────
    private final String               name;
    private final CellType[][]         grid;
    private final int                  startX, startZ;
    private final int                  goalX,  goalZ;
    private final List<CollectibleDef> collectibles;
    private final List<EnemyDef>       enemies;
    private final List<ObjectDef>      objects;
    /** Tiempo limite en segundos para 3 estrellas (oro). */
    private final float goldTime;
    /** Tiempo limite en segundos para 2 estrellas (plata). */
    private final float silverTime;

    public GridLevel(String name, CellType[][] grid,
                     int startX, int startZ,
                     int goalX,  int goalZ,
                     List<CollectibleDef> collectibles,
                     List<EnemyDef> enemies,
                     List<ObjectDef> objects,
                     float goldTime, float silverTime) {
        this.name         = name;
        this.grid         = grid;
        this.startX       = startX;
        this.startZ       = startZ;
        this.goalX        = goalX;
        this.goalZ        = goalZ;
        this.collectibles = collectibles;
        this.enemies      = enemies;
        this.objects      = objects;
        this.goldTime     = goldTime;
        this.silverTime   = silverTime;
    }

    // ── Accesores ─────────────────────────────────────────────────────────────
    public String                getName()         { return name;           }
    public int                   getWidth()        { return grid[0].length; }
    public int                   getDepth()        { return grid.length;    }
    public int                   getStartX()       { return startX;         }
    public int                   getStartZ()       { return startZ;         }
    public int                   getGoalX()        { return goalX;          }
    public int                   getGoalZ()        { return goalZ;          }
    public List<CollectibleDef>  getCollectibles() { return collectibles;   }
    public List<EnemyDef>        getEnemies()      { return enemies;        }
    public List<ObjectDef>       getObjects()      { return objects;        }
    public float                 getGoldTime()     { return goldTime;       }
    public float                 getSilverTime()   { return silverTime;     }

    public CellType getCell(int x, int z) {
        if (x < 0 || z < 0 || x >= getWidth() || z >= getDepth()) return CellType.VOID;
        return grid[z][x];
    }

    public float getSurfaceY(int x, int z) {
        return getCell(x, z) == CellType.RAISED ? CELL_HEIGHT : 0f;
    }

    public Vector3f toPlayerPos(int x, int z) {
        return new Vector3f(
                x * CELL_SIZE,
                getSurfaceY(x, z) + TILE_H + PLAYER_HALF,
                z * CELL_SIZE);
    }

    public Vector3f toCollectiblePos(int x, int z) {
        return new Vector3f(
                x * CELL_SIZE,
                getSurfaceY(x, z) + TILE_H + PLAYER_HALF + 0.1f,
                z * CELL_SIZE);
    }

    public boolean canMoveTo(int fromX, int fromZ, int toX, int toZ) {
        CellType dest = getCell(toX, toZ);
        if (dest == CellType.VOID) return false;
        float diff = Math.abs(getSurfaceY(toX, toZ) - getSurfaceY(fromX, fromZ));
        return diff <= CELL_HEIGHT + 0.01f;
    }

    // ── Dispatcher público ────────────────────────────────────────────────────

    public static GridLevel createLevel(int index) {
        return switch (index) {
            case 0  -> createLevel0();
            case 1  -> createLevel1();
            case 2  -> createLevel2();
            case 3  -> createLevel3();
            case 4  -> createLevel4();
            case 5  -> createLevel5();
            default -> throw new IllegalArgumentException("Nivel " + index + " no definido");
        };
    }

    // ── Constructor por mapa de caracteres ────────────────────────────────────

    private static GridLevel buildFromChars(
            String name, String[] rows,
            int startX, int startZ,
            int goalX,  int goalZ,
            List<CollectibleDef> collectibles,
            List<EnemyDef> enemies,
            List<ObjectDef> objects,
            float goldTime, float silverTime) {

        int depth = rows.length;
        int width = rows[0].length();
        CellType[][] grid = new CellType[depth][width];

        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                char ch = rows[z].charAt(x);
                grid[z][x] = switch (ch) {
                    case 'F' -> CellType.FLOOR;
                    case 'R' -> CellType.RAISED;
                    case 'G' -> CellType.GOAL;
                    default  -> CellType.VOID;
                };
            }
        }
        return new GridLevel(name, grid, startX, startZ, goalX, goalZ,
                             collectibles, enemies, objects, goldTime, silverTime);
    }

    // =========================================================================
    // NIVEL 0 — "Despegue"
    // Sin enemigos. Enseña movimiento y ascenso de plataformas.
    //
    // Ruta: (1,1) -> corredor der -> baja -> PUENTE ELEVADO <- sube
    //       → corredor inf → (7,8)=META
    //
    //  x: 0 1 2 3 4 5 6 7 8
    // z0: . . . . . . . . .
    // z1: . F F F F F . . .  (1,1)=inicio
    // z2: . . . . . F . . .
    // z3: . . . . . F . . .
    // z4: . . . R R R . . .  puente elevado (3-5, z4)
    // z5: . . . F . . . . .
    // z6: . . . F . . . . .
    // z7: . . . F F F F F .
    // z8: . . . . . . . G .  (7,8)=meta
    //
    // Colectables: (3,1) y (6,7)
    // =========================================================================
    // Nivel 0 modificado:
    //   z=7 ampliado a x=8 (estacionamiento del bloque empujable).
    //   PUSHABLE en (7,7): el jugador debe empujarlo ESTE a (8,7) para pasar a la META.
    private static GridLevel createLevel0() {
        return buildFromChars(
            "Despegue",
            new String[] {
                "VVVVVVVVV",   // z=0   ancho: 9
                "VFFFFFVVV",   // z=1
                "VVVVVFVVV",   // z=2
                "VVVVVFVVV",   // z=3
                "VVVRRRVVV",   // z=4   R en x=3,4,5
                "VVVFVVVVV",   // z=5
                "VVVFVVVVV",   // z=6
                "VVVFFFFFF",   // z=7   x=8 ahora es FLOOR (estacionamiento)
                "VVVVVVVGV",   // z=8
            },
            1, 1,
            7, 8,
            List.of(
                new CollectibleDef(3, 1, CollectibleType.KEY),
                new CollectibleDef(4, 1, CollectibleType.COIN),  // moneda: corredor inicio
                new CollectibleDef(3, 5, CollectibleType.COIN),  // moneda: bajada izq
                new CollectibleDef(6, 7, CollectibleType.COIN)   // moneda: antes del bloque
            ),
            List.of(),
            List.of(
                new ObjectDef(7, 7)   // bloque que obstruye la meta
            ),
            90f,   // oro: completar en menos de 90 s
            150f   // plata: completar en menos de 150 s
        );
    }

    // =========================================================================
    // NIVEL 1 — "El Corredor"
    // Un enemigo. Dos VOID separan el mapa en lado izquierdo y derecho.
    // El enemigo usa A* para rodear los obstáculos al perseguir al jugador.
    //
    //  x: 0 1 2 3 4 5 6 7 8 9
    // z0: . . . . . . . . . .
    // z1: . F F F . . F F F .  (1,1)=inicio | enemigo en (8,1)
    // z2: . F . . . . . . F .
    // z3: . F F F F . F F F .  VOID en (5,3) divide lados
    // z4: . . . . F . . F . .  nodos de conexión (4,4) y (7,4)
    // z5: . . . F F F F F . .  puente central
    // z6: . . . . . F . . . .
    // z7: . . . . . F . . . .
    // z8: . . . . . F . . . .
    // z9: . . . . . G . . . .  (5,9)=meta
    //
    // Ruta izq → der: (1,1)→(1,3)→(4,3)→(4,4)→(4,5)→(5,5)→…→(5,9)
    // Enemigo (8,1)↔(7,4): A* navega por el lado derecho
    // Lado izquierdo (x≤3) es zona segura; cruzar el puente requiere timing
    // Colectables: (3,3) y (6,5)
    // =========================================================================
    // Nivel 1 modificado:
    //   (3,3) cambiado a VOID: crea una brecha en el corredor izquierdo.
    //   LIFTABLE en (2,3): el jugador lo recoge caminando encima,
    //   luego lo coloca en (3,3) con E para crear un puente y cruzar.
    //   La LLAVE se mueve a (4,3), al otro lado de la brecha.
    private static GridLevel createLevel1() {
        return buildFromChars(
            "El Corredor",
            new String[] {
                "VVVVVVVVVV",   // z=0   ancho: 10
                "VFFFVVFFFV",   // z=1
                "VFVVVVVVFV",   // z=2
                "VFFVFVFFFV",   // z=3   (3,3)=VOID (brecha); (2,3)=F con LIFTABLE; (4,3)=F con KEY
                "VVVVFVVFVV",   // z=4
                "VVVFFFFFVV",   // z=5
                "VVVVVFVVVV",   // z=6
                "VVVVVFVVVV",   // z=7
                "VVVVVFVVVV",   // z=8
                "VVVVVGVVVV",   // z=9
            },
            1, 1,
            5, 9,
            List.of(
                new CollectibleDef(4, 3, CollectibleType.KEY),
                new CollectibleDef(2, 1, CollectibleType.COIN),  // moneda: zona segura izq
                new CollectibleDef(5, 7, CollectibleType.COIN),  // moneda: corredor bajada
                new CollectibleDef(6, 5, CollectibleType.COIN)   // moneda: puente central (riesgo)
            ),
            List.of(
                new EnemyDef(
                    8, 1,                           // inicio (lado derecho)
                    -1, 0,                          // mira al oeste
                    3,                              // vision 3 casillas
                    new int[][]{{8, 1}, {7, 4}},    // patrulla con A*
                    3.2f, 0.6f                      // patrulla lenta, chase rapido
                )
            ),
            List.of(
                new ObjectDef(2, 3)   // cubo para puentear la brecha
            ),
            120f,  // oro: < 2 min
            210f   // plata: < 3.5 min
        );
    }

    // =========================================================================
    // NIVEL 2 — "Doble Amenaza"
    // Dos enemigos, dos rutas. Enemigo 1 cubre el corredor superior;
    // enemigo 2 patrulla la rampa inferior (demuestra A* con plataforma elevada).
    //
    //  x:  0  1  2  3  4  5  6  7  8  9 10 11
    // z0:  .  .  .  .  .  .  .  .  .  .  .  .
    // z1:  .  F  F  F  F  F  F  F  F  F  F  .  (1,1)=inicio | enemigo1 (9,1)
    // z2:  .  F  .  .  .  F  .  .  .  .  F  .
    // z3:  .  F  .  R  .  F  .  R  .  .  F  .
    // z4:  .  F  .  R  F  F  F  R  .  .  F  .  interior accesible
    // z5:  .  F  F  F  F  F  F  F  F  F  F  .  corredor central completo
    // z6:  .  .  .  F  .  .  .  F  .  .  .  .  sólo (3,6) y (7,6)
    // z7:  .  .  .  F  F  R  F  F  .  .  .  .  rampa elevada (5,7)
    // z8:  .  .  .  .  F  R  F  .  .  .  .  .
    // z9:  .  .  .  .  .  G  .  .  .  .  .  .  (5,9)=meta
    //
    // Enemigo 1 (9,1)↔(2,1): cubre corredor superior.
    // Enemigo 2 (3,7)↔(7,7): patrulla rampa baja, A* sube por (5,7)R.
    //   → Visión de enemigo 2 bloqueada por plataforma elevada en (5,7).
    //
    // Ruta izq: (1,5)→(3,5)→(3,6)→(3,7)→(4,7)→(5,7)R→(5,8)R→(5,9)
    // Ruta der: (10,5)→(7,5)→(7,6)→(7,7)→(6,7)→(5,7)R→(5,8)R→(5,9)
    // Colectables: (5,1) y (5,5)
    // =========================================================================
    private static GridLevel createLevel2() {
        return buildFromChars(
            "Doble Amenaza",
            new String[] {
                "VVVVVVVVVVVV",   // z=0   ancho: 12
                "VFFFFFFFFFFV",   // z=1
                "VFVVVFVVVVFV",   // z=2
                "VFVRVFVRVVFV",   // z=3
                "VFVRFFFRVVFV",   // z=4
                "VFFFFFFFFFFV",   // z=5
                "VVVFVVVFVVVV",   // z=6
                "VVVFFRFFVVVV",   // z=7   R en (5,7)
                "VVVVFRFVVVVV",   // z=8   R en (5,8)
                "VVVVVGVVVVVV",   // z=9
            },
            1, 1,
            5, 9,
            List.of(
                new CollectibleDef(5, 1, CollectibleType.KEY),
                new CollectibleDef(5, 5, CollectibleType.KEY),
                new CollectibleDef(10, 2, CollectibleType.COIN), // moneda: esquina derecha segura
                new CollectibleDef(1,  4, CollectibleType.COIN), // moneda: interior izquierdo
                new CollectibleDef(4,  7, CollectibleType.COIN)  // moneda: rampa inferior (riesgo)
            ),
            List.of(
                new EnemyDef(
                     9,  1,                          // corredor superior
                    -1,  0,                          // mira al oeste
                     3,                              // vision larga
                    new int[][]{{ 9, 1}, { 2, 1}},   // patrol completo del corredor
                    2.8f, 0.55f
                ),
                new EnemyDef(
                     3,  7,                          // rampa inferior izquierda
                     1,  0,                          // mira al este
                     2,                              // vision corta (bloqueada por RAISED)
                    new int[][]{{ 3, 7}, { 7, 7}},   // A* sube y baja por (5,7)R
                    2.8f, 0.55f
                )
            ),
            List.of(),  // sin objetos movibles en este nivel
            150f,   // oro: < 2.5 min
            270f    // plata: < 4.5 min
        );
    }

    // =========================================================================
    // NIVEL 3 — "El Puente Vigilado"
    // Hay dos cubos: el jugador usa uno para
    // cruzar la primera brecha y el otro para llegar a la meta.
    // Un enemigo vigila el extremo final.
    //
    //  x: 0 1 2 3 4 5 6 7 8 9
    // z1: . F F . . . F F F .   (1,1)=inicio, cubo en (2,1)
    // z4: . . F F . F F . . .
    // z6: . . . F F F . . . .
    // z8: . . . . F F F F F .   cubo en (5,8), enemigo en (8,8)
    // z9: . . . . . . . . G .   (8,9)=meta
    // =========================================================================
    private static GridLevel createLevel3() {
        return buildFromChars(
            "El Puente Vigilado",
            new String[]{
                "VVVVVVVVVV",  // z=0
                "VFFVVVFFFV",  // z=1  cubo en (2,1)
                "VVFVVVFVVV",  // z=2
                "VVFVVVFVVV",  // z=3
                "VVFFVFFVVV",  // z=4
                "VVVFVFVVVV",  // z=5
                "VVVFFFVVVV",  // z=6
                "VVVVFVVVVV",  // z=7
                "VVVVFFFFFV",  // z=8  cubo en (5,8), enemigo en (8,8)
                "VVVVVVVVGV",  // z=9
            },
            1, 1,
            8, 9,
            List.of(
                new CollectibleDef(6, 1, CollectibleType.KEY),
                new CollectibleDef(7, 1, CollectibleType.COIN),  // moneda: corredor derecho
                new CollectibleDef(2, 4, CollectibleType.COIN),  // moneda: bifurcacion izq
                new CollectibleDef(4, 6, CollectibleType.COIN)   // moneda: centro
            ),
            List.of(
                new EnemyDef(8, 8, -1, 0, 3, new int[][]{{8, 8}, {5, 8}}, 2.4f, 0.5f)
            ),
            List.of(
                new ObjectDef(2, 1),
                new ObjectDef(5, 8)
            ),
            140f, 240f
        );
    }

    // =========================================================================
    // NIVEL 4 — "La Torre"
    // El jugador sube una escalera de plataformas RAISED y empuja un cubo
    // desde lo alto para abrir el paso final. Un enemigo vigila la base.
    //
    //  x: 0 1 2 3 4 5 6 7
    // z1: . F F F F F F .   (1,1)=inicio
    // z3: . F . R R . F .   plataformas elevadas
    // z5: . . R R . . . .
    // z9: . F F F F F . .   enemigo en (2,9)
    // z10:. . . . G . . .   (4,10)=meta
    // =========================================================================
    private static GridLevel createLevel4() {
        return buildFromChars(
            "La Torre",
            new String[]{
                "VVVVVVVV",   // z=0
                "VFFFFFFV",   // z=1
                "VFVVVVFV",   // z=2
                "VFVRRFVV",   // z=3
                "VVVRVVVV",   // z=4
                "VVRRFVVV",   // z=5
                "VVRFFVVV",   // z=6
                "VVVVFVVV",   // z=7
                "VVVVFVVV",   // z=8  cubo en (4,8)
                "VFFFVFVV",   // z=9
                "VVVVGVVV",   // z=10
            },
            1, 1,
            4, 10,
            List.of(
                new CollectibleDef(4, 3, CollectibleType.KEY),
                new CollectibleDef(5, 1, CollectibleType.COIN),  // moneda: corredor entrada
                new CollectibleDef(4, 6, CollectibleType.COIN),  // moneda: mitad de la torre
                new CollectibleDef(1, 9, CollectibleType.COIN)   // moneda: base (zona enemigo)
            ),
            List.of(
                new EnemyDef(2, 9, 1, 0, 2, new int[][]{{2, 9}, {4, 9}}, 2.0f, 0.45f)
            ),
            List.of(
                new ObjectDef(4, 1),
                new ObjectDef(4, 8)
            ),
            160f, 270f
        );
    }

    // =========================================================================
    // NIVEL 5 — "Cruce Vigilado"
    // Dos enemigos con rutas cruzadas. El jugador debe leer los tiempos
    // de patrulla y cruzar en la ventana correcta. Un cubo movible
    // puede usarse para bloquear la vision de uno de ellos.
    //
    //  x: 0 1 2 3 4 5 6 7 8
    // z1: . F F F F F F F .   (1,1)=inicio, enemigo1 en (6,1)
    // z4: . . . F F F F F .   enemigo2 patrulla z=3-4
    // z7: . . . F F F . . .   cubo en (3,7)
    // z9: . . . G . . . . .   (3,9)=meta
    // =========================================================================
    private static GridLevel createLevel5() {
        return buildFromChars(
            "Cruce Vigilado",
            new String[]{
                "VVVVVVVVV",  // z=0
                "VFFFFFFFV",  // z=1
                "VVVFVVVFV",  // z=2
                "VVVFVVVFV",  // z=3
                "VVVFFFFFV",  // z=4
                "VVVVVFVVV",  // z=5
                "VVVVVFVVV",  // z=6
                "VVVFFFVVV",  // z=7  cubo en (3,7)
                "VVVFVVVVV",  // z=8
                "VVVGVVVVV",  // z=9
            },
            1, 1,
            3, 9,
            List.of(
                new CollectibleDef(7, 1, CollectibleType.KEY),
                new CollectibleDef(5, 4, CollectibleType.KEY),
                new CollectibleDef(4, 4, CollectibleType.COIN),  // moneda: cruce vigilado
                new CollectibleDef(4, 7, CollectibleType.COIN),  // moneda: camino a la meta
                new CollectibleDef(5, 6, CollectibleType.COIN)   // moneda: bajada central
            ),
            List.of(
                new EnemyDef(6, 1, -1, 0, 3, new int[][]{{6, 1}, {2, 1}}, 1.6f, 0.4f),
                new EnemyDef(7, 3,  0, 1, 2, new int[][]{{7, 3}, {7, 4}}, 1.6f, 0.4f)
            ),
            List.of(
                new ObjectDef(3, 7)
            ),
            180f, 300f
        );
    }
}
