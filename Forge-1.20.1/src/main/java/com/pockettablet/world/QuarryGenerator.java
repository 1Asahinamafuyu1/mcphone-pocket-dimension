package com.pockettablet.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import java.util.concurrent.*;

/** Runtime-only generator. Rebuilt from the template ID, not a saved world stem. */
final class QuarryGenerator extends FlatLevelSource {
    private final QuarryOres ores;
    private final long seed;
    private final BlockState[] column=new BlockState[384];
    QuarryGenerator(FlatLevelSource base,QuarryOres ores,long seed) {
        super(base.settings()); this.ores=ores; this.seed=seed;
        for(int y=-64;y<320;y++) column[y+64]=(y==-64?Blocks.BEDROCK:y<-40?Blocks.END_STONE:
                y<0?Blocks.NETHERRACK:y<96?Blocks.DEEPSLATE:y<252?Blocks.STONE:
                y<255?Blocks.DIRT:y==255?Blocks.GRASS_BLOCK:Blocks.AIR).defaultBlockState();
    }
    static boolean inside(int x,int z){return x>=-160 && x<160 && z>=-160 && z<160;}
    @Override public int getSpawnHeight(LevelHeightAccessor level){return 256;}
    @Override public int getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor level,RandomState state){
        return inside(x,z)?256:-64;
    }
    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor level,RandomState state){
        return new NoiseColumn(-64,inside(x,z)?column.clone():new BlockState[0]);
    }
    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor,Blender blender,RandomState state,StructureManager structures,ChunkAccess chunk){
        int x=chunk.getPos().getMinBlockX(),z=chunk.getPos().getMinBlockZ();
        if(inside(x,z)) {
            BlockPos.MutableBlockPos p=new BlockPos.MutableBlockPos();
            for(int y=-64;y<256;y++) for(int a=x;a<x+16;a++) for(int b=z;b<z+16;b++)
                chunk.setBlockState(p.set(a,y,b),column[y+64],false);
            ores.place(chunk,seed);
            Heightmap.primeHeightmaps(chunk,java.util.EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG,Heightmap.Types.WORLD_SURFACE_WG));
        }
        return CompletableFuture.completedFuture(chunk);
    }
    @Override public void applyBiomeDecoration(WorldGenLevel level,ChunkAccess chunk,StructureManager manager) {}
}
