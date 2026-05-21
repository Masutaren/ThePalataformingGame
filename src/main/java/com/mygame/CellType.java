package com.mygame;

/**
 * Define los tipos posibles de una casilla dentro del grid del nivel.
 */
public enum CellType {
    VOID,   // Sin casilla — movimiento bloqueado
    FLOOR,  // Suelo navegable en altura base (y = 0)
    RAISED, // Plataforma elevada exactamente un nivel (y = CELL_HEIGHT)
    GOAL    // Casilla de salida — walkable, activa la condición de victoria
}
