package com.mygame;

import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;

/**
 * Objeto movible del nivel: puede ser empujado caminando hacia el,
 * o recogido y colocado con la tecla E (interaccion).
 *
 * Ambas acciones se animan con smoothstep, igual que el movimiento del jugador.
 */
public class MovableObject {

    private final int    initX, initZ;
    private       int    gridX, gridZ;
    private       boolean carried  = false;
    private       Geometry geometry;

    // ── Animacion suavizada ───────────────────────────────────────────────────
    static final float ANIM_DURATION = 0.15f;

    private final Vector3f animStart  = new Vector3f();
    private final Vector3f animTarget = new Vector3f();
    private final Vector3f animTemp   = new Vector3f();
    private float   animTimer = 0f;
    private boolean animating = false;

    public MovableObject(int x, int z) {
        this.initX = x;  this.initZ = z;
        this.gridX = x;  this.gridZ = z;
    }

    // ── Accesores ─────────────────────────────────────────────────────────────
    public int      getGridX()    { return gridX;    }
    public int      getGridZ()    { return gridZ;    }
    public boolean  isCarried()   { return carried;  }
    public boolean  isAnimating() { return animating; }
    public Geometry getGeometry() { return geometry;  }

    public void setGridPosition(int x, int z) { gridX = x; gridZ = z; }
    public void setCarried(boolean c)          { carried = c; }
    public void setGeometry(Geometry g)        { geometry = g; }

    // ── Animacion ─────────────────────────────────────────────────────────────

    /** Inicia una transicion visual suavizada desde {@code from} hasta {@code to}. */
    public void startAnimation(Vector3f from, Vector3f to) {
        animStart.set(from);
        animTarget.set(to);
        animTimer = 0f;
        animating = true;
        if (geometry != null) geometry.setLocalTranslation(from);
    }

    /**
     * Avanza la animacion un frame (smoothstep identico al del jugador).
     * @return true si la animacion todavia esta en curso
     */
    public boolean tickAnimation(float tpf) {
        if (!animating) return false;
        animTimer += tpf;
        float t      = Math.min(animTimer / ANIM_DURATION, 1f);
        float smooth = t * t * (3f - 2f * t);
        animTemp.set(animStart);
        animTemp.interpolateLocal(animTarget, smooth);
        if (geometry != null) geometry.setLocalTranslation(animTemp);
        if (t >= 1f) {
            animating = false;
            if (geometry != null) geometry.setLocalTranslation(animTarget);
        }
        return animating;
    }

    // ── Reset ─────────────────────────────────────────────────────────────────
    public void reset() {
        gridX     = initX;
        gridZ     = initZ;
        carried   = false;
        animating = false;
        animTimer = 0f;
    }
}
