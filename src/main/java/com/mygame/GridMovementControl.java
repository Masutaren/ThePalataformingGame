package com.mygame;

import com.jme3.input.controls.ActionListener;
import com.jme3.math.Vector3f;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.control.AbstractControl;

/**
 * Control que maneja el movimiento del jugador casilla a casilla.
 * Anima la transición con smoothstep y notifica al juego cuando
 * el movimiento termina vía MoveListener.
 */
public class GridMovementControl extends AbstractControl implements ActionListener {

    /** Callback que se dispara al terminar cada movimiento. */
    public interface MoveListener {
        void onMoveCompleted(int gridX, int gridZ);
    }

    /**
     * Intercepta cada intento de movimiento antes de ejecutarlo.
     * Devuelve true si el movimiento esta permitido (puede tener efectos laterales:
     * empujar bloques, recoger liftables, etc.).
     */
    public interface MoveInterceptor {
        boolean onBeforeMove(int fromX, int fromZ, int toX, int toZ, int dx, int dz);
    }

    /**
     * Traduce un nombre de accion (MoveNorth/South/West/East) a desplazamiento
     * de grid {dx, dz} segun la orientacion relativa de la camara.
     * Si devuelve {0,0} el movimiento se ignora.
     */
    public interface DirectionMapper {
        int[] map(String actionName);
    }

    private final Player       player;
    private final GridLevel    level;
    private MoveListener       moveListener;
    private MoveInterceptor    moveInterceptor;
    private DirectionMapper    directionMapper;

    private final Vector3f startPos  = new Vector3f();
    private final Vector3f targetPos = new Vector3f();
    private final Vector3f tempPos   = new Vector3f();

    private float   moveTimer = 0f;
    private boolean moving    = false;

    // Ultima direccion de movimiento (para que el jugador "mire" hacia alli al interactuar)
    private int lastDX = 1, lastDZ = 0;

    private static final float MOVE_DURATION = 0.15f;

    public GridMovementControl(Player player, GridLevel level) {
        this.player = player;
        this.level  = level;
    }

    public void setMoveListener(MoveListener listener)         { this.moveListener    = listener;    }
    public void setMoveInterceptor(MoveInterceptor interceptor){ this.moveInterceptor = interceptor; }
    public void setDirectionMapper(DirectionMapper mapper)     { this.directionMapper = mapper;      }
    public boolean isMoving() { return moving; }
    public int getLastDX()    { return lastDX; }
    public int getLastDZ()    { return lastDZ; }

    @Override
    protected void controlUpdate(float tpf) {
        if (!moving) return;

        moveTimer += tpf;
        float t       = Math.min(moveTimer / MOVE_DURATION, 1f);
        float smoothT = t * t * (3f - 2f * t); // smoothstep

        tempPos.set(startPos);
        tempPos.interpolateLocal(targetPos, smoothT);
        spatial.setLocalTranslation(tempPos);

        if (t >= 1f) {
            spatial.setLocalTranslation(targetPos);
            moving = false;
            if (moveListener != null) {
                moveListener.onMoveCompleted(player.getGridX(), player.getGridZ());
            }
        }
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        // Bloquear si: tecla soltada, animando, o control deshabilitado (ej. victoria)
        if (!isPressed || moving || !isEnabled()) return;

        int dx = 0, dz = 0;
        if (directionMapper != null) {
            int[] d = directionMapper.map(name);
            dx = d[0]; dz = d[1];
            if (dx == 0 && dz == 0) return;
        } else {
            switch (name) {
                case "MoveNorth" -> dz = -1;
                case "MoveSouth" -> dz =  1;
                case "MoveWest"  -> dx = -1;
                case "MoveEast"  -> dx =  1;
                default          -> { return; }
            }
        }

        int fromX = player.getGridX(), fromZ = player.getGridZ();
        int newX  = fromX + dx,        newZ  = fromZ + dz;

        boolean allowed;
        if (moveInterceptor != null) {
            allowed = moveInterceptor.onBeforeMove(fromX, fromZ, newX, newZ, dx, dz);
        } else {
            allowed = level.canMoveTo(fromX, fromZ, newX, newZ);
        }

        if (allowed) {
            lastDX = dx; lastDZ = dz;
            startPos.set(spatial.getLocalTranslation());
            targetPos.set(level.toPlayerPos(newX, newZ));
            player.setGridPosition(newX, newZ);
            moveTimer = 0f;
            moving    = true;
        }
    }

    @Override
    protected void controlRender(RenderManager rm, ViewPort vp) {}
}
