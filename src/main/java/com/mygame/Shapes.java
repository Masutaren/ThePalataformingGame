package com.mygame;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Quad;

/**
 * Utilidades de geometria y material para el juego.
 * Usa Lighting.j3md para dar profundidad a los cubos sin necesitar texturas.
 */
class Shapes {

    // ── Geometrias ────────────────────────────────────────────────────────────

    /** Caja con material iluminado (recibe sombras de la luz direccional). */
    static Geometry box(AssetManager am, String name,
                        float hx, float hy, float hz, ColorRGBA color) {
        Geometry g = new Geometry(name, new Box(hx, hy, hz));
        g.setMaterial(litMat(am, color));
        return g;
    }

    /** Quad 2D para fondos de GUI (usa Unshaded — no necesita luces). */
    static Geometry quad(AssetManager am, String name,
                         float w, float h, ColorRGBA color) {
        Geometry g = new Geometry(name, new Quad(w, h));
        Material mat = new Material(am, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color);
        g.setMaterial(mat);
        return g;
    }

    // ── Materiales ────────────────────────────────────────────────────────────

    /** Material Lighting con el color dado como Diffuse. */
    static Material litMat(AssetManager am, ColorRGBA color) {
        Material mat = new Material(am, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse",  color);
        mat.setColor("Ambient",  color.mult(0.35f));
        mat.setColor("Specular", new ColorRGBA(0.25f, 0.25f, 0.25f, 1f));
        mat.setFloat("Shininess", 12f);
        return mat;
    }
}
