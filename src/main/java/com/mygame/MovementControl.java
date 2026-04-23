package com.mygame;

import com.jme3.anim.AnimComposer;
import com.jme3.anim.tween.action.Action;
import com.jme3.bullet.control.BetterCharacterControl;
import com.jme3.input.controls.ActionListener;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Spatial;
import com.jme3.scene.Node;
import com.jme3.scene.control.AbstractControl;

public class MovementControl extends AbstractControl implements ActionListener {

    private BetterCharacterControl physicsCharacter;
    private AnimComposer animComposer;
    private final Camera cam;
    
    private final Vector3f walkDirection = new Vector3f();
    private final Vector3f viewDirection = new Vector3f(0, 0, 1);
    private boolean forward = false, backward = false, left = false, right = false;
    private AnimComposer findComposer(Spatial s) {
        // Primero intentamos ver si el nodo actual tiene el control
        AnimComposer ac = s.getControl(AnimComposer.class);
        if (ac != null) return ac;

        // Si no lo tiene y es un Nodo, buscamos dentro de sus hijos
        if (s instanceof Node) {
            for (Spatial child : ((Node) s).getChildren()) {
                ac = findComposer(child); // Buscamos recursivamente
                if (ac != null) return ac;
            }
        }
        return null;
    }

    public MovementControl(Camera cam) {
        this.cam = cam;
    }

    @Override
    public void setSpatial(Spatial spatial) {
        super.setSpatial(spatial);
        if (spatial != null) {
            this.physicsCharacter = spatial.getControl(BetterCharacterControl.class);
            this.animComposer = spatial.getControl(AnimComposer.class);

            // ESTA ES LA CAUSA:
            // Si el composer existe, debemos asegurar que tenga la capa por defecto activa
            if (this.animComposer != null) {
                // Creamos la capa necesaria para que las animaciones de los huesos funcionen
                this.animComposer.makeLayer(AnimComposer.DEFAULT_LAYER, null);
            }
        }
    }

    @Override
    protected void controlUpdate(float tpf) {
        // SEGURIDAD: Si aún no se han vinculado las físicas, intentamos buscarlas de nuevo
        if (physicsCharacter == null) {
            physicsCharacter = spatial.getControl(BetterCharacterControl.class);
            if (physicsCharacter == null) return; // Si sigue siendo null, esperamos al siguiente frame
        }

        // 1. Calcular direcciones basadas en la cámara
        Vector3f camDir = cam.getDirection().clone().setY(0).normalizeLocal();
        Vector3f camLeft = cam.getLeft().clone().setY(0).normalizeLocal();

        walkDirection.set(0, 0, 0);

        if (forward)  walkDirection.addLocal(camDir);
        if (backward) walkDirection.addLocal(camDir.negateLocal());
        if (left)     walkDirection.addLocal(camLeft);
        if (right)    walkDirection.addLocal(camLeft.negateLocal());

        // 2. Aplicar velocidad y actualizar físicas
        walkDirection.normalizeLocal().multLocal(5f); 
        physicsCharacter.setWalkDirection(walkDirection);

        // 3. Rotación del modelo y Animación
        if (walkDirection.length() > 0) {
            viewDirection.set(walkDirection).normalizeLocal();
            physicsCharacter.setViewDirection(viewDirection);
            updateAnimation("Walk");
        } else {
            updateAnimation("Idle");
        }
    }

    private void updateAnimation(String name) {
        if (animComposer != null) {
            // Obtenemos la acción (Walk o Idle)
            com.jme3.anim.tween.action.Action action = animComposer.getAction(name);

            // Si la acción existe y no es la que está sonando ahora...
            if (action != null && animComposer.getCurrentAction(AnimComposer.DEFAULT_LAYER) != action) {
                // La ejecutamos en la capa que creamos arriba
                animComposer.setCurrentAction(name, AnimComposer.DEFAULT_LAYER);
            }
        }
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (name.equals("Forward")) forward = isPressed;
        if (name.equals("Backward")) backward = isPressed;
        if (name.equals("Left")) left = isPressed;
        if (name.equals("Right")) right = isPressed;
        if (name.equals("Jump") && isPressed && physicsCharacter != null) {
            physicsCharacter.jump();
        }
    }

    @Override
    protected void controlRender(RenderManager rm, ViewPort vp) {
        // No se usa para lógica de movimiento
    }
}