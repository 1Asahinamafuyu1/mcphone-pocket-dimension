package com.pockettablet.world;

import com.pockettablet.data.TabletData;
import com.pockettablet.data.TabletData.Template;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Random;

import static net.minecraft.world.level.block.Blocks.*;

/** One-time starter terrain. Ownership, build state and subsequent safe arrivals belong to the caller. */
public final class PocketGenerator {
    private final ServerLevel level;
    private final int cx, cz;
    private final Template style;
    private final Random random;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    private PocketGenerator(ServerLevel level, TabletData data) {
        this.level = level;
        cx = data.centerX;
        cz = data.centerZ;
        style = data.template;
        random = new Random(level.getSeed() ^ data.owner.getLeastSignificantBits() ^ data.slot);
    }

    public static void build(ServerLevel level, TabletData data) {
        PocketGenerator g = new PocketGenerator(level, data);
        switch (data.terrain) {
            case VOID -> g.platform();
            case SKY_ISLAND -> g.sky(data.skySize.side);
            case FLAT -> g.flat();
            case RESOURCE -> g.camp();
        }
    }

    public static int feet(ServerLevel level, TabletData data) {
        return switch (data.terrain) {
            case VOID -> 65;
            case SKY_ISLAND -> 61;
            case FLAT -> data.template == Template.DEEP ? -51 : -59;
            case RESOURCE -> surface(level, data.centerX, data.centerZ);
        };
    }

    private void put(int x, int y, int z, Block block) {
        var state = block.defaultBlockState();
        if (block instanceof LeavesBlock) state = state.setValue(LeavesBlock.PERSISTENT, true);
        level.setBlock(pos.set(cx + x, y, cz + z), state, Block.UPDATE_CLIENTS);
    }

