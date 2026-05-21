package com.mygame;

import java.util.*;

/**
 * A* sobre el grid de celdas del nivel.
 * Usa canMoveTo() de GridLevel como función de aristas,
 * y distancia Manhattan como heurística admisible.
 */
public class Pathfinder {

    private static final int MAX_ITERATIONS = 400;

    /**
     * Devuelve la lista de celdas a recorrer desde (fromX,fromZ) hasta (toX,toZ),
     * excluyendo la celda de origen e incluyendo la de destino.
     * Devuelve lista vacía si no existe camino.
     */
    public static List<int[]> findPath(GridLevel level,
                                       int fromX, int fromZ,
                                       int toX,   int toZ) {
        if (fromX == toX && fromZ == toZ) return Collections.emptyList();

        int depth = level.getDepth();

        PriorityQueue<Node> open    = new PriorityQueue<>((a, b) -> Float.compare(a.f, b.f));
        Map<Integer, Node>  openMap = new HashMap<>();
        Set<Integer>        closed  = new HashSet<>();

        Node start = new Node(fromX, fromZ, 0f,
                heuristic(fromX, fromZ, toX, toZ), null);
        int startKey = key(fromX, fromZ, depth);
        open.add(start);
        openMap.put(startKey, start);

        int iterations = 0;
        while (!open.isEmpty() && iterations < MAX_ITERATIONS) {
            iterations++;

            Node current    = open.poll();
            int  currentKey = key(current.x, current.z, depth);
            openMap.remove(currentKey);

            if (current.x == toX && current.z == toZ) {
                return reconstruct(current);
            }
            closed.add(currentKey);

            for (int[] d : DIRS) {
                int nx = current.x + d[0];
                int nz = current.z + d[1];
                if (!level.canMoveTo(current.x, current.z, nx, nz)) continue;

                int neighborKey = key(nx, nz, depth);
                if (closed.contains(neighborKey)) continue;

                float ng = current.g + 1f;
                float nf = ng + heuristic(nx, nz, toX, toZ);

                Node existing = openMap.get(neighborKey);
                if (existing == null || ng < existing.g) {
                    Node neighbor = new Node(nx, nz, ng, nf, current);
                    open.add(neighbor);
                    openMap.put(neighborKey, neighbor);
                }
            }
        }
        return Collections.emptyList();
    }

    // ── Utilidades internas ───────────────────────────────────────────────────

    private static final int[][] DIRS = {{1,0},{-1,0},{0,1},{0,-1}};

    private static float heuristic(int x1, int z1, int x2, int z2) {
        return Math.abs(x2 - x1) + Math.abs(z2 - z1);
    }

    private static int key(int x, int z, int depth) {
        return x * depth + z;
    }

    private static List<int[]> reconstruct(Node node) {
        List<int[]> path = new ArrayList<>();
        for (Node n = node; n.parent != null; n = n.parent) {
            path.add(0, new int[]{n.x, n.z});
        }
        return path;
    }

    // ── Nodo interno ─────────────────────────────────────────────────────────

    private static class Node {
        final int   x, z;
        final float g, f;
        final Node  parent;

        Node(int x, int z, float g, float f, Node parent) {
            this.x = x; this.z = z;
            this.g = g; this.f = f;
            this.parent = parent;
        }
    }
}
