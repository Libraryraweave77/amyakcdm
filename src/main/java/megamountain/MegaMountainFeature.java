package megamountain;

import java.util.ArrayList;
import java.util.List;
import megamountain.shape.Mountain;
import megamountain.shape.Mountains;
import megamountain.shape.Noise;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

public class MegaMountainFeature extends Feature<NoneFeatureConfiguration> {
   private static final ResourceKey<LootTable> SHELTER_LOOT = ResourceKey.create(
      Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("megamountain", "chests/shelter")
   );
   private static final ResourceKey<LootTable> CAMP_LOOT = ResourceKey.create(
      Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("megamountain", "chests/camp")
   );
   private static final ResourceKey<LootTable> BASE_LOOT = ResourceKey.create(
      Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("megamountain", "chests/base_camp")
   );
   private static final ResourceKey<LootTable> KIT_LOOT = ResourceKey.create(
      Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("megamountain", "chests/kit")
   );
   private static final ResourceKey<LootTable> SUMMIT_LOOT = ResourceKey.create(
      Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("megamountain", "chests/summit")
   );
   private static final ResourceKey<LootTable> FACE_LOOT = ResourceKey.create(
      Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("megamountain", "chests/face_cache")
   );
   private static final Types[] HEIGHTMAPS = new Types[]{
      Types.WORLD_SURFACE_WG, Types.OCEAN_FLOOR_WG, Types.WORLD_SURFACE, Types.OCEAN_FLOOR, Types.MOTION_BLOCKING, Types.MOTION_BLOCKING_NO_LEAVES
   };
   private static final BlockState STONE = Blocks.STONE.defaultBlockState();
   private static final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
   private static final BlockState TUFF = Blocks.TUFF.defaultBlockState();
   private static final BlockState DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
   private static final BlockState DIORITE = Blocks.DIORITE.defaultBlockState();
   private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
   private static final BlockState SANDSTONE = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
   private static final BlockState YELLOW = Blocks.YELLOW_TERRACOTTA.defaultBlockState();
   private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
   private static final BlockState POWDER = Blocks.POWDER_SNOW.defaultBlockState();
   private static final BlockState PACKED = Blocks.PACKED_ICE.defaultBlockState();
   private static final BlockState BLUE = Blocks.BLUE_ICE.defaultBlockState();
   private static final BlockState GRAVEL = Blocks.GRAVEL.defaultBlockState();
   private static final BlockState COBBLE = Blocks.COBBLESTONE.defaultBlockState();
   private static final BlockState MOSSY = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
   private static final BlockState COARSE = Blocks.COARSE_DIRT.defaultBlockState();
   private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
   private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
   private static final BlockState PODZOL = Blocks.PODZOL.defaultBlockState();
   private static final BlockState PATH = Blocks.DIRT_PATH.defaultBlockState();
   private static final BlockState FENCE = Blocks.SPRUCE_FENCE.defaultBlockState();
   private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
   private static final BlockState AIR = Blocks.AIR.defaultBlockState();
   private static final BlockState[] ORES = new BlockState[]{
      Blocks.COAL_ORE.defaultBlockState(),
      Blocks.COAL_ORE.defaultBlockState(),
      Blocks.IRON_ORE.defaultBlockState(),
      Blocks.IRON_ORE.defaultBlockState(),
      Blocks.COPPER_ORE.defaultBlockState(),
      Blocks.EMERALD_ORE.defaultBlockState(),
      Blocks.GOLD_ORE.defaultBlockState(),
      Blocks.COAL_ORE.defaultBlockState()
   };
   private static final BlockState[][] STRATA = new BlockState[][]{
      {STONE, STONE, ANDESITE, STONE, TUFF, STONE, DEEPSLATE, ANDESITE, STONE, DIORITE, STONE, CALCITE},
      {
            DEEPSLATE,
            DEEPSLATE,
            Blocks.BASALT.defaultBlockState(),
            Blocks.SMOOTH_BASALT.defaultBlockState(),
            DEEPSLATE,
            TUFF,
            Blocks.BLACKSTONE.defaultBlockState(),
            Blocks.BASALT.defaultBlockState(),
            DEEPSLATE,
            Blocks.SMOOTH_BASALT.defaultBlockState(),
            DEEPSLATE,
            ANDESITE
      },
      {
            CALCITE,
            DIORITE,
            CALCITE,
            Blocks.STONE.defaultBlockState(),
            CALCITE,
            TUFF,
            DIORITE,
            CALCITE,
            ANDESITE,
            CALCITE,
            DIORITE,
            Blocks.SMOOTH_QUARTZ.defaultBlockState()
      },
      {
            Blocks.TERRACOTTA.defaultBlockState(),
            Blocks.ORANGE_TERRACOTTA.defaultBlockState(),
            Blocks.RED_SANDSTONE.defaultBlockState(),
            Blocks.BROWN_TERRACOTTA.defaultBlockState(),
            Blocks.TERRACOTTA.defaultBlockState(),
            Blocks.SANDSTONE.defaultBlockState(),
            Blocks.WHITE_TERRACOTTA.defaultBlockState(),
            Blocks.ORANGE_TERRACOTTA.defaultBlockState(),
            Blocks.RED_TERRACOTTA.defaultBlockState(),
            Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState(),
            Blocks.TERRACOTTA.defaultBlockState(),
            Blocks.YELLOW_TERRACOTTA.defaultBlockState()
      },
      {
            Blocks.BASALT.defaultBlockState(),
            Blocks.SMOOTH_BASALT.defaultBlockState(),
            Blocks.BLACKSTONE.defaultBlockState(),
            TUFF,
            Blocks.BASALT.defaultBlockState(),
            DEEPSLATE,
            Blocks.SMOOTH_BASALT.defaultBlockState(),
            TUFF,
            Blocks.BLACKSTONE.defaultBlockState(),
            Blocks.BASALT.defaultBlockState(),
            TUFF,
            Blocks.SMOOTH_BASALT.defaultBlockState()
      }
   };
   private static final BlockState[][] BAND = new BlockState[][]{
      {SANDSTONE, YELLOW},
      {CALCITE, Blocks.WHITE_TERRACOTTA.defaultBlockState()},
      {TUFF, ANDESITE},
      {Blocks.WHITE_TERRACOTTA.defaultBlockState(), Blocks.RED_TERRACOTTA.defaultBlockState()},
      {TUFF, Blocks.RED_TERRACOTTA.defaultBlockState()}
   };
   private static final BlockState BLACKSTONE = Blocks.BLACKSTONE.defaultBlockState();
   private static final BlockState MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();
   private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
   private static final BlockState WATER = Blocks.WATER.defaultBlockState();
   private static final BlockState ICE = Blocks.ICE.defaultBlockState();
   private static final BlockState SPRUCE_LOG = Blocks.SPRUCE_LOG.defaultBlockState();
   private static final BlockState SPRUCE_LEAVES = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, Boolean.valueOf(true));
   private static final BlockState SHORT_GRASS = Blocks.SHORT_GRASS.defaultBlockState();
   private static final BlockState[] FLOWERS = new BlockState[]{
      Blocks.DANDELION.defaultBlockState(),
      Blocks.CORNFLOWER.defaultBlockState(),
      Blocks.AZURE_BLUET.defaultBlockState(),
      Blocks.OXEYE_DAISY.defaultBlockState(),
      Blocks.POPPY.defaultBlockState(),
      Blocks.ALLIUM.defaultBlockState()
   };
   private static final BlockState[] PRAYER_FLAGS = new BlockState[]{
      Blocks.BLUE_WOOL.defaultBlockState(),
      Blocks.WHITE_WOOL.defaultBlockState(),
      Blocks.RED_WOOL.defaultBlockState(),
      Blocks.GREEN_WOOL.defaultBlockState(),
      Blocks.YELLOW_WOOL.defaultBlockState()
   };
   private static final int[][] DIRS = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

   public MegaMountainFeature() {
      super(NoneFeatureConfiguration.CODEC);
   }

   private static BlockState rock(Mountain m, int y) {
      double fr = (double)(y - 48) / m.H;
      BlockState[] strata = STRATA[m.palette];
      return fr > 0.735 && fr < 0.765
         ? BAND[m.palette][Math.floorMod(y, 4) == 0 ? 1 : 0]
         : strata[(int)Math.floorMod(Noise.hash(m.seed + 90L, Math.floorDiv(y, 7), 0), (long)strata.length)];
   }

   private static int snowline(Mountain m, int x, int z) {
      return 250 + m.snowOffset + (int)(Noise.perlin(m.seed + 17L, (double)x / 60.0, (double)z / 60.0) * 28.0);
   }

   private static int vegline(Mountain m, int x, int z) {
      return 165 + m.snowOffset / 2 + (int)(Noise.perlin(m.seed + 18L, (double)x / 50.0, (double)z / 50.0) * 22.0);
   }

   private static BlockState iceBlock(long h, int y) {
      return ((h >>> 12 ^ (long)y * 2654435761L) >>> 7 & 7L) < 5L ? BLUE : PACKED;
   }

   @Override
   public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
      WorldGenLevel level = ctx.level();
      ChunkPos cp = new ChunkPos(ctx.origin());
      int x0 = cp.getMinBlockX();
      int z0 = cp.getMinBlockZ();
      int minBuild = level.getMinBuildHeight();
      int maxBuild = level.getMaxBuildHeight();
      Mountain m = Mountains.at(level.getSeed(), x0 + 8, z0 + 8, maxBuild, Config.params());
      if (m == null) {
         return false;
      } else {
         ChunkAccess chunk = level.getChunk(cp.x, cp.z);
         LevelChunkSection[] sections = chunk.getSections();
         Heightmap[] heightmaps = new Heightmap[HEIGHTMAPS.length];

         for (int i = 0; i < heightmaps.length; i++) {
            heightmaps[i] = chunk.getOrCreateHeightmapUnprimed(HEIGHTMAPS[i]);
         }

         List<Mountain.Cave> caves = new ArrayList<>();

         for (Mountain.Cave cave : m.caves()) {
            int reach = cave.len() + 8;
            if (cave.x() + reach >= x0 && cave.x() - reach <= x0 + 15 && cave.z() + reach >= z0 && cave.z() - reach <= z0 + 15) {
               caves.add(cave);
            }
         }

         Mountain.Col[][] grid = new Mountain.Col[18][18];

         for (int i = 0; i < 18; i++) {
            for (int j = 0; j < 18; j++) {
               Mountain.Col c = grid[i][j] = new Mountain.Col();
               m.column(x0 - 1 + i, z0 - 1 + j, c);
               if (c.top > maxBuild - 4) {
                  c.top = maxBuild - 4;
               }
            }
         }

         boolean any = false;
         boolean[][] built = new boolean[16][16];

         for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
               Mountain.Col c = grid[lx + 1][lz + 1];
               if (c.inside) {
                  int floor = chunk.getHeight(Types.OCEAN_FLOOR_WG, lx, lz);
                  int top = c.top;
                  if (top > floor) {
                     any = true;
                     built[lx][lz] = true;
                     int x = x0 + lx;
                     int z = z0 + lz;
                     int slope = 0;
                     int drop = 0;

                     for (int[] d : DIRS) {
                        int nt = grid[lx + 1 + d[0]][lz + 1 + d[1]].top;
                        slope = Math.max(slope, Math.abs(nt - top));
                        drop = Math.max(drop, top - nt);
                     }

                     long h = Noise.hash(m.seed + 11L, x, z);
                     int r100 = (int)((h >>> 8) % 100L);
                     int snowline = snowline(m, x, z);
                     int vegline = vegline(m, x, z);
                     int warp = (int)(Noise.perlin(m.seed + 16L, (double)x / 90.0, (double)z / 90.0) * 12.0 + m.strataShift(x, z));
                     double fr = (double)(top - 48) / m.H;
                     BlockState exposed = rock(m, top + warp);
                     int iceD = 0;
                     BlockState topS;
                     BlockState subS;
                     int subDepth;
                     if (c.water > 0) {
                        topS = GRAVEL;
                        subS = STONE;
                        subDepth = 2;
                     } else if (top < 63) {
                        topS = GRAVEL;
                        subS = STONE;
                        subDepth = 2;
                     } else if (c.ice > 0) {
                        topS = SNOW;
                        subS = PACKED;
                        subDepth = 1;
                        iceD = Math.max(c.ice, Math.min(drop + 1, 48));
                     } else if (c.camp < 0 && !c.trail) {
                        if (c.glacier) {
                           if (c.crev > 0) {
                              topS = r100 < 50 ? BLUE : PACKED;
                              subS = BLUE;
                              subDepth = 5;
                           } else if (c.serac) {
                              topS = r100 < 40 ? BLUE : PACKED;
                              subS = PACKED;
                              subDepth = 14;
                           } else {
                              topS = r100 < 3 ? POWDER : SNOW;
                              subS = PACKED;
                              subDepth = 10;
                           }
                        } else if (c.sect == 4 && c.td < 4.5) {
                           topS = SNOW;
                           subS = PACKED;
                           subDepth = 3;
                        } else if (c.sect != 0 && c.sect != 1 && c.td < 10.0) {
                           topS = r100 < 20 ? GRAVEL : exposed;
                           subS = exposed;
                           subDepth = 1;
                        } else if (slope >= 3) {
                           if (r100 == 0) {
                              topS = ORES[(int)(h >>> 20 & 7L)];
                           } else if (fr > 0.8 && r100 < 18) {
                              topS = PACKED;
                           } else {
                              topS = exposed;
                           }

                           subS = exposed;
                           subDepth = 1;
                           if (drop >= 4 && top > 140 && Noise.perlin(m.seed + 23L, (double)x / 4.0, (double)z / 4.0) > 0.42) {
                              topS = PACKED;
                              iceD = Math.min(drop, 24);
                           }
                        } else if (top > snowline) {
                           boolean yellowBand = fr > 0.735 && fr < 0.765;
                           if ((slope != 2 || r100 >= 45) && (!yellowBand || r100 >= 60)) {
                              topS = slope <= 1 && fr > 0.3 && r100 >= 97 ? POWDER : SNOW;
                           } else {
                              topS = exposed;
                           }

                           subS = topS == exposed ? exposed : SNOW;
                           subDepth = 3;
                        } else if (top > vegline) {
                           if (top > snowline - 25 && r100 % 3 == 0) {
                              topS = SNOW;
                           } else if (slope == 2) {
                              topS = r100 < 50 ? exposed : COBBLE;
                           } else {
                              topS = r100 < 35 ? GRAVEL : (r100 < 70 ? exposed : (r100 < 85 ? COARSE : (r100 < 93 ? COBBLE : MOSSY)));
                           }

                           subS = STONE;
                           subDepth = 2;
                        } else {
                           if (slope == 2) {
                              topS = r100 < 50 ? exposed : COARSE;
                           } else {
                              topS = r100 < 8 ? COARSE : (r100 < 14 ? PODZOL : GRASS);
                           }

                           subS = topS == exposed ? exposed : DIRT;
                           subDepth = 4;
                        }
                     } else if (c.crev > 0) {
                        topS = BLUE;
                        subS = BLUE;
                        subDepth = 4;
                     } else if (c.glacier) {
                        topS = SNOW;
                        subS = PACKED;
                        subDepth = 10;
                     } else if (c.sect == 4) {
                        topS = SNOW;
                        subS = PACKED;
                        subDepth = 3;
                     } else if (c.sect == 2 || c.sect == 5) {
                        topS = r100 < 35 ? GRAVEL : exposed;
                        subS = exposed;
                        subDepth = 1;
                     } else if (top > snowline) {
                        topS = SNOW;
                        subS = exposed;
                        subDepth = 1;
                     } else if (top > vegline) {
                        topS = r100 < 50 ? GRAVEL : COBBLE;
                        subS = STONE;
                        subDepth = 2;
                     } else {
                        topS = c.trail ? PATH : COARSE;
                        subS = DIRT;
                        subDepth = 3;
                     }

                     if (m.archetype == 6 && c.camp < 0) {
                        if (!c.vent && c.lava <= 0) {
                           if (c.hot) {
                              topS = r100 < 6 ? MAGMA : (r100 < 45 ? BLACKSTONE : (r100 < 75 ? exposed : TUFF));
                              subS = exposed;
                              subDepth = 2;
                              iceD = 0;
                           } else if (top > vegline && !c.trail) {
                              if (topS == COBBLE || topS == MOSSY || topS == COARSE || topS == exposed && slope <= 2 && r100 % 2 == 0) {
                                 topS = r100 < 80 ? GRAVEL : TUFF;
                              }

                              subS = subS == STONE ? exposed : subS;
                           }
                        } else {
                           topS = !c.vent && r100 >= 40 ? BLACKSTONE : MAGMA;
                           subS = BLACKSTONE;
                           subDepth = 4;
                           iceD = 0;
                        }
                     }

                     int from = Math.max(floor + 1, minBuild);
                     int band = Integer.MIN_VALUE;
                     BlockState bandRock = STONE;

                     for (int y = from; y <= top; y++) {
                        int depth = top - y;
                        BlockState s;
                        if (depth == 0) {
                           s = topS;
                        } else if (depth <= iceD) {
                           s = iceBlock(h, y);
                        } else if (depth < subDepth) {
                           s = subS;
                        } else {
                           int b = Math.floorDiv(y + warp, 7);
                           if (b != band || (double)(y + warp - 48) / m.H > 0.73) {
                              band = b;
                              bandRock = rock(m, y + warp);
                           }

                           s = bandRock;
                        }

                        sections[chunk.getSectionIndex(y)].setBlockState(lx, y & 15, lz, s, false);
                     }

                     for (Heightmap hm : heightmaps) {
                        hm.update(lx, top, lz, topS);
                     }

                     if (c.water > 0 && top < c.water) {
                        for (int y = top + 1; y < c.water; y++) {
                           put(chunk, sections, null, lx, y, lz, WATER, maxBuild);
                        }

                        put(chunk, sections, heightmaps, lx, c.water, lz, c.frozen ? ICE : WATER, maxBuild);
                     }

                     if (c.lava > top) {
                        for (int y = top + 1; y <= c.lava; y++) {
                           put(chunk, sections, y == c.lava ? heightmaps : null, lx, y, lz, LAVA, maxBuild);
                        }
                     }

                     if (topS == GRASS && c.camp < 0 && !c.trail && slope <= 1 && r100 >= 70 && top + 1 < maxBuild) {
                        put(chunk, sections, null, lx, top + 1, lz, r100 >= 90 ? FLOWERS[(int)((h >>> 24) % (long)FLOWERS.length)] : SHORT_GRASS, maxBuild);
                     }

                     for (Mountain.Cave cavex : caves) {
                        int floorY = cavex.floor(x, z);
                        if (floorY != Integer.MIN_VALUE && c.crev <= 0 && !c.routeCell() && top >= floorY) {
                           int room = cavex.headroom(x, z);
                           boolean open = top <= floorY + room;

                           for (int y = Math.min(top, floorY + room); y > floorY; y--) {
                              put(chunk, sections, open ? heightmaps : null, lx, y, lz, AIR, maxBuild);
                           }

                           put(
                              chunk,
                              sections,
                              null,
                              lx,
                              floorY,
                              lz,
                              c.glacier ? (r100 < 30 ? SNOW : PACKED) : (r100 < 35 ? GRAVEL : (r100 < 55 ? COBBLE : exposed)),
                              maxBuild
                           );
                        }
                     }

                     if (c.crev > 0) {
                        if (c.lid) {
                           put(chunk, sections, null, lx, c.lidY, lz, POWDER, maxBuild);
                        } else if (c.trail && c.td <= 0.9 && c.ti >= 0 && (m.archetype != 9 || c.ti < m.camps.get(1).idx())) {
                           int a = Math.max(0, c.ti - 2);
                           int b = Math.min(m.n - 1, c.ti + 2);
                           boolean alongX = Math.abs(m.px[b] - m.px[a]) > Math.abs(m.pz[b] - m.pz[a]);
                           put(
                              chunk,
                              sections,
                              null,
                              lx,
                              c.lidY,
                              lz,
                              ModBlocks.CREVASSE_LADDER
                                 .get()
                                 .defaultBlockState()
                                 .setValue(LadderBridgeBlock.AXIS, alongX ? Axis.X : Axis.Z)
                                 .setValue(LadderBridgeBlock.FIXED, Boolean.valueOf(true)),
                              maxBuild
                           );
                        }
                     } else if (!c.trail && c.camp < 0 && c.ti >= m.ridgeStart && c.td > 1.5 && c.td <= 4.3 && c.side * m.leeSign > 0.0) {
                        int crestY = m.ty[c.ti];
                        if (crestY - top >= 3 && crestY > snowline && Noise.perlin(m.seed + 21L, (double)c.ti / 18.0, 0.5) > -0.25) {
                           put(chunk, sections, null, lx, crestY, lz, POWDER, maxBuild);
                        }
                     }
                  }
               }
            }
         }

         if (!any) {
            return false;
         } else {
            paintBiomes(level, chunk, sections, grid, built, x0, z0);
            decorate(new MegaMountainFeature.Paint(m, chunk, sections, heightmaps, grid, built, x0, z0, minBuild, maxBuild));

            for (Mountain.Camp camp : m.camps) {
               if (near(camp.x(), camp.z(), x0, z0, 12)) {
                  buildCamp(level, cp, m, camp, ctx.random());
               }
            }

            for (Mountain.Camp campx : m.faceCamps) {
               if (near(campx.x(), campx.z(), x0, z0, 12)) {
                  buildFaceCamp(level, cp, m, campx, ctx.random());
               }
            }

            for (Mountain.Section sec : m.sections) {
               if (sec.x() != Integer.MIN_VALUE && near(sec.x(), sec.z(), x0, z0, 2)) {
                  buildSectionSign(level, cp, sec);
               }
            }

            for (Mountain.Cairn cairn : m.cairns) {
               if (near(cairn.x(), cairn.z(), x0, z0, 6)) {
                  buildCairn(level, cp, m, cairn);
               }
            }

            for (Mountain.Cave cavexx : caves) {
               furnishCave(level, cp, m, cavexx);
            }

            return true;
         }
      }
   }

   private static boolean near(int x, int z, int x0, int z0, int r) {
      return x + r >= x0 && x - r <= x0 + 15 && z + r >= z0 && z - r <= z0 + 15;
   }

   private static boolean nearCave(Mountain m, int x, int z, int margin) {
      for (Mountain.Cave cv : m.caves()) {
         if (Math.hypot((double)(cv.chamberX() - x), (double)(cv.chamberZ() - z)) < (double)(margin + 4)
            || Math.hypot((double)(cv.x() - x), (double)(cv.z() - z)) < (double)margin) {
            return true;
         }
      }

      return false;
   }

   private static boolean site(Mountain m, Mountain.Col c, int x, int z, double minTd) {
      return !c.glacier && ice(m, c, x, z, minTd);
   }

   private static boolean ice(Mountain m, Mountain.Col c, int x, int z, double minTd) {
      return c.inside && c.crev == 0 && !c.trail && c.camp < 0 && !c.face && c.water == 0 && c.td >= minTd && c.sect == 0 && !nearCave(m, x, z, 8);
   }

   private static void decorate(MegaMountainFeature.Paint p) {
      Mountain m = p.m;
      Mountain.Col c = p.c;
      Mountain.Col c2 = p.c2;

      for (int gx = Math.floorDiv(p.x0 - 3, 6); gx <= Math.floorDiv(p.x0 + 18, 6); gx++) {
         for (int gz = Math.floorDiv(p.z0 - 3, 6); gz <= Math.floorDiv(p.z0 + 18, 6); gz++) {
            long h = Noise.hash(m.seed + 41L, gx, gz);
            int ox = gx * 6 + (int)((h >>> 8) % 6L);
            int oz = gz * 6 + (int)((h >>> 16) % 6L);
            if (ox >= p.x0 - 3 && ox <= p.x0 + 18 && oz >= p.z0 - 3 && oz <= p.z0 + 18) {
               m.column(ox, oz, c);
               int veg = vegline(m, ox, oz);
               if (c.top >= 66
                  && c.top <= veg + 10
                  && site(m, c, ox, oz, 6.0)
                  && !((double)(h & 255L) / 256.0 >= 0.3 * Math.min(1.0, (double)(veg + 10 - c.top) / 90.0))) {
                  int top = c.top;
                  boolean flat = true;

                  for (int[] d : DIRS) {
                     m.column(ox + d[0] * 2, oz + d[1] * 2, c2);
                     flat &= Math.abs(c2.top - top) <= 2 && c2.inside;
                  }

                  if (flat) {
                     int th = 4 + (int)((h >>> 28) % 3L);

                     for (int y = 1; y <= th; y++) {
                        p.set(ox, top + y, oz, SPRUCE_LOG);
                     }

                     for (int dy = 2; dy <= th + 1; dy++) {
                        int r = dy > th ? 0 : (dy >= th - 1 ? 1 : 2);

                        for (int ax = -r; ax <= r; ax++) {
                           for (int az = -r; az <= r; az++) {
                              if (Math.abs(ax) + Math.abs(az) <= r + (r == 2 ? 1 : 0) && (ax != 0 || az != 0 || dy > th)) {
                                 int x = ox + ax;
                                 int z = oz + az;
                                 if (p.ok(x, z) && top + dy > p.top(x, z)) {
                                    p.set(x, top + dy, z, SPRUCE_LEAVES);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      for (int gx = Math.floorDiv(p.x0 - 5, 9); gx <= Math.floorDiv(p.x0 + 20, 9); gx++) {
         for (int gzx = Math.floorDiv(p.z0 - 5, 9); gzx <= Math.floorDiv(p.z0 + 20, 9); gzx++) {
            long h = Noise.hash(m.seed + 42L, gx, gzx);
            double frac = (double)(h & 255L) / 256.0;
            if (!(frac >= 0.35)) {
               int ox = gx * 9 + (int)((h >>> 8) % 9L);
               int oz = gzx * 9 + (int)((h >>> 16) % 9L);
               if (ox >= p.x0 - 5 && ox <= p.x0 + 20 && oz >= p.z0 - 5 && oz <= p.z0 + 20) {
                  m.column(ox, oz, c);
                  if (c.top >= 66 && c.top <= snowline(m, ox, oz) + 80 && site(m, c, ox, oz, 7.0)) {
                     if (frac >= 0.08) {
                        boolean edge = false;

                        for (int[] d : DIRS) {
                           m.column(ox + d[0] * 14, oz + d[1] * 14, c2);
                           edge |= c2.glacier;
                        }

                        if (!edge) {
                           continue;
                        }
                     }

                     double u = (double)(h >>> 16 & 255L) / 256.0;
                     double rx = 1.5 + 2.2 * u * u;
                     double rz = rx * (0.75 + 0.5 * (double)(h >>> 24 & 255L) / 256.0);
                     double ry = rx * 0.7;
                     double cy = (double)c.top + ry * 0.3;
                     int top = c.top;
                     int veg = vegline(m, ox, oz);
                     int rr = (int)Math.ceil(Math.max(rx, rz)) + 1;

                     for (int x = ox - rr; x <= ox + rr; x++) {
                        for (int z = oz - rr; z <= oz + rr; z++) {
                           if (p.free(x, z)) {
                              for (int y = (int)Math.floor(cy - ry) - 1; y <= (int)Math.ceil(cy + ry); y++) {
                                 double dx = (double)(x - ox) / rx;
                                 double dy = ((double)y - cy) / ry;
                                 double dz = (double)(z - oz) / rz;
                                 long hh = Noise.hash((long)x * 31L + (long)y, z, (int)h);
                                 if (!(dx * dx + dy * dy + dz * dz + 0.3 * ((double)(hh & 7L) / 7.0 - 0.5) >= 1.0)) {
                                    int k = (int)((hh >>> 8) % 10L);
                                    p.set(x, y, z, k < 3 ? COBBLE : (k < 5 ? ANDESITE : (k < 8 ? rock(m, y) : (k == 8 ? (top < veg ? MOSSY : GRAVEL) : STONE))));
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      for (int gx = Math.floorDiv(p.x0 - 8, 24); gx <= Math.floorDiv(p.x0 + 23, 24); gx++) {
         for (int gzxx = Math.floorDiv(p.z0 - 8, 24); gzxx <= Math.floorDiv(p.z0 + 23, 24); gzxx++) {
            long h = Noise.hash(m.seed + 43L, gx, gzxx);
            if (!((double)(h & 255L) / 256.0 >= 0.55)) {
               int ox = gx * 24 + (int)((h >>> 8) % 24L);
               int oz = gzxx * 24 + (int)((h >>> 16) % 24L);
               if (ox >= p.x0 - 8 && ox <= p.x0 + 23 && oz >= p.z0 - 8 && oz <= p.z0 + 23) {
                  m.column(ox, oz, c);
                  if (c.top >= 180 && (!(c.k0 < 0.75) || !(c.kOther < 0.75)) && site(m, c, ox, oz, 9.0)) {
                     int top = c.top;
                     int hs = 7 + (int)((h >>> 24) % 12L);
                     int snow = snowline(m, ox, oz);
                     double rb = 2.2 + (double)(h >>> 32 & 7L) / 8.0 * 1.2;
                     double lx = ((double)(h >>> 40 & 255L) / 255.0 - 0.5) * 0.5;
                     double lz = ((double)(h >>> 48 & 255L) / 255.0 - 0.5) * 0.5;

                     for (int dy = -4; dy <= hs; dy++) {
                        double f = (double)Math.max(0, dy) / (double)hs;
                        double r = rb * Math.pow(1.0 - f, 0.75) + 0.55;
                        double sx = (double)ox + lx * (double)dy;
                        double sz = (double)oz + lz * (double)dy;
                        int reach = (int)Math.ceil(r) + 1;

                        for (int x = (int)sx - reach; x <= (int)sx + reach; x++) {
                           for (int zx = (int)sz - reach; zx <= (int)sz + reach; zx++) {
                              if (!(((double)x - sx) * ((double)x - sx) + ((double)zx - sz) * ((double)zx - sz) > r * r) && p.free(x, zx)) {
                                 int yx = top + dy;
                                 p.set(x, yx, zx, dy >= hs - 1 && top > snow ? SNOW : (((h >>> 3) + (long)yx) % 9L == 0L ? PACKED : rock(m, yx)));
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      for (int pass = 0; pass < 2; pass++) {
         int cell = pass == 0 ? 11 : 7;
         double chance = pass == 0 ? 0.28 : 0.16;

         for (int gx = Math.floorDiv(p.x0 - 8, cell); gx <= Math.floorDiv(p.x0 + 23, cell); gx++) {
            for (int gzxxx = Math.floorDiv(p.z0 - 8, cell); gzxxx <= Math.floorDiv(p.z0 + 23, cell); gzxxx++) {
               long h = Noise.hash(m.seed + 44L + (long)pass, gx, gzxxx);
               if (!((double)(h & 255L) / 256.0 >= chance)) {
                  int ox = gx * cell + (int)((h >>> 8) % (long)cell);
                  int oz = gzxxx * cell + (int)((h >>> 16) % (long)cell);
                  if (ox >= p.x0 - 8 && ox <= p.x0 + 23 && oz >= p.z0 - 8 && oz <= p.z0 + 23) {
                     m.column(ox, oz, c);
                     if ((pass == 0 ? c.serac : c.glacier && !c.serac && m.archetype != 9) && ice(m, c, ox, oz, pass == 0 ? 6.0 : 5.0)) {
                        double rb = pass == 0 ? 2.2 + (double)((h >>> 24) % 25L) / 10.0 : 1.0 + (double)((h >>> 24) % 9L) / 10.0;
                        int hs = pass == 0 ? 6 + (int)((h >>> 32) % 17L) : 4 + (int)((h >>> 32) % 7L);
                        iceTower(p, ox, oz, c.top, rb, hs, h, pass == 0 && rb >= 3.6 && (h >>> 40) % 3L == 0L);
                     }
                  }
               }
            }
         }
      }
   }

   private static void iceTower(MegaMountainFeature.Paint p, int ox, int oz, int base, double rb, int hs, long h, boolean arch) {
      double lx = ((double)(h >>> 20 & 7L) - 3.5) * 0.09;
      double lz = ((double)(h >>> 24 & 7L) - 3.5) * 0.09;
      int reach = (int)Math.ceil(rb + 2.0 + (double)hs * 0.32);
      boolean alongX = (h & 256L) != 0L;

      for (int x = ox - reach; x <= ox + reach; x++) {
         for (int z = oz - reach; z <= oz + reach; z++) {
            if (p.free(x, z)) {
               for (int y = p.top(x, z) + 1; y <= base + hs; y++) {
                  int dy = Math.max(0, y - base);
                  double f = (double)dy / (double)hs;
                  double r = rb * (1.0 - 0.55 * f) + 0.7 * ((double)(Noise.hash((long)ox, dy / 3, (int)(h & 65535L)) & 7L) / 7.0 - 0.5);
                  if (f > 0.75) {
                     r *= 1.0 - 0.8 * (f - 0.75) / 0.25;
                  }

                  double sx = (double)ox + lx * (double)dy;
                  double sz = (double)oz + lz * (double)dy;
                  if (!(((double)x - sx) * ((double)x - sx) + ((double)z - sz) * ((double)z - sz) > r * r)
                     && (!arch || y < base + 1 || y > base + 3 || Math.abs(alongX ? z - oz : x - ox) > 1)) {
                     p.set(x, y, z, iceBlock(Noise.hash((long)x, 7, z), y));
                  }
               }
            }
         }
      }
   }

   private static void textSign(WorldGenLevel level, ChunkPos cp, int x, int y, int z, Component... lines) {
      if (x >> 4 == cp.x && z >> 4 == cp.z && y < level.getMaxBuildHeight()) {
         BlockPos pos = new BlockPos(x, y, z);
         level.setBlock(pos, Blocks.SPRUCE_SIGN.defaultBlockState(), 2);
         if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            SignText text = new SignText();

            for (int i = 0; i < Math.min(4, lines.length); i++) {
               text = text.setMessage(i, lines[i]);
            }

            RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            CompoundTag tag = new CompoundTag();
            SignText.DIRECT_CODEC.encodeStart(ops, text).result().ifPresent(t -> {
               tag.put("front_text", t);
               tag.put("back_text", t.copy());
            });
            sign.loadWithComponents(tag, level.registryAccess());
         }
      }
   }

   private static void buildSectionSign(WorldGenLevel level, ChunkPos cp, Mountain.Section s) {
      int h = (s.type() < 1 || s.type() > 4) && s.type() != 6 ? 5 : s.type();
      textSign(
         level,
         cp,
         s.x(),
         s.y() + 1,
         s.z(),
         Names.section(s),
         Component.translatable("sign.megamountain.altitude", s.y()),
         Component.translatable("sign.megamountain.hint." + h + ".1"),
         Component.translatable("sign.megamountain.hint." + h + ".2")
      );
   }

   private static void buildCairn(WorldGenLevel level, ChunkPos cp, Mountain m, Mountain.Cairn k) {
      Mountain.Col c = new Mountain.Col();
      int top = k.y() + 4;
      if (m.archetype == 9) {
         for (int y = k.y() + 1; y < top; y++) {
            setIn(level, cp, k.x(), y, k.z(), FENCE);
         }

         setIn(level, cp, k.x(), top, k.z(), PRAYER_FLAGS[2]);
      } else {
         for (int s = -3; s <= 3; s += 6) {
            int x = k.x() + k.ax() * s;
            int z = k.z() + k.az() * s;
            m.column(x, z, c);

            for (int y = c.top + 1; y <= top; y++) {
               setIn(level, cp, x, y, z, FENCE);
            }
         }

         for (int s = -2; s <= 2; s++) {
            setIn(level, cp, k.x() + k.ax() * s, top, k.z() + k.az() * s, PRAYER_FLAGS[s + 2]);
         }

         int cx = k.x() - k.ax() * 3 + k.az();
         int cz = k.z() - k.az() * 3 + k.ax();
         m.column(cx, cz, c);
         if (c.crev == 0 && !c.trail && Math.abs(c.top - k.y()) <= 3) {
            setIn(level, cp, cx, c.top + 1, cz, COBBLE);
            setIn(level, cp, cx, c.top + 2, cz, MOSSY);
            setIn(level, cp, cx, c.top + 3, cz, Blocks.COBBLESTONE_WALL.defaultBlockState());
         }
      }
   }

   private static void buildFaceCamp(WorldGenLevel level, ChunkPos cp, Mountain m, Mountain.Camp k, RandomSource random) {
      int x = k.x();
      int y = k.y();
      int z = k.z();
      if (k.type() == 5) {
         BlockPos pos = new BlockPos(x + 1, y + 1, z);
         if (pos.getX() >> 4 == cp.x && pos.getZ() >> 4 == cp.z) {
            level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), 2);
            RandomizableContainer.setBlockEntityLootTable(level, random, pos, FACE_LOOT);
         }

         for (int i = 1; i <= 2; i++) {
            setIn(level, cp, x, y + i, z - 2, FENCE);
         }

         setIn(level, cp, x, y + 3, z - 2, LANTERN);
         textSign(
            level,
            cp,
            x - 1,
            y + 1,
            z,
            Names.camp(k),
            Component.translatable("sign.megamountain.altitude", y),
            Component.translatable("sign.megamountain.cache.1"),
            Component.translatable("sign.megamountain.cache.2")
         );
      } else if ("camp.megamountain.direct_top".equals(k.key())) {
         textSign(
            level,
            cp,
            x,
            y + 1,
            z,
            Component.translatable("camp.megamountain.direct"),
            Component.translatable("sign.megamountain.top_out.1"),
            Component.translatable("sign.megamountain.altitude", y),
            Component.translatable("sign.megamountain.top_out.2")
         );
      } else {
         textSign(
            level,
            cp,
            x,
            y + 1,
            z,
            Component.translatable("sign.megamountain.direct.title"),
            Component.translatable("sign.megamountain.direct.1"),
            Component.translatable("sign.megamountain.direct.2"),
            Component.translatable("sign.megamountain.direct.3")
         );
      }
   }

   private static BlockState modBlock(String name, Direction facing) {
      Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("megamountain", name));
      if (b == Blocks.AIR) {
         return null;
      } else {
         BlockState st = b.defaultBlockState();
         return st.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? st.setValue(BlockStateProperties.HORIZONTAL_FACING, facing) : st;
      }
   }

   private static void setIn(WorldGenLevel level, ChunkPos cp, int x, int y, int z, BlockState state) {
      if (x >> 4 == cp.x && z >> 4 == cp.z && y < level.getMaxBuildHeight()) {
         level.setBlock(new BlockPos(x, y, z), state, 2);
      }
   }

   private static void furnishCave(WorldGenLevel level, ChunkPos cp, Mountain m, Mountain.Cave cave) {
      int cx = cave.chamberX();
      int cz = cave.chamberZ();
      int y = cave.chamberY();
      setIn(level, cp, cx, y + 1, cz, Blocks.CAMPFIRE.defaultBlockState());
      setIn(level, cp, cx + cave.dz() * 2, y + 1, cz + cave.dx() * 2, Blocks.SPRUCE_LOG.defaultBlockState());
      setIn(level, cp, cx - cave.dz() * 3, y + 3, cz - cave.dx() * 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, Boolean.valueOf(true)));
      long h = Noise.hash(m.seed + 31L, cave.x(), cave.z());
      if ((h >>> 8) % 100L < 55L) {
         int bx = cx + cave.dx() * 3;
         int bz = cz + cave.dz() * 3;
         if (bx >> 4 == cp.x && bz >> 4 == cp.z) {
            BlockPos pos = new BlockPos(bx, y + 1, bz);
            Direction facing = Direction.fromDelta(-cave.dx(), 0, -cave.dz());
            level.setBlock(pos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing == null ? Direction.UP : facing), 2);
            RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), pos, SHELTER_LOOT);
         }
      }

      int mx = cave.x() + cave.dx() + cave.dz() * 2;
      int mz = cave.z() + cave.dz() + cave.dx() * 2;
      if (mx >> 4 == cp.x && mz >> 4 == cp.z) {
         int ground = level.getHeight(Types.WORLD_SURFACE_WG, mx, mz);
         if (ground >= cave.y() - 3 && ground <= cave.y() + 6) {
            setIn(level, cp, mx, ground, mz, COBBLE);
            setIn(level, cp, mx, ground + 1, mz, Blocks.COBBLESTONE_WALL.defaultBlockState());
            setIn(level, cp, mx, ground + 2, mz, LANTERN);
         }
      }
   }

   private static void put(ChunkAccess chunk, LevelChunkSection[] sections, Heightmap[] heightmaps, int lx, int y, int lz, BlockState state, int maxBuild) {
      if (y < maxBuild) {
         sections[chunk.getSectionIndex(y)].setBlockState(lx, y & 15, lz, state, false);
         if (heightmaps != null) {
            for (Heightmap hm : heightmaps) {
               hm.update(lx, y, lz, state);
            }
         }
      }
   }

   private static void paintBiomes(
      WorldGenLevel level, ChunkAccess chunk, LevelChunkSection[] sections, Mountain.Col[][] grid, boolean[][] built, int x0, int z0
   ) {
      Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
      Holder<Biome> jagged = biomes.getHolderOrThrow(Biomes.JAGGED_PEAKS);
      Holder<Biome> frozen = biomes.getHolderOrThrow(Biomes.FROZEN_PEAKS);
      Holder<Biome>[] mark = new Holder[16];
      int highest = Integer.MIN_VALUE;

      for (int qx = 0; qx < 4; qx++) {
         for (int qz = 0; qz < 4; qz++) {
            Mountain.Col c = grid[qx * 4 + 3][qz * 4 + 3];
            if (built[qx * 4 + 2][qz * 4 + 2] && c.top >= 200) {
               mark[qx * 4 + qz] = c.glacier ? frozen : jagged;
               highest = Math.max(highest, c.top);
            }
         }
      }

      if (highest != Integer.MIN_VALUE) {
         int baseQx = QuartPos.fromBlock(x0);
         int baseQz = QuartPos.fromBlock(z0);

         for (int si = 0; si < sections.length; si++) {
            int sectionY = chunk.getSectionYFromSectionIndex(si);
            if (sectionY << 4 >= 192) {
               LevelChunkSection section = sections[si];
               int baseQy = QuartPos.fromSection(sectionY);
               section.fillBiomesFromNoise((qx, qy, qzx, sampler) -> {
                  Holder<Biome> b = mark[(qx - baseQx) * 4 + (qzx - baseQz)];
                  return b != null ? b : section.getNoiseBiome(qx - baseQx, qy - baseQy, qzx - baseQz);
               }, null, baseQx, baseQy, baseQz);
            }
         }
      }
   }

   private static BlockPos at(WorldGenLevel level, ChunkPos cp, Mountain.Camp k, int dx, int dy, int dz, BlockState state) {
      int x = k.x() + dx;
      int z = k.z() + dz;
      int y = k.y() + dy;
      if (x >> 4 == cp.x && z >> 4 == cp.z && y < level.getMaxBuildHeight()) {
         BlockPos pos = new BlockPos(x, y, z);
         level.setBlock(pos, state, 2);
         return pos;
      } else {
         return null;
      }
   }

   private static void chest(
      WorldGenLevel level, ChunkPos cp, Mountain.Camp k, int dx, int dz, Direction facing, ResourceKey<LootTable> loot, RandomSource random
   ) {
      BlockPos pos = at(level, cp, k, dx, 1, dz, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
      if (pos != null) {
         RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
      }
   }

   private static void sign(WorldGenLevel level, ChunkPos cp, Mountain m, Mountain.Camp k, int dx, int dz) {
      BlockPos pos = at(level, cp, k, dx, 1, dz, Blocks.SPRUCE_SIGN.defaultBlockState());
      if (pos != null && level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
         SignText text = new SignText()
            .setMessage(0, Names.camp(k))
            .setMessage(1, Component.translatable("sign.megamountain.altitude", k.y()))
            .setMessage(
               2, k.type() == 4 ? Component.translatable("sign.megamountain.summit.1") : Component.translatable("sign.megamountain.summit_height", m.peakY)
            )
            .setMessage(3, Component.translatable(k.type() == 4 ? "sign.megamountain.summit.2" : "sign.megamountain.camp.rest"));
         RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
         CompoundTag tag = new CompoundTag();
         SignText.DIRECT_CODEC.encodeStart(ops, text).result().ifPresent(t -> {
            tag.put("front_text", t);
            tag.put("back_text", t.copy());
         });
         sign.loadWithComponents(tag, level.registryAccess());
      }
   }

   private static void tent(
      WorldGenLevel level,
      ChunkPos cp,
      Mountain.Camp k,
      int ox,
      int oz,
      int dir,
      BlockState wool,
      BlockState furniture,
      ResourceKey<LootTable> loot,
      RandomSource random
   ) {
      for (int i = 0; i < 4; i++) {
         int x = ox + i * dir;
         BlockState inside = i == 3 ? wool : AIR;
         at(level, cp, k, x, 1, oz - 2, wool);
         at(level, cp, k, x, 1, oz + 2, wool);
         at(level, cp, k, x, 2, oz - 1, wool);
         at(level, cp, k, x, 2, oz + 1, wool);
         at(level, cp, k, x, 3, oz, wool);
         at(level, cp, k, x, 1, oz - 1, inside);
         at(level, cp, k, x, 1, oz + 1, inside);
         at(level, cp, k, x, 1, oz, inside);
         at(level, cp, k, x, 2, oz, inside);
      }

      if (loot != null) {
         chest(level, cp, k, ox + 2 * dir, oz, dir > 0 ? Direction.WEST : Direction.EAST, loot, random);
      } else if (furniture != null) {
         at(level, cp, k, ox + 2 * dir, 1, oz, furniture);
      }
   }

   private static void post(WorldGenLevel level, ChunkPos cp, Mountain.Camp k, int dx, int dz, int height, BlockState topper) {
      for (int i = 1; i <= height; i++) {
         at(level, cp, k, dx, i, dz, FENCE);
      }

      if (topper != null) {
         at(level, cp, k, dx, height + 1, dz, topper);
      }
   }

   private static void prayerFlags(WorldGenLevel level, ChunkPos cp, Mountain.Camp k, int dz) {
      post(level, cp, k, -1, dz, 3, null);
      post(level, cp, k, 5, dz, 3, null);

      for (int i = 0; i < 5; i++) {
         at(level, cp, k, i, 3, dz, PRAYER_FLAGS[i]);
      }
   }

   private static void buildCamp(WorldGenLevel level, ChunkPos cp, Mountain m, Mountain.Camp k, RandomSource random) {
      BlockState orange = Blocks.ORANGE_WOOL.defaultBlockState();
      BlockState yellow = Blocks.YELLOW_WOOL.defaultBlockState();
      BlockState red = Blocks.RED_WOOL.defaultBlockState();
      switch (k.type()) {
         case 0:
            tent(level, cp, k, -3, 5, -1, orange, null, BASE_LOOT, random);
            tent(level, cp, k, 3, 5, 1, yellow, Blocks.CRAFTING_TABLE.defaultBlockState(), null, random);
            tent(level, cp, k, -3, -5, -1, red, Blocks.FURNACE.defaultBlockState(), null, random);
            tent(level, cp, k, -6, 0, -1, Blocks.LIGHT_BLUE_WOOL.defaultBlockState(), null, KIT_LOOT, random);
            textSign(
               level,
               cp,
               k.x() - 5,
               k.y() + 1,
               k.z() + 2,
               Component.translatable("sign.megamountain.kit.1"),
               Component.translatable("sign.megamountain.kit.2"),
               Component.translatable("sign.megamountain.kit.3")
            );
            tent(level, cp, k, 6, 0, 1, Blocks.CYAN_WOOL.defaultBlockState(), null, KIT_LOOT, random);
            textSign(
               level,
               cp,
               k.x() + 5,
               k.y() + 1,
               k.z() + 2,
               Component.translatable("sign.megamountain.kit2.1"),
               Component.translatable("sign.megamountain.kit2.2"),
               Component.translatable("sign.megamountain.kit2.3")
            );
            at(level, cp, k, 3, 1, -4, Blocks.CAMPFIRE.defaultBlockState());
            at(level, cp, k, 5, 1, -4, Blocks.SPRUCE_LOG.defaultBlockState());
            BlockState radio = modBlock("radio", Direction.EAST);
            BlockState stove = modBlock("stove", Direction.SOUTH);
            if (radio != null) {
               at(level, cp, k, -4, 1, -4, radio);
            }

            if (stove != null) {
               at(level, cp, k, 4, 1, -4, stove);
            }

            prayerFlags(level, cp, k, -8);
            post(level, cp, k, 5, -2, 2, LANTERN);
            sign(level, cp, m, k, 1, -1);
            List<String> dangers = m.peril.dangers();
            textSign(
               level,
               cp,
               k.x() - 1,
               k.y() + 1,
               k.z() - 1,
               Component.translatable("sign.megamountain.danger"),
               Component.translatable("grade.megamountain." + m.peril.grade()),
               dangers.isEmpty() ? Component.empty() : Component.translatable(dangers.get(0)),
               dangers.size() < 2 ? Component.empty() : Component.translatable(dangers.get(1))
            );
            break;
         case 1:
            tent(level, cp, k, -3, 4, -1, orange, null, CAMP_LOOT, random);
            tent(level, cp, k, 3, 4, 1, yellow, Blocks.CRAFTING_TABLE.defaultBlockState(), null, random);
            at(level, cp, k, 3, 1, -4, Blocks.CAMPFIRE.defaultBlockState());
            int stop = m.camps.indexOf(k);
            BlockState stovex = stop != 2 && stop != 4 ? null : modBlock("stove", Direction.SOUTH);
            if (stovex != null) {
               at(level, cp, k, 4, 1, -4, stovex);
            }

            prayerFlags(level, cp, k, -7);
            post(level, cp, k, -4, -3, 2, LANTERN);
            sign(level, cp, m, k, 1, -1);
            break;
         case 2:
            tent(level, cp, k, -2, 3, -1, red, null, CAMP_LOOT, random);
            post(level, cp, k, 3, -3, 2, LANTERN);
            sign(level, cp, m, k, 1, -1);
            break;
         case 3:
            chest(level, cp, k, 2, 1, Direction.WEST, CAMP_LOOT, random);
            post(level, cp, k, 2, -2, 2, LANTERN);
            sign(level, cp, m, k, -2, 1);
            break;
         default:
            at(level, cp, k, 0, 1, 0, COBBLE);
            at(level, cp, k, 0, 2, 0, COBBLE);
            at(level, cp, k, 1, 1, 0, MOSSY);
            at(level, cp, k, -1, 1, 0, COBBLE);
            at(level, cp, k, 0, 1, 1, COBBLE);
            at(level, cp, k, 0, 1, -1, MOSSY);
            chest(level, cp, k, 2, 0, Direction.EAST, SUMMIT_LOOT, random);
            sign(level, cp, m, k, -2, 1);
      }
   }

   private static final class Paint {
      final Mountain m;
      final ChunkAccess chunk;
      final LevelChunkSection[] sections;
      final Heightmap[] hms;
      final Mountain.Col[][] grid;
      final boolean[][] built;
      final int x0;
      final int z0;
      final int minBuild;
      final int maxBuild;
      final Mountain.Col c = new Mountain.Col();
      final Mountain.Col c2 = new Mountain.Col();
      final Mountain.Col far = new Mountain.Col();

      Paint(
         Mountain m,
         ChunkAccess chunk,
         LevelChunkSection[] sections,
         Heightmap[] hms,
         Mountain.Col[][] grid,
         boolean[][] built,
         int x0,
         int z0,
         int minBuild,
         int maxBuild
      ) {
         this.m = m;
         this.chunk = chunk;
         this.sections = sections;
         this.hms = hms;
         this.grid = grid;
         this.built = built;
         this.x0 = x0;
         this.z0 = z0;
         this.minBuild = minBuild;
         this.maxBuild = maxBuild;
      }

      boolean ok(int x, int z) {
         return x >= this.x0 && x < this.x0 + 16 && z >= this.z0 && z < this.z0 + 16 && this.built[x - this.x0][z - this.z0];
      }

      Mountain.Col col(int x, int z) {
         int i = x - this.x0 + 1;
         int j = z - this.z0 + 1;
         if (i >= 0 && i < 18 && j >= 0 && j < 18) {
            return this.grid[i][j];
         } else {
            this.m.column(x, z, this.far);
            return this.far;
         }
      }

      int top(int x, int z) {
         return this.col(x, z).top;
      }

      boolean free(int x, int z) {
         Mountain.Col q = this.col(x, z);
         return this.ok(x, z) && !q.trail && q.camp < 0 && !q.face && q.crev == 0 && q.water == 0;
      }

      void set(int x, int y, int z, BlockState s) {
         if (this.ok(x, z) && y >= this.minBuild && y < this.maxBuild) {
            MegaMountainFeature.put(this.chunk, this.sections, this.hms, x - this.x0, y, z - this.z0, s, this.maxBuild);
         }
      }
   }
}