    private void platform() {
        int r = switch (style) {
            case INDUSTRIAL -> 16;
            case QUARTZ -> 10;
            case GLASS -> 8;
            case REDSTONE -> 12;
            default -> 2;
        };
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            int d = Math.max(Math.abs(x), Math.abs(z));
            boolean grid = x % 4 == 0 || z % 4 == 0;
            Block tile = switch (style) {
                case INDUSTRIAL -> d == r ? (((x + z) & 2) == 0 ? YELLOW_CONCRETE : BLACK_CONCRETE)
                        : grid ? POLISHED_DEEPSLATE : SMOOTH_STONE;
                case QUARTZ -> d == r || d == 3 ? QUARTZ_BRICKS : x == 0 || z == 0 ? CALCITE : SMOOTH_QUARTZ;
                case GLASS -> d == r ? PRISMARINE_BRICKS : grid ? LIGHT_BLUE_STAINED_GLASS : GLASS;
                case REDSTONE -> d == r || x == 0 || z == 0 ? RED_CONCRETE : grid ? LIGHT_GRAY_CONCRETE : WHITE_CONCRETE;
                default -> SMOOTH_STONE;
            };
            if (r > 2 && d == r - 1 && (x == 0 || z == 0 || Math.abs(x) == Math.abs(z))) tile = SHROOMLIGHT;
            put(x, 64, z, tile);
        }
    }

    private void sky(int side) {
        int half = side / 2;
        boolean classic = style == Template.DEFAULT;
        Block surface = switch (style) {
            case DESERT -> SAND;
            case MUSHROOM -> MYCELIUM;
            case SNOW -> SNOW_BLOCK;
            case TAIGA -> PODZOL;
            default -> GRASS_BLOCK;
        };
        for (int x = -half; x < side - half; x++) for (int z = -half; z < side - half; z++) {
            double offset = side % 2 == 0 ? 0.5 : 0;
            double distance = Math.hypot(x + offset, z + offset);
            double depth = side * 0.5 - distance;
            if (!classic && depth < -random.nextDouble() * 0.8 && Math.abs(x) > 1 && Math.abs(z) > 1) continue;
            if (!classic) {
                int layers = 1 + (int)(Math.max(0, depth) * 0.85) + random.nextInt(2);
                for (int i = layers; i > 0; i--) put(x, 59 - i, z,
                        style == Template.DESERT ? SANDSTONE : random.nextInt(4) == 0 ? ANDESITE : STONE);
            }
            put(x, 59, z, style == Template.DESERT ? SANDSTONE : DIRT);
            put(x, 60, z, surface);
            if (!classic && distance > 2 && surface == GRASS_BLOCK && random.nextInt(8) == 0)
                put(x, 61, z, random.nextBoolean() ? DANDELION : AZURE_BLUET);
        }
        int t = -Math.max(1, half / 2);
        if (style == Template.DESERT) {
            put(t, 61, t, CACTUS);
            put(t, 62, t, CACTUS);
        } else {
            tree(t, 61, t);
        }
        if (style == Template.ARCHIPELAGO) {
            int gap = half + 7;
            satellite(gap, 0, 62, SANDSTONE);
            satellite(-gap, 2, 59, STONE);
            satellite(1, gap, 61, GRASS_BLOCK);
            tree(1, 62, gap);
        }
    }

    private void satellite(int dx, int dz, int y, Block top) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            int d = Math.abs(x) + Math.abs(z);
            if (d > 3) continue;
            for (int i = 4 - d; i > 0; i--) put(x + dx, y - i, z + dz, STONE);
            put(x + dx, y, z + dz, top);
        }
    }

    private void tree(int x, int y, int z) {
        boolean pine = style == Template.TAIGA || style == Template.SNOW;
        boolean mushroom = style == Template.MUSHROOM;
        Block log = switch (style) {
            case CHERRY -> CHERRY_LOG;
            case SNOW, TAIGA -> SPRUCE_LOG;
            case TROPICAL -> JUNGLE_LOG;
            case MUSHROOM -> MUSHROOM_STEM;
            default -> OAK_LOG;
        };
        Block crown = switch (style) {
            case CHERRY -> CHERRY_LEAVES;
            case SNOW, TAIGA -> SPRUCE_LEAVES;
            case TROPICAL -> JUNGLE_LEAVES;
            case MUSHROOM -> RED_MUSHROOM_BLOCK;
            default -> OAK_LEAVES;
        };
        int height = pine || style == Template.TROPICAL ? 6 : 4;
        for (int i = 0; i < height; i++) put(x, y + i, z, log);
        // Keep the lower three layers clear even on the 3x3 island.
        for (int i = 3; i <= height + 1; i++) {
            int r = pine ? (height + 1 - i + 1) / 2 : i == height + 1 ? 1 : 2;
            for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
                if (a == 0 && b == 0 && i < height) continue;
                if (a * a + b * b > r * r + 1 || mushroom && i < height && Math.max(Math.abs(a), Math.abs(b)) < r) continue;
                put(x + a, y + i, z + b, crown);
            }
        }
    }

    private void flat() {
        // The flat chunk generator already provides the five base layers.
        if (style == Template.DEEP) {
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
                for (int y = -59; y < -52; y++) put(x, y, z, STONE);
                put(x, -52, z, Math.abs(x) == 8 || Math.abs(z) == 8 ? STONE_BRICKS : GRASS_BLOCK);
            }
            for (int z = 9; z <= 16; z++) for (int x = -1; x <= 1; x++)
                put(x, -52 - (z - 9), z, STONE_BRICK_STAIRS);
        } else if (style == Template.MEADOW) {
            Block[] blooms = {POPPY, DANDELION, CORNFLOWER, OXEYE_DAISY, ALLIUM};
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                if (x * x + z * z > 9 && random.nextInt(5) == 0) put(x, -59, z, blooms[random.nextInt(blooms.length)]);
            }
            tree(-7, -59, 7);
            tree(8, -59, 3);
            tree(-3, -59, -9);
        } else if (style == Template.WORKSHOP) {
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++)
                put(x, -60, z, x % 4 == 0 || z % 4 == 0 ? STONE_BRICKS : POLISHED_ANDESITE);
            put(-1, -59, -6, CRAFTING_TABLE);
            put(0, -59, -6, FURNACE);
            put(1, -59, -6, STONECUTTER);
            for (int x : new int[]{-7, 7}) for (int z : new int[]{-7, 7}) lamp(x, -59, z);
        }
    }

    private void lamp(int x, int y, int z) {
        put(x, y, z, SPRUCE_FENCE);
        put(x, y + 1, z, LANTERN);
    }

    private static int surface(ServerLevel level, int x, int z) {
        // Level.getHeight returns the world bottom for unloaded chunks. Read the full chunk instead.
        return level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15) + 1;
    }

    private void camp() {
        int r = style == Template.DEFAULT ? 2 : 6;
        // Build above both solid terrain and fluids; never cut through a structure or canopy.
        int y = level.getMinBuildHeight();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++)
            y = Math.max(y, surface(level, cx + x, cz + z));
        if (y < level.getMinBuildHeight() + 1 || y + 6 >= level.getMaxBuildHeight())
            throw new IllegalStateException("No headroom for resource camp");
        int base = Math.max(surface(level, cx, cz + r), surface(level, cx, cz + r + 1));
        Block deck = switch (style) {
            case MINING -> POLISHED_ANDESITE;
            case FOREST -> SPRUCE_PLANKS;
            case OCEAN -> OAK_PLANKS;
            default -> SMOOTH_STONE;
        };
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            boolean edge = Math.abs(x) == r || Math.abs(z) == r;
            put(x, y, z, edge && r > 2 ? STRIPPED_SPRUCE_LOG : deck);
            if (Math.abs(x) == r && Math.abs(z) == r) lamp(x, y + 1, z);
        }
        // Descend on the south side without cutting into the hillside or replacing fluids.
        if (base < y) {
            var ladder = LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
            for (int h = base; h <= y; h++) {
                if (h < y) put(0, h, r, SPRUCE_LOG);
                level.setBlock(pos.set(cx, h, cz + r + 1), ladder, Block.UPDATE_CLIENTS);
            }
        }
        if (style == Template.DEFAULT) return;
        put(-1, y + 1, -4, CRAFTING_TABLE);
        switch (style) {
            case MINING -> {
                put(0, y + 1, -4, FURNACE);
                put(1, y + 1, -4, STONECUTTER);
                for (int x : new int[]{-3, 3}) for (int i = 1; i <= 3; i++) put(x, y + i, -4, SPRUCE_LOG);
                for (int x = -3; x <= 3; x++) put(x, y + 4, -4, DARK_OAK_PLANKS);
            }
            case FOREST -> {
                for (int x : new int[]{-4, 4}) {
                    put(x, y, 3, GRASS_BLOCK);
                    tree(x, y + 1, 3);
                }
                put(1, y + 1, -4, COMPOSTER);
            }
            case OCEAN -> {
                put(1, y + 1, -4, BARREL);
                for (int i = 1; i <= 5; i++) put(4, y + i, 3, OAK_LOG);
                for (int i = 3; i <= 5; i++) for (int x = 5; x <= 6; x++)
                    put(x, y + i, 3, i == 4 ? LIGHT_BLUE_WOOL : WHITE_WOOL);
            }
            default -> { }
        }
    }
}
