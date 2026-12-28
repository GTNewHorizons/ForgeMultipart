package codechicken.multipart;

import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import codechicken.lib.packet.PacketCustom;
import codechicken.lib.vec.BlockCoord;
import codechicken.multipart.asm.ASMImplicits;
import codechicken.multipart.asm.MultipartMixinFactory;
import codechicken.multipart.asm.ScratchBitSet;
import codechicken.multipart.handler.MultipartProxy;

/**
 * Manages dynamic construction of multipart container tiles. Register a mixin against a part's marker interface to add
 * tile-level logic or interfaces whenever that part is present. Generated classes can be inspected with the ASM debug
 * configuration option.
 */
public final class MultipartGenerator {

    private static final Map<Class<?>, BitSet> tileTraitMap = new HashMap<>();
    private static final Map<String, String> interfaceTraitMap_c = new HashMap<>();
    private static final Map<String, String> interfaceTraitMap_s = new HashMap<>();
    private static final Map<Class<?>, BitSet> partTraitMap_c = new HashMap<>();
    private static final Map<Class<?>, BitSet> partTraitMap_s = new HashMap<>();
    private static final ScratchBitSet SCRATCH = new ScratchBitSet();
    private static final int clientTraitId = MultipartMixinFactory
            .registerTrait("codechicken.multipart.TileMultipartClient");

    private MultipartGenerator() {}

    static Map<String, String> interfaceTraitMap(boolean client) {
        return client ? interfaceTraitMap_c : interfaceTraitMap_s;
    }

    static BitSet traitsForPart(TMultiPart part, boolean client) {
        Map<Class<?>, BitSet> cache = client ? partTraitMap_c : partTraitMap_s;
        BitSet cached = cache.get(part.getClass());
        if (cached != null) return cached;

        Set<String> traits = new LinkedHashSet<>();
        collectTraits(part.getClass(), interfaceTraitMap(client), traits);
        BitSet bitset = new BitSet();
        for (String trait : traits) bitset.set(MultipartMixinFactory.getId(trait));
        cache.put(part.getClass(), bitset);
        return bitset;
    }

    private static void collectTraits(Class<?> type, Map<String, String> map, Set<String> traits) {
        for (Class<?> iface : type.getInterfaces()) collectTraits(iface, map, traits);
        String trait = map.get(ASMImplicits.nodeName(type.getName()));
        if (trait != null) traits.add(trait);
        if (type.getSuperclass() != null) collectTraits(type.getSuperclass(), map, traits);
    }

    private static BitSet setTraits(TMultiPart part, boolean client) {
        BitSet bitset = freshBitSet();
        bitset.or(traitsForPart(part, client));
        if (client) bitset.set(clientTraitId);
        return bitset;
    }

    private static BitSet setTraits(Iterable<TMultiPart> parts, boolean client) {
        BitSet bitset = freshBitSet();
        for (TMultiPart part : parts) bitset.or(traitsForPart(part, client));
        if (client) bitset.set(clientTraitId);
        return bitset;
    }

    private static BitSet tileTraits(Class<?> type) {
        BitSet traits = tileTraitMap.get(type);
        if (traits == null) throw new NoSuchElementException("key not found: " + type);
        return traits;
    }

    /**
     * Selects a composite tile with exactly the capabilities required by the supplied parts and side. Reuses a
     * registered multipart tile only when its trait set matches exactly; otherwise returns a fresh empty tile. A null
     * or non-multipart candidate is allowed. An unregistered multipart subclass throws NoSuchElementException.
     *
     * <p>
     * This is generation only: no parts are loaded/bound, no world or position is assigned, no state is copied, no
     * previous tile is invalidated and no tile is installed in a world. A reused tile retains all its existing state.
     * The caller prepares world/position or NBT state before {@link TileMultipart#loadPartList(java.util.Collection)}
     * and owns any subsequent installation and notifications. For ordinary placement use
     * {@link TileMultipart#addPart(World, BlockCoord, TMultiPart)} instead.
     *
     * <p>
     * Reads the iterable once per call, including reuse, without a snapshot. Do not mutate it during generation; retain
     * a repeatable collection for later loading. Null inputs/elements and iterator failures propagate through the
     * existing generator, without rollback of its scratch state or caches. Call on the initialization/game thread after
     * trait registration. Client tile selection does not convert server parts into client part variants.
     *
     * @param tile   candidate for exact reuse, or null for a fresh tile
     * @param parts  parts whose capabilities select the tile; use these same parts for subsequent loading
     * @param client true for a client tile, false for a server tile
     */
    public static TileMultipart generateCompositeTile(TileEntity tile, Iterable<TMultiPart> parts, boolean client) {
        BitSet bitset = setTraits(parts, client);
        if (tile instanceof TileMultipart && bitset.equals(tileTraits(tile.getClass()))) return (TileMultipart) tile;
        return MultipartMixinFactory.construct(bitset);
    }

    /** This thread's scratch trait set, with its current bits. Internal. */
    public static BitSet getBitSet() {
        return SCRATCH.getBitSet();
    }

    /** This thread's scratch trait set, cleared. Internal. */
    public static BitSet freshBitSet() {
        return SCRATCH.freshBitSet();
    }

    /** Adds a tile without notifying neighbouring blocks or adding it to the tick list. */
    public static void silentAddTile(World world, BlockCoord pos, TileEntity tile) {
        tile.xCoord = pos.x;
        tile.yCoord = pos.y;
        tile.zCoord = pos.z;
        Chunk chunk = world.getChunkFromBlockCoords(pos.x, pos.z);
        if (chunk != null) chunk.addTileEntity(tile);
    }

    /** Replaces the tile if the new part requires additional interfaces, then adds the part. */
    static TileMultipart addPart(World world, BlockCoord pos, TMultiPart part) {
        TileMultipart tile;
        boolean converted;
        if (world.isRemote) {
            tile = TileMultipart.getTile(world, pos);
            converted = false;
        } else {
            TileConversionResult result = TileMultipart.getOrConvertTileResult(world, pos);
            tile = result.getTile();
            converted = result.isConverted();
        }
        BitSet bitset = setTraits(part, world.isRemote);

        TileMultipart next = tile;
        if (next != null) {
            if (converted) { // Server-side conversion, then tell the clients.
                TMultiPart first = next.jPartList().get(0);
                first.invalidateConvertedTile();
                world.setBlock(pos.x, pos.y, pos.z, MultipartProxy.block(), 0, 0);
                silentAddTile(world, pos, next);
                PacketCustom.sendToChunk(
                        new S23PacketBlockChange(pos.x, pos.y, pos.z, world),
                        world,
                        pos.x >> 4,
                        pos.z >> 4);
                first.onConverted();
                next.writeAddPart(first);
            }

            BitSet tileTraits = tileTraits(tile.getClass());
            bitset.andNot(tileTraits);
            if (!bitset.isEmpty()) {
                bitset.or(tileTraits);
                next = MultipartMixinFactory.construct(bitset);
                tile.setValid(false);
                silentAddTile(world, pos, next);
                next.from(tile);
            }
        } else {
            world.setBlock(pos.x, pos.y, pos.z, MultipartProxy.block(), 0, 0);
            next = MultipartMixinFactory.construct(bitset);
            silentAddTile(world, pos, next);
        }
        next.addPart_impl(part);
        return next;
    }

    /** Replaces a tile whose remaining parts no longer require all its interfaces. */
    static TileMultipart partRemoved(TileMultipart tile) {
        TileMultipart next = generateCompositeTile(tile, tile.jPartList(), tile.getWorldObj().isRemote);
        if (!next.equals(tile)) {
            tile.setValid(false);
            silentAddTile(tile.getWorldObj(), new BlockCoord(tile), next);
            next.from(tile);
            next.notifyTileChange();
        }
        return next;
    }

    /**
     * Registers a marker interface implemented by parts with the same generated tile trait on both sides. Names may use
     * dots or slashes. Call during common mod initialization, before FMP first inspects an implementing part class.
     *
     * <p>
     * For a Java source trait, pass its binary name as a string instead of loading its class. The trait is a top-level
     * class extending {@link TileMultipart}, possibly abstract, with a no-argument constructor; FMP rewrites it into a
     * runtime interface. Consumer-callable methods belong on a separate ordinary interface implemented by the trait. Do
     * not instantiate or invoke the raw trait class from consumer code.
     *
     * <p>
     * Registration only associates the marker with generated behavior. It does not construct a tile, load or bind
     * parts, or register a part factory. Repeating a marker registration for a side logs an error and retains the first
     * mapping. See {@code docs/api/CUSTOM_TILE_TRAITS.md} for the compiling pattern and transformer constraints.
     *
     * @param marker binary name of the ordinary interface implemented by requesting parts
     * @param trait  binary name of the generated tile trait
     */
    public static void registerTrait(String marker, String trait) {
        registerTrait(marker, trait, trait);
    }

    /**
     * Registers side-specific generated tile traits for a part marker. This has the same timing, class-loading and
     * trait authoring contract as {@link #registerTrait(String, String)}. Either trait may be null to omit the
     * capability from that side; the argument order is client, then server. An unregistered parent trait is registered
     * first.
     *
     * @param marker      binary name of the ordinary interface implemented by requesting parts
     * @param clientTrait client trait binary name, or null for none
     * @param serverTrait server trait binary name, or null for none
     */
    public static void registerTrait(String marker, String clientTrait, String serverTrait) {
        marker = ASMImplicits.nodeName(marker);
        registerSide(interfaceTraitMap_c, marker, ASMImplicits.nodeName(clientTrait));
        registerSide(interfaceTraitMap_s, marker, ASMImplicits.nodeName(serverTrait));
    }

    private static void registerSide(Map<String, String> map, String marker, String trait) {
        if (trait == null) return;
        if (map.containsKey(marker)) {
            MultipartProxy.logger().error("Trait already registered for " + marker);
        } else {
            map.put(marker, trait);
            MultipartMixinFactory.registerTrait(trait);
        }
    }

    /**
     * Registers a pass-through interface on both sides. See
     * {@link #registerPassThroughInterface(String, boolean, boolean)}.
     */
    public static void registerPassThroughInterface(String name) {
        registerPassThroughInterface(name, true, true);
    }

    /**
     * Adds the interface to the container and forwards its methods to its single implementing part. A second part
     * implementing the same interface is rejected by the generated trait's occlusion check.
     */
    public static void registerPassThroughInterface(String name, boolean client, boolean server) {
        String trait = MultipartMixinFactory.generatePassThroughTrait(name);
        if (trait == null) return;
        registerTrait(name, client ? trait : null, server ? trait : null);
    }

    /** Internal: records a newly compiled composite tile class. Called by the mixin factory. */
    public static void registerTileClass(Class<? extends TileMultipart> type, BitSet traits) {
        tileTraitMap.put(type, (BitSet) traits.clone());
        MultipartProxy.onTileClassBuilt(type);
    }
}
