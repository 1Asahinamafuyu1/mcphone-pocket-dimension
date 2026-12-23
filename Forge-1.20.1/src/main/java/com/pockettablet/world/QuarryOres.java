package com.pockettablet.world;

import com.pockettablet.PocketTabletMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.*;

/** Snapshot the server's resolved block tags once. Generation never touches the registry or shared RNGs. */
public final class QuarryOres {
    private record Ore(BlockState state, int weight, int size) {}
    private record Layer(Block rock, int low, int high, int attempts, List<Ore> palette, int weight) {}
    private final List<Layer> layers;

    private QuarryOres(List<Layer> layers) { this.layers = List.copyOf(layers); }

    private static Layer layer(Block rock, int low, int high, int attempts, List<Ore> palette) {
        return new Layer(rock, low, high, attempts, List.copyOf(palette), palette.stream().mapToInt(Ore::weight).sum());
    }

    private static void base(List<Ore> ores, Block block, int weight, int size) {
        ores.add(new Ore(block.defaultBlockState(),weight,size));
    }

    public static QuarryOres scan(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Scan quarry ores on the server thread");
        var stone = new ArrayList<Ore>();
        var deep = new ArrayList<Ore>();
        var nether = new ArrayList<Ore>();
        var end = new ArrayList<Ore>();
        base(stone, Blocks.COAL_ORE, 36, 11);
        base(stone, Blocks.IRON_ORE, 28, 8);
        base(stone, Blocks.COPPER_ORE, 24, 9);
        base(stone, Blocks.GOLD_ORE, 5, 5);
        base(stone, Blocks.LAPIS_ORE, 4, 5);
        base(stone, Blocks.REDSTONE_ORE, 6, 7);
        base(stone, Blocks.EMERALD_ORE, 1, 2);
        base(stone, Blocks.DIAMOND_ORE, 1, 2);
        base(deep, Blocks.DEEPSLATE_COAL_ORE, 6, 6);
        base(deep, Blocks.DEEPSLATE_IRON_ORE, 30, 8);
        base(deep, Blocks.DEEPSLATE_COPPER_ORE, 8, 7);
        base(deep, Blocks.DEEPSLATE_GOLD_ORE, 12, 6);
        base(deep, Blocks.DEEPSLATE_LAPIS_ORE, 10, 5);
        base(deep, Blocks.DEEPSLATE_REDSTONE_ORE, 22, 8);
        base(deep, Blocks.DEEPSLATE_EMERALD_ORE, 1, 2);
        base(deep, Blocks.DEEPSLATE_DIAMOND_ORE, 5, 4);
        base(nether, Blocks.NETHER_QUARTZ_ORE, 38, 9);
        base(nether, Blocks.NETHER_GOLD_ORE, 12, 6);
        base(nether, Blocks.ANCIENT_DEBRIS, 1, 2);

        var registry = server.registryAccess().registryOrThrow(Registries.BLOCK);
        var tagged = new TreeMap<String,Block>();
        registry.getTags().forEach(pair -> {
            var key = pair.getFirst().location();
            if (!key.getNamespace().equals("forge") || !(key.getPath().equals("ores") || key.getPath().startsWith("ores/"))) return;
            for (var holder : pair.getSecond()) {
                var id = registry.getKey(holder.value());
                if (id != null && !id.getNamespace().equals("minecraft")) tagged.put(id.toString(),holder.value());
            }
        });
        var accepted = new ArrayList<String>();
        tagged.forEach((id,block) -> {
            try {
                BlockState state = block.defaultBlockState();
                var air = EmptyBlockGetter.INSTANCE;
                String path = id.substring(id.indexOf(':')+1);
                if (state.isAir() || state.hasBlockEntity() || block instanceof EntityBlock || block instanceof FallingBlock
                        || block instanceof TntBlock || block instanceof InfestedBlock || !state.getFluidState().isEmpty()
                        || !state.isCollisionShapeFullBlock(air,BlockPos.ZERO) || !(state.getDestroySpeed(air,BlockPos.ZERO)>0)
                        || path.matches(".*(spawn|explosive|infested|trap|portal|storage_block|raw_block|bomb|unstable).*")) return;
                Set<String> ground = new HashSet<>();
                state.getTags().forEach(tag -> {
                    var key = tag.location();
                    if (key.getNamespace().equals("forge")) ground.add(key.getPath());
                });
                boolean rare = path.matches(".*(dense|rich|diamond|emerald|netherite|debris|allthemodium|vibranium|unobtainium|rare).*" );
                var ore = new Ore(state,rare ? 1 : path.contains("poor") ? 5 : 4,rare ? 2 : 5);
                if (ground.contains("ores_in_ground/end_stone") || path.matches(".*(?:^|_)(end|endstone|ender)_.*")) end.add(ore);
                else if (ground.contains("ores_in_ground/netherrack") || path.contains("nether")) nether.add(ore);
                else if (ground.contains("ores_in_ground/deepslate") || path.contains("deepslate")) deep.add(ore);
                else stone.add(ore);
                accepted.add(id);
            } catch (RuntimeException ex) {
                PocketTabletMod.LOGGER.warn("Skipping context-dependent quarry ore {}",id,ex);
            }
        });
        PocketTabletMod.LOGGER.info("Quarry: accepted {}/{} modded forge:ores blocks: {}",accepted.size(),tagged.size(),accepted);
        return new QuarryOres(List.of(layer(Blocks.STONE,96,251,67,stone),layer(Blocks.DEEPSLATE,0,95,48,deep),
                layer(Blocks.NETHERRACK,-40,-1,13,nether),layer(Blocks.END_STONE,-63,-41,5,end)));
    }

    public void place(ChunkAccess chunk, long seed) {
        var cp = chunk.getPos();
        var random = new SplittableRandom(seed ^ (cp.x * 341873128712L) ^ (cp.z * 132897987541L));
        var at = new BlockPos.MutableBlockPos();
        for (Layer layer : layers) {
            if (layer.weight == 0) continue;
            for (int i=0; i<layer.attempts; i++) {
                // Empty rolls prevent a lone rare End ore from filling the entire End stratum.
                int roll = random.nextInt(Math.max(layer.weight,32));
                if (roll >= layer.weight) continue;
                int x=random.nextInt(16), y=random.nextInt(layer.low,layer.high+1), z=random.nextInt(16);
                for (Ore ore : layer.palette) {
                    if ((roll-=ore.weight)>=0) continue;
                    int length=random.nextInt(1+ore.size/2,ore.size+1);
                    for (int n=0; n<length; n++) {
                        at.set(cp.getMinBlockX()+x,y,cp.getMinBlockZ()+z);
                        if (chunk.getBlockState(at).is(layer.rock)) chunk.setBlockState(at,ore.state,false);
                        switch(random.nextInt(6)) {
                            case 0 -> x++; case 1 -> x--; case 2 -> y++; case 3 -> y--; case 4 -> z++; default -> z--;
                        }
                        if(x<0 || x>15 || z<0 || z>15 || y<layer.low || y>layer.high) break;
                    }
                    break;
                }
            }
        }
    }
}
