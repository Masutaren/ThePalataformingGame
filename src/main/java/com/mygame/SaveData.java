package com.mygame;

import java.io.*;
import java.util.Arrays;

/**
 * Persistencia del progreso del jugador.
 * Guarda en "save.dat" (directorio de trabajo) una linea con los valores de
 * cada nivel separados por espacios:
 *   -1 = bloqueado   0 = desbloqueado (no completado)   1-3 = estrellas obtenidas
 *
 * El nivel 0 siempre esta desbloqueado. Completar el nivel N desbloquea el N+1.
 */
public class SaveData {

    private static final String SAVE_FILE = "save.dat";

    // Indice = nivel (0-based). Valor: -1 bloqueado, 0 desbloqueado, 1-3 estrellas.
    private static final int[] progress = new int[GridLevel.LEVEL_COUNT];

    static {
        Arrays.fill(progress, -1);
        progress[0] = 0;   // nivel 0 siempre accesible
        load();
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    public static boolean isUnlocked(int level) {
        return level >= 0 && level < progress.length && progress[level] >= 0;
    }

    /** Estrellas obtenidas (0 si no completado o bloqueado). */
    public static int getStars(int level) {
        if (level < 0 || level >= progress.length) return 0;
        return Math.max(progress[level], 0);
    }

    // ── Mutaciones ────────────────────────────────────────────────────────────

    /**
     * Registra la completacion de un nivel.
     * Guarda las estrellas si son mejores que las anteriores y desbloquea el siguiente nivel.
     */
    public static void completeLevel(int level, int starsEarned) {
        if (level < 0 || level >= progress.length) return;
        if (starsEarned > progress[level]) progress[level] = starsEarned;
        int next = level + 1;
        if (next < progress.length && progress[next] < 0) progress[next] = 0;
        save();
    }

    /** Borra todo el progreso (util para pruebas o reinicio desde el menu). */
    public static void resetProgress() {
        Arrays.fill(progress, -1);
        progress[0] = 0;
        save();
    }

    // ── I/O ───────────────────────────────────────────────────────────────────

    private static void load() {
        try (BufferedReader br = new BufferedReader(new FileReader(SAVE_FILE))) {
            String line = br.readLine();
            if (line == null) return;
            String[] parts = line.trim().split("\\s+");
            for (int i = 0; i < Math.min(parts.length, progress.length); i++) {
                progress[i] = Integer.parseInt(parts[i]);
            }
        } catch (Exception ignored) {
            // Sin archivo o error de parseo: se usan los valores por defecto
        }
    }

    private static void save() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(SAVE_FILE))) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < progress.length; i++) {
                if (i > 0) sb.append(' ');
                sb.append(progress[i]);
            }
            pw.println(sb);
        } catch (Exception ignored) {
            // Ignorar errores de escritura
        }
    }
}
