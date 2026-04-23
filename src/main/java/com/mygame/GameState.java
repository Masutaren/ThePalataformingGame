package com.mygame;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.bullet.BulletAppState;
import com.jme3.bullet.control.BetterCharacterControl;
import com.jme3.anim.util.AnimMigrationUtils;
import com.jme3.anim.AnimComposer;
import com.jme3.input.ChaseCamera;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.renderer.queue.RenderQueue;

public class GameState extends BaseAppState {

    private final BulletAppState physicsState;
    private Node rootNode;
    private Node playerNode;
    private BetterCharacterControl physicsCharacter;
    private ChaseCamera chaseCam;
    private MovementControl movementControl;

    public GameState(BulletAppState physicsState) {
        this.physicsState = physicsState;
    }

    @Override
    protected void initialize(Application app) {
        this.rootNode = ((SimpleApplication) app).getRootNode();
        AssetManager assetManager = app.getAssetManager();

        // Control físico del personaje (Radio, Altura, Masa)
        physicsCharacter = new BetterCharacterControl(0.5f, 2.5f, 8f);
        physicsCharacter.setJumpForce(new Vector3f(0, 52f, 0));

        // Jaime
        playerNode = (Node) assetManager.loadModel("Models/Jaime/JaimeN.j3o");
        AnimMigrationUtils.migrate(playerNode);
        playerNode.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        playerNode.setLocalScale(1.25f);
        
        MovementControl mControl = new MovementControl(getApplication().getCamera());
        playerNode.setLocalTranslation(new Vector3f(0, 5, 0));
        AnimComposer composer = playerNode.getControl(AnimComposer.class);
        if (composer != null) {
        composer.setEnabled(true);
        }
        setupChaseCam(app);
        //Control de movimiento
        playerNode.addControl(mControl);
        playerNode.addControl(physicsCharacter);

        // Keys
        app.getInputManager().addMapping("Forward", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_W));
        app.getInputManager().addMapping("Backward", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_S));
        app.getInputManager().addMapping("Left", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_A));
        app.getInputManager().addMapping("Right", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_D));
        app.getInputManager().addMapping("Jump", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_SPACE));

        app.getInputManager().addListener(mControl, "Forward", "Backward", "Left", "Right", "Jump");
        
        rootNode.attachChild(playerNode);
        
    }

    private void setupChaseCam(Application app) {
        chaseCam = new ChaseCamera(app.getCamera(), playerNode, app.getInputManager());
        chaseCam.setDragToRotate(false);
        chaseCam.setMinDistance(5f);
        chaseCam.setMaxDistance(15f);
        chaseCam.setDefaultDistance(10f);
    }

    @Override
    protected void onEnable() {
        rootNode.attachChild(playerNode);
        physicsState.getPhysicsSpace().add(physicsCharacter);
    }

    @Override
    protected void onDisable() {
        playerNode.removeFromParent();
        physicsState.getPhysicsSpace().remove(physicsCharacter);
    }

    @Override protected void cleanup(Application app) {}
}
