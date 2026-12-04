package com.tacticalmc.match;

import com.tacticalmc.arena.Arena;

/** The one production path that writes the celebration stage. */
public final class PodiumStageBuilder {
    public record Position(int x, int y, int z) {
    }

    public enum Kind {
        QUARTZ, AIR
    }

    public interface Sink {
        void setBlock(Position pos, Kind kind);
    }

    private PodiumStageBuilder() {
    }

    public static void build(Arena.PodiumStage stage, Sink sink) {
        for (int x = stage.minX(); x <= stage.maxX(); x++) {
            for (int z = stage.minZ(); z <= stage.maxZ(); z++) {
                sink.setBlock(new Position(x, stage.floorY(), z), Kind.QUARTZ);
                for (int y = stage.floorY() + 1; y <= stage.floorY() + 3; y++) {
                    sink.setBlock(new Position(x, y, z), Kind.AIR);
                }
            }
        }
    }
}
