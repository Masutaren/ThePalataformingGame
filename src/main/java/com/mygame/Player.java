package com.mygame;

/**
 * Estado del jugador: su posición lógica en el grid.
 * No contiene lógica de renderizado ni física — solo datos.
 */
public class Player {

    private int gridX;
    private int gridZ;

    public Player(int startX, int startZ) {
        this.gridX = startX;
        this.gridZ = startZ;
    }

    public int getGridX() { return gridX; }
    public int getGridZ() { return gridZ; }

    public void setGridPosition(int x, int z) {
        this.gridX = x;
        this.gridZ = z;
    }
}
