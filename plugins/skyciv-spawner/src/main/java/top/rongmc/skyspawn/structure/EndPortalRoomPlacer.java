package top.rongmc.skyspawn.structure;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * Places vanilla stronghold <b>PortalRoom</b> + <b>Library</b> via NMS
 * {@code StrongholdPieces} (procedural vanilla pieces — not StructureManager .nbt).
 * Falls back to the handmade placer if reflection fails.
 */
public final class EndPortalRoomPlacer {
    private EndPortalRoomPlacer() {}

    public static boolean place(World world, int ox, int oy, int oz) {
        if (world == null) {
            return false;
        }
        if (oy < world.getMinHeight() + 4 || oy + 16 >= world.getMaxHeight()) {
            return false;
        }
        try {
            if (placeVanilla(world, ox, oy, oz)) {
                return true;
            }
        } catch (Throwable t) {
            Bukkit.getLogger().log(Level.WARNING, "[SkyCivSpawner] Vanilla stronghold place failed, using fallback", t);
        }
        return FallbackStrongholdPlacer.place(world, ox, oy, oz);
    }

    private static boolean placeVanilla(World world, int ox, int oy, int oz) throws Exception {
        // CraftWorld#getHandle → ServerLevel
        Method getHandle = world.getClass().getMethod("getHandle");
        Object serverLevel = getHandle.invoke(world);

        Class<?> directionClass = Class.forName("net.minecraft.core.Direction");
        Object facing = Enum.valueOf(directionClass.asSubclass(Enum.class), "SOUTH");

        Class<?> boundingBoxClass = Class.forName("net.minecraft.world.level.levelgen.structure.BoundingBox");
        Method orientBox = boundingBoxClass.getMethod(
                "orientBox",
                int.class, int.class, int.class,
                int.class, int.class, int.class,
                int.class, int.class, int.class,
                directionClass
        );

        // Portal room: 11×8×16 (vanilla createPiece offsets)
        Object portalBox = orientBox.invoke(null, ox, oy, oz, -4, -1, 0, 11, 8, 16, facing);
        Class<?> portalRoomClass = Class.forName(
                "net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces$PortalRoom");
        Constructor<?> portalCtor = portalRoomClass.getConstructor(int.class, boundingBoxClass, directionClass);
        Object portal = portalCtor.newInstance(0, portalBox, facing);

        // Tall library: 14×11×15, shifted along -Z so it sits "behind" the portal entrance
        int libZ = oz - 16;
        Object libraryBox = orientBox.invoke(null, ox, oy, libZ, -4, -1, 0, 14, 11, 15, facing);
        Class<?> libraryClass = Class.forName(
                "net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces$Library");
        Class<?> randomSourceClass = Class.forName("net.minecraft.util.RandomSource");
        Method createRandom = randomSourceClass.getMethod("create", long.class);
        Object random = createRandom.invoke(null, ThreadLocalRandom.current().nextLong());
        Constructor<?> libraryCtor = libraryClass.getConstructor(
                int.class, randomSourceClass, boundingBoxClass, directionClass);
        Object library = libraryCtor.newInstance(0, random, libraryBox, facing);

        // Ensure chunks loaded covering both boxes
        forceLoadBox(world, portalBox, boundingBoxClass);
        forceLoadBox(world, libraryBox, boundingBoxClass);

        Object structureManager = serverLevel.getClass().getMethod("structureManager").invoke(serverLevel);
        Object chunkSource = serverLevel.getClass().getMethod("getChunkSource").invoke(serverLevel);
        Object chunkGenerator = chunkSource.getClass().getMethod("getGenerator").invoke(chunkSource);

        Class<?> structurePieceClass = Class.forName("net.minecraft.world.level.levelgen.structure.StructurePiece");
        Method getBoundingBox = structurePieceClass.getMethod("getBoundingBox");
        Method postProcess = structurePieceClass.getMethod(
                "postProcess",
                Class.forName("net.minecraft.world.level.WorldGenLevel"),
                Class.forName("net.minecraft.world.level.StructureManager"),
                Class.forName("net.minecraft.world.level.chunk.ChunkGenerator"),
                randomSourceClass,
                boundingBoxClass,
                Class.forName("net.minecraft.world.level.ChunkPos"),
                Class.forName("net.minecraft.core.BlockPos")
        );

        Class<?> chunkPosClass = Class.forName("net.minecraft.world.level.ChunkPos");
        Class<?> blockPosClass = Class.forName("net.minecraft.core.BlockPos");
        Constructor<?> chunkPosCtor = chunkPosClass.getConstructor(int.class, int.class);
        Constructor<?> blockPosCtor = blockPosClass.getConstructor(int.class, int.class, int.class);

        Object portalBb = getBoundingBox.invoke(portal);
        Object libraryBb = getBoundingBox.invoke(library);
        Object chunkPos = chunkPosCtor.newInstance(ox >> 4, oz >> 4);
        Object pivot = blockPosCtor.newInstance(ox, oy, oz);

        postProcess.invoke(portal, serverLevel, structureManager, chunkGenerator, random, portalBb, chunkPos, pivot);
        postProcess.invoke(library, serverLevel, structureManager, chunkGenerator, random, libraryBb, chunkPos, pivot);

        JavaPlugin plugin = JavaPlugin.getProvidingPlugin(EndPortalRoomPlacer.class);
        plugin.getLogger().info("Placed vanilla Stronghold PortalRoom + Library at "
                + ox + "," + oy + "," + oz);
        return true;
    }

    private static void forceLoadBox(World world, Object box, Class<?> boundingBoxClass) throws Exception {
        int minX = (int) boundingBoxClass.getMethod("minX").invoke(box);
        int maxX = (int) boundingBoxClass.getMethod("maxX").invoke(box);
        int minZ = (int) boundingBoxClass.getMethod("minZ").invoke(box);
        int maxZ = (int) boundingBoxClass.getMethod("maxZ").invoke(box);
        int minChunkX = minX >> 4;
        int maxChunkX = maxX >> 4;
        int minChunkZ = minZ >> 4;
        int maxChunkZ = maxZ >> 4;
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                world.getChunkAt(cx, cz);
            }
        }
    }
}
