package com.mygame;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.bullet.BulletAppState;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.material.Material;

public class SceneState extends BaseAppState {

    private final BulletAppState physicsState;
    private Node rootNode;
    private final Node localRootNode = new Node("EscenaLocal");
    private AssetManager assetManager;

    public SceneState(BulletAppState physicsState) {
        this.physicsState = physicsState;
    }

    @Override
    protected void initialize(Application app) {
        this.rootNode = ((SimpleApplication) app).getRootNode();
        this.assetManager = app.getAssetManager();

        // --- EL SUELO ---
        Box box = new Box(50f, 0.2f, 50f);
        Geometry floorGeo = new Geometry("Suelo", box);
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", ColorRGBA.Gray);
        floorGeo.setMaterial(mat);

        localRootNode.attachChild(floorGeo);
        
        // --- PLATAFORMAS DE PRUEBA ---
        createPlatform(localRootNode, new Vector3f(10, 2, 10), new Vector3f(3, 0.5f, 3), ColorRGBA.Blue);
        createPlatform(localRootNode, new Vector3f(15, 4, 15), new Vector3f(3, 0.5f, 3), ColorRGBA.Green);
        createPlatform(localRootNode, new Vector3f(20, 6, 10), new Vector3f(5, 0.5f, 5), ColorRGBA.Red);
        
        // --- FÍSICAS ---
        RigidBodyControl scenePhysics = new RigidBodyControl(0f);
        localRootNode.addControl(scenePhysics);
        
        // --- ILUMINACIÓN ---
        DirectionalLight sun = new DirectionalLight();
        sun.setName("LuzSolar");
        sun.setDirection(new Vector3f(-0.5f, -0.5f, -0.5f).normalizeLocal());
        sun.setColor(ColorRGBA.White.mult(1.5f));

        rootNode.addLight(sun);
    }

    private void createPlatform(Node parent, Vector3f pos, Vector3f size, ColorRGBA color) {
        Box b = new Box(size.x, size.y, size.z);
        Geometry g = new Geometry("Platform", b);
        Material m = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        m.setColor("Color", color);
        g.setMaterial(m);
        g.setLocalTranslation(pos);
        parent.attachChild(g);
    }

    @Override
    protected void onEnable() {
        rootNode.attachChild(localRootNode);
        
        physicsState.getPhysicsSpace().add(localRootNode);
    }

    @Override
    protected void onDisable() {
        rootNode.detachChild(localRootNode);
        physicsState.getPhysicsSpace().remove(localRootNode);
    }

    @Override 
    protected void cleanup(Application app) {
    }
}