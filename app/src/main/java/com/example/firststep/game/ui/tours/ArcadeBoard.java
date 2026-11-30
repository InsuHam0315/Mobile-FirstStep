package com.example.firststep.game.ui.tours;

import java.util.Random;

/** Four-way pipe connections use north/east/south/west bits, in clockwise order. */
final class ArcadeBoard {
    static final int N = 1, E = 2, S = 4, W = 8;
    private static final int[][] ROUTES = {{0,1,4,5,8}, {0,3,4,7,8},
            {0,1,2,5,4,3,6,7,8}, {0,3,6,7,4,1,2,5,8}};
    private ArcadeBoard() {}

    static int[] shuffled(int size, Random random) {
        int[] items = new int[size];
        for (int i = 0; i < size; i++) items[i] = i;
        for (int i = size - 1; i > 0; i--) swap(items, i, random.nextInt(i + 1));
        if (inOrder(items)) swap(items, 0, 1);
        return items;
    }

    static void swap(int[] items, int first, int second) {
        int old = items[first];
        items[first] = items[second];
        items[second] = old;
    }

    static boolean inOrder(int[] items) {
        for (int i = 0; i < items.length; i++) if (items[i] != i) return false;
        return true;
    }

    static int rotate(int mask) { return ((mask << 1) & 15) | (mask >> 3); }

    private static int port(int from, int to) {
        switch (to - from) {
            case -3: return N;
            case 1: return E;
            case 3: return S;
            default: return W;
        }
    }

    static int[] pipes(Random random) {
        int[] route = ROUTES[random.nextInt(ROUTES.length)];
        int[] board = new int[9];
        for (int i = 0; i < route.length; i++) {
            int cell = route[i];
            board[cell] = (i == 0 ? W : port(cell, route[i - 1]))
                    | (i == route.length - 1 ? E : port(cell, route[i + 1]));
        }
        for (int i = 0; i < board.length; i++) {
            if (board[i] == 0) board[i] = random.nextBoolean() ? N | E : N | S;
            int turns = random.nextInt(4);
            for (int j = 0; j < turns; j++) board[i] = rotate(board[i]);
        }
        if (connected(board)) board[0] = rotate(board[0]);
        return board;
    }

    static boolean connected(int[] board) {
        int cell = 0, incoming = W, visited = 0;
        while ((visited & (1 << cell)) == 0 && (board[cell] & incoming) != 0) {
            visited |= 1 << cell;
            int out = board[cell] ^ incoming;
            if (cell == 8 && out == E) return true;
            if (out == W && cell % 3 != 0) { cell--; incoming = E; }
            else if (out == E && cell % 3 != 2) { cell++; incoming = W; }
            else if (out == N && cell >= 3) { cell -= 3; incoming = S; }
            else if (out == S && cell < 6) { cell += 3; incoming = N; }
            else return false;
        }
        return false;
    }

    static String pipe(int mask) {
        switch (mask) {
            case N | E: return "└";
            case N | S: return "│";
            case N | W: return "┘";
            case E | W: return "─";
            case E | S: return "┌";
            default: return "┐";
        }
    }

    static String ports(int mask) {
        StringBuilder s = new StringBuilder();
        if ((mask & N) != 0) s.append("위 ");
        if ((mask & E) != 0) s.append("오른쪽 ");
        if ((mask & S) != 0) s.append("아래 ");
        if ((mask & W) != 0) s.append("왼쪽 ");
        return s.toString().trim();
    }
}

