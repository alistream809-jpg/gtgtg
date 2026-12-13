package com.mindcraft.ai;

import com.google.gson.*;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Blueprint engine: JSON ops / templates -> block placements. Local coords: x east, y up, z south; floor y=0; building front faces z=0. */
public final class Build {
    public record Placement(BlockPos pos, BlockState state) {}
    public record Result(List<Placement> list, BlockPos center, int depth) {}
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final Set<String> DENY = Set.of("command_block", "chain_command_block", "repeating_command_block", "structure_block", "structure_void",
            "jigsaw", "bedrock", "tnt", "end_portal", "end_portal_frame", "nether_portal", "spawner", "barrier", "end_gateway", "light");

    public static final String DOC = "build{template:house|tower|wall|pyramid|custom, size:small|medium|large (or width,length,height), wall, floor, pillar, roof (a stairs id like spruce_stairs), glass, door, ops:[...]}. "
            + "Use a template for ordinary houses/towers/walls/pyramids and choose fitting materials (e.g. wall:stone_bricks, roof:dark_oak_stairs). "
            + "For anything else (castle, windmill, bridge, ship, statue...) use template custom and design it with ops. Block ids are like oak_planks, glass_pane, spruce_stairs[facing=north]. "
            + "Custom coordinates: x=east, y=up, z=south, floor level y=0, the FRONT/door side is z=0. Ops: {op:fill,from:[x,y,z],to:[x,y,z],block}, {op:hollow,from,to,block} (box shell), "
            + "{op:walls,from,to,block} (4 vertical sides), {op:line,from,to,block}, {op:set,pos:[x,y,z],block}, {op:air,from,to}, {op:door,pos,block:oak_door,facing:north}, "
            + "{op:bed,pos,facing:south}, {op:roof,from:[x,z],to:[x,z],y,stairs:spruce_stairs,block:spruce_planks,wall:oak_planks,ridge:z}. Max about 6000 blocks. "
            + "Design well: foundation floor, corner pillars, windows (glass_pane), a door, lighting (torch/lantern), furniture inside, a proper roof. Example small cabin custom: "
            + "ops:[{op:fill,from:[0,0,0],to:[6,0,6],block:oak_planks},{op:walls,from:[0,1,0],to:[6,3,6],block:spruce_log},{op:door,pos:[3,1,0],block:oak_door,facing:north}].";

    public static final class Plan {
        final Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        void put(int x, int y, int z, BlockState s) {
            cells.put(new BlockPos(x, y, z), s);
            if (cells.size() > AiConfig.BUILD_MAX_BLOCKS.get()) throw new IllegalStateException("structure too big (max " + AiConfig.BUILD_MAX_BLOCKS.get() + " blocks)");
        }
        void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) put(x, y, z, s);
        }
        void shell(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s, boolean sidesOnly) {
            int ax = Math.min(x1, x2), bx = Math.max(x1, x2), ay = Math.min(y1, y2), by = Math.max(y1, y2), az = Math.min(z1, z2), bz = Math.max(z1, z2);
            for (int y = ay; y <= by; y++) for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) {
                boolean side = x == ax || x == bx || z == az || z == bz;
                boolean cap = y == ay || y == by;
                if (side || (!sidesOnly && cap)) put(x, y, z, s);
            }
        }
        void line(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
            int n = Math.max(Math.abs(x2 - x1), Math.max(Math.abs(y2 - y1), Math.abs(z2 - z1)));
            for (int i = 0; i <= n; i++) { double t = n == 0 ? 0 : (double) i / n; put((int) Math.round(x1 + (x2 - x1) * t), (int) Math.round(y1 + (y2 - y1) * t), (int) Math.round(z1 + (z2 - z1) * t), s); }
        }
        void door(int x, int y, int z, BlockState d, Direction f) {
            if (d.hasProperty(DoorBlock.FACING)) d = d.setValue(DoorBlock.FACING, f);
            if (!d.hasProperty(DoorBlock.HALF)) { put(x, y, z, d); return; }
            put(x, y, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            put(x, y + 1, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }
        void bed(int x, int y, int z, BlockState b, Direction f) {
            if (!b.hasProperty(BedBlock.PART)) { put(x, y, z, b); return; }
            b = b.setValue(BedBlock.FACING, f);
            put(x, y, z, b.setValue(BedBlock.PART, BedPart.FOOT));
            put(x + f.getStepX(), y, z + f.getStepZ(), b.setValue(BedBlock.PART, BedPart.HEAD));
        }
        /** Gable roof. across = axis the slope runs over, ridge runs along the other axis. */
        void roof(int x1, int z1, int x2, int z2, int y, BlockState stairs, BlockState full, BlockState wall, boolean ridgeZ) {
            int a1 = ridgeZ ? Math.min(x1, x2) : Math.min(z1, z2), a2 = ridgeZ ? Math.max(x1, x2) : Math.max(z1, z2);
            int b1 = ridgeZ ? Math.min(z1, z2) : Math.min(x1, x2), b2 = ridgeZ ? Math.max(z1, z2) : Math.max(x1, x2);
            Direction up1 = ridgeZ ? Direction.EAST : Direction.SOUTH, up2 = up1.getOpposite();
            for (int i = 0; a1 + i <= a2 - i; i++) {
                int lo = a1 + i, hi = a2 - i, yy = y + i;
                for (int b = b1; b <= b2; b++) {
                    if (lo == hi) place(lo, yy, b, full, ridgeZ);
                    else {
                        place(lo, yy, b, face(stairs, up1), ridgeZ);
                        place(hi, yy, b, face(stairs, up2), ridgeZ);
                    }
                }
                if (wall != null) for (int c = lo + 1; c <= hi - 1; c++) { place(c, yy, b1, wall, ridgeZ); place(c, yy, b2, wall, ridgeZ); }
            }
        }
        private void place(int across, int y, int along, BlockState s, boolean ridgeZ) { if (ridgeZ) put(across, y, along, s); else put(along, y, across, s); }
        private static BlockState face(BlockState s, Direction d) { return s.hasProperty(StairBlock.FACING) ? s.setValue(StairBlock.FACING, d) : s; }
    }

    // ---------- parsing ----------
    public static BlockState parse(String id) {
        String s = id == null ? "" : id.trim().toLowerCase().replace(' ', '_');
        if (s.isEmpty()) throw new IllegalStateException("missing block id");
        int br = s.indexOf('[');
        String base = br < 0 ? s : s.substring(0, br);
        if (!base.contains(":")) { s = "minecraft:" + s; base = "minecraft:" + base; }
        if (DENY.contains(base.substring(base.indexOf(':') + 1))) throw new IllegalStateException("block '" + id + "' is not allowed");
        try { return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState(); }
        catch (CommandSyntaxException e) { throw new IllegalStateException("unknown block '" + id + "'"); }
    }

    private static String str(JsonObject o, String k) { try { return o.get(k).getAsString().toLowerCase().trim(); } catch (Exception e) { return ""; } }
    private static int num(JsonObject o, String k, int def, int lo, int hi) { try { return Math.max(lo, Math.min(hi, (int) Math.round(o.get(k).getAsDouble()))); } catch (Exception e) { return Math.max(lo, Math.min(hi, def)); } }
    private static int[] ints(JsonObject o, String k, int n) {
        try { JsonArray a = o.getAsJsonArray(k); int[] r = new int[n]; for (int i = 0; i < n; i++) r[i] = (int) Math.round(a.get(i).getAsDouble()); return r; }
        catch (Exception e) { throw new IllegalStateException("op needs '" + k + "' with " + n + " numbers"); }
    }
    private static BlockState mat(JsonObject a, String key, String def) {
        String s = str(a, key); if (s.isEmpty()) s = def;
        try { return parse(s); } catch (IllegalStateException e) { return parse(def); }
    }
    private static Direction dir(String s, Direction def) { Direction d = s.isEmpty() ? null : Direction.byName(s); return d == null || d.getAxis().isVertical() ? def : d; }

    public static Plan fromJson(JsonObject a) {
        if (a.has("blueprint") && a.get("blueprint").isJsonObject()) {
            JsonObject b = a.getAsJsonObject("blueprint").deepCopy();
            for (var e : a.entrySet()) if (!e.getKey().equals("blueprint") && !b.has(e.getKey())) b.add(e.getKey(), e.getValue());
            a = b;
        }
        JsonArray ops = a.has("ops") && a.get("ops").isJsonArray() ? a.getAsJsonArray("ops") : null;
        String tpl = str(a, "template"); if (tpl.isEmpty()) tpl = str(a, "kind");
        if (tpl.isEmpty()) tpl = ops != null && ops.size() > 0 ? "custom" : "house";
        Plan p = new Plan();
        switch (tpl) {
            case "custom" -> {}
            case "tower" -> tower(p, a);
            case "wall" -> wall(p, a);
            case "pyramid" -> pyramid(p, a);
            default -> house(p, a);
        }
        if (ops != null) for (JsonElement e : ops) if (e.isJsonObject()) op(p, e.getAsJsonObject());
        if (p.cells.isEmpty()) throw new IllegalStateException("empty blueprint");
        return p;
    }

    private static void op(Plan p, JsonObject o) {
        String op = str(o, "op"); if (op.isEmpty()) op = str(o, "type");
        try {
            switch (op) {
                case "set" -> { int[] v = ints(o, "pos", 3); p.put(v[0], v[1], v[2], parse(str(o, "block"))); }
                case "fill" -> { int[] f = ints(o, "from", 3), t = ints(o, "to", 3); p.fill(f[0], f[1], f[2], t[0], t[1], t[2], parse(str(o, "block"))); }
                case "hollow", "box" -> { int[] f = ints(o, "from", 3), t = ints(o, "to", 3); p.shell(f[0], f[1], f[2], t[0], t[1], t[2], parse(str(o, "block")), false); }
                case "walls" -> { int[] f = ints(o, "from", 3), t = ints(o, "to", 3); p.shell(f[0], f[1], f[2], t[0], t[1], t[2], parse(str(o, "block")), true); }
                case "line" -> { int[] f = ints(o, "from", 3), t = ints(o, "to", 3); p.line(f[0], f[1], f[2], t[0], t[1], t[2], parse(str(o, "block"))); }
                case "air", "clear" -> { int[] f = ints(o, "from", 3), t = ints(o, "to", 3); p.fill(f[0], f[1], f[2], t[0], t[1], t[2], AIR); }
                case "door" -> { int[] v = ints(o, "pos", 3); p.door(v[0], v[1], v[2], parse(str(o, "block").isEmpty() ? "oak_door" : str(o, "block")), dir(str(o, "facing"), Direction.NORTH)); }
                case "bed" -> { int[] v = ints(o, "pos", 3); p.bed(v[0], v[1], v[2], parse(str(o, "block").isEmpty() ? "red_bed" : str(o, "block")), dir(str(o, "facing"), Direction.SOUTH)); }
                case "roof" -> {
                    int[] f = ints(o, "from", 2), t = ints(o, "to", 2);
                    BlockState st = parse(str(o, "stairs").isEmpty() ? "oak_stairs" : str(o, "stairs"));
                    BlockState full = str(o, "block").isEmpty() ? parse("oak_planks") : parse(str(o, "block"));
                    BlockState wall = str(o, "wall").isEmpty() ? null : parse(str(o, "wall"));
                    p.roof(f[0], f[1], t[0], t[1], num(o, "y", 4, -64, 300), st, full, wall, !str(o, "ridge").equals("x"));
                }
                default -> throw new IllegalStateException("unknown op '" + op + "'");
            }
        } catch (IllegalStateException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException("bad op '" + op + "'"); }
    }

    // ---------- templates ----------
    private static void house(Plan p, JsonObject a) {
        String sz = str(a, "size");
        int w = sz.equals("small") ? 5 : sz.equals("large") ? 11 : 7, l = sz.equals("small") ? 7 : sz.equals("large") ? 13 : 9, h = sz.equals("small") ? 3 : sz.equals("large") ? 5 : 4;
        w = num(a, "width", w, 3, 48); l = num(a, "length", l, 3, 48); h = num(a, "height", h, 3, 16);
        if (w > l) { int t = w; w = l; l = t; } // ridge runs along z
        BlockState wall = mat(a, "wall", "oak_planks"), floor = mat(a, "floor", "spruce_planks"), pillar = mat(a, "pillar", "oak_log"), glass = mat(a, "glass", "glass_pane");
        String roofId = str(a, "roof"); if (roofId.isEmpty()) roofId = "spruce_stairs";
        BlockState stairs = mat(a, "roof", "spruce_stairs");
        String fullId = roofId.endsWith("_stairs") ? roofId.replace("_stairs", "_planks") : roofId;
        BlockState full; try { full = parse(fullId); } catch (IllegalStateException e) { full = parse("spruce_planks"); }
        int dx = w / 2;
        p.fill(0, 0, 0, w - 1, 0, l - 1, floor);
        p.shell(0, 1, 0, w - 1, h, l - 1, wall, true);
        for (int[] c : new int[][]{{0, 0}, {w - 1, 0}, {0, l - 1}, {w - 1, l - 1}}) p.fill(c[0], 0, c[1], c[0], h, c[1], pillar);
        for (int x = 2; x <= w - 3; x += 3) { if (Math.abs(x - dx) > 1) { p.put(x, 2, 0, glass); if (h >= 5) p.put(x, 3, 0, glass); } p.put(x, 2, l - 1, glass); if (h >= 5) p.put(x, 3, l - 1, glass); }
        for (int z = 2; z <= l - 3; z += 3) { p.put(0, 2, z, glass); p.put(w - 1, 2, z, glass); if (h >= 5) { p.put(0, 3, z, glass); p.put(w - 1, 3, z, glass); } }
        p.fill(dx, 1, 0, dx, 2, 0, AIR);
        p.door(dx, 1, 0, mat(a, "door", "oak_door"), Direction.NORTH);
        p.put(dx - 1, 1, -1, Blocks.TORCH.defaultBlockState()); p.put(dx + 1, 1, -1, Blocks.TORCH.defaultBlockState());
        p.put(1, 1, 1, Blocks.TORCH.defaultBlockState()); p.put(w - 2, 1, 1, Blocks.TORCH.defaultBlockState());
        if (w >= 5 && l >= 7) {
            p.bed(1, 1, l - 3, Blocks.RED_BED.defaultBlockState(), Direction.SOUTH);
            p.put(w - 2, 1, l - 2, Blocks.CRAFTING_TABLE.defaultBlockState());
            p.put(w - 3, 1, l - 2, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
            p.put(w - 2, 1, l - 3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        }
        p.fill(0, h + 1, 0, w - 1, h + 1, l - 1, floor);
        p.roof(0, 0, w - 1, l - 1, h + 1, stairs, full, wall, true);
    }

    private static void tower(Plan p, JsonObject a) {
        int w = num(a, "width", 5, 3, 15), h = num(a, "height", 12, 5, 48);
        BlockState wall = mat(a, "wall", "stone_bricks"), floor = mat(a, "floor", "cobblestone"), glass = mat(a, "glass", "glass_pane");
        p.fill(0, 0, 0, w - 1, 0, w - 1, floor);
        p.shell(0, 1, 0, w - 1, h, w - 1, wall, true);
        for (int i = 0; i < w; i++) for (int[] e : new int[][]{{i, 0}, {i, w - 1}, {0, i}, {w - 1, i}}) if ((e[0] + e[1]) % 2 == 0) p.put(e[0], h + 1, e[1], wall);
        int c = w / 2;
        p.fill(1, h, 1, w - 2, h, w - 2, floor);
        p.put(c, h, w - 2, AIR);
        p.fill(c, 1, 0, c, 2, 0, AIR);
        p.door(c, 1, 0, mat(a, "door", "oak_door"), Direction.NORTH);
        for (int y = 1; y <= h; y++) p.put(c, y, w - 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        for (int y = 4; y < h; y += 4) { p.put(c, y, 0, glass); p.put(0, y, c, glass); p.put(w - 1, y, c, glass); }
        p.put(1, h + 1, 1, Blocks.TORCH.defaultBlockState()); // top light
    }

    private static void wall(Plan p, JsonObject a) {
        int len = num(a, "length", 16, 2, 64), h = num(a, "height", 4, 2, 16), th = num(a, "thickness", 2, 1, 5);
        BlockState wall = mat(a, "wall", "stone_bricks");
        p.fill(0, 0, 0, len - 1, h - 1, th - 1, wall);
        for (int x = 0; x < len; x += 2) p.fill(x, h, 0, x, h, th - 1, wall);
    }

    private static void pyramid(Plan p, JsonObject a) {
        int w = num(a, "width", 15, 3, 41);
        BlockState b = mat(a, "wall", "sandstone");
        for (int i = 0; i <= (w - 1) / 2; i++) p.shell(i, i, i, w - 1 - i, i, w - 1 - i, b, true);
        int m = (w - 1) / 2; p.put(m, m, m, b);
    }

    // ---------- placement ----------
    public static Result layout(Plan p, ServerLevel lvl, BlockPos origin, Direction front) {
        int minx = Integer.MAX_VALUE, maxx = Integer.MIN_VALUE, minz = Integer.MAX_VALUE, maxz = Integer.MIN_VALUE, maxy = Integer.MIN_VALUE;
        for (BlockPos c : p.cells.keySet()) { minx = Math.min(minx, c.getX()); maxx = Math.max(maxx, c.getX()); minz = Math.min(minz, c.getZ()); maxz = Math.max(maxz, c.getZ()); maxy = Math.max(maxy, c.getY()); }
        int cx = (minx + maxx) / 2, cz = (minz + maxz) / 2, depth = maxz - minz + 1;
        Rotation rot = switch (front) { case EAST -> Rotation.CLOCKWISE_90; case SOUTH -> Rotation.CLOCKWISE_180; case WEST -> Rotation.COUNTERCLOCKWISE_90; default -> Rotation.NONE; };
        BlockPos o = origin.relative(front.getOpposite(), depth / 2); // push the building away from the player, front faces the player
        Map<BlockPos, BlockState> world = new HashMap<>();
        int wminx = Integer.MAX_VALUE, wmaxx = Integer.MIN_VALUE, wminz = Integer.MAX_VALUE, wmaxz = Integer.MIN_VALUE;
        for (var e : p.cells.entrySet()) {
            BlockPos c = e.getKey(); int lx = c.getX() - cx, lz = c.getZ() - cz, rx, rz;
            switch (rot) { case CLOCKWISE_90 -> { rx = -lz; rz = lx; } case CLOCKWISE_180 -> { rx = -lx; rz = -lz; } case COUNTERCLOCKWISE_90 -> { rx = lz; rz = -lx; } default -> { rx = lx; rz = lz; } }
            BlockPos w = o.offset(rx, c.getY(), rz);
            world.put(w, e.getValue().rotate(rot));
            wminx = Math.min(wminx, w.getX()); wmaxx = Math.max(wmaxx, w.getX()); wminz = Math.min(wminz, w.getZ()); wmaxz = Math.max(wmaxz, w.getZ());
        }
        int cap = AiConfig.BUILD_MAX_BLOCKS.get() * 2;
        List<Placement> clear = new ArrayList<>(), found = new ArrayList<>(), blocks = new ArrayList<>();
        if (AiConfig.BUILD_CLEAR_SITE.get()) {
            outer:
            for (int x = wminx; x <= wmaxx; x++) for (int z = wminz; z <= wmaxz; z++) for (int y = o.getY() + 1; y <= o.getY() + maxy + 2; y++) {
                BlockPos q = new BlockPos(x, y, z);
                if (world.containsKey(q) || !lvl.hasChunkAt(q)) continue;
                BlockState s = lvl.getBlockState(q);
                if (!s.isAir() && !s.is(Blocks.BEDROCK)) { clear.add(new Placement(q, AIR)); if (clear.size() > cap) break outer; }
            }
        }
        for (var e : world.entrySet()) {
            BlockPos w = e.getKey();
            if (w.getY() == o.getY() && !e.getValue().isAir()) {
                for (int d = 1; d <= 8; d++) {
                    BlockPos b = w.below(d);
                    if (world.containsKey(b) || !lvl.hasChunkAt(b)) break;
                    BlockState s = lvl.getBlockState(b);
                    if (s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty()) found.add(new Placement(b, Blocks.COBBLESTONE.defaultBlockState())); else break;
                }
            }
            BlockState cur = lvl.getBlockState(w);
            if (e.getValue().isAir() && cur.isAir()) continue;
            blocks.add(new Placement(w, e.getValue()));
        }
        blocks.sort(Comparator.<Placement>comparingInt(x -> x.pos().getY()).thenComparingInt(x -> x.pos().getX()).thenComparingInt(x -> x.pos().getZ()));
        found.sort(Comparator.comparingInt(x -> x.pos().getY()));
        List<Placement> all = new ArrayList<>(clear.size() + found.size() + blocks.size());
        all.addAll(clear); all.addAll(found); all.addAll(blocks);
        return new Result(all, o, depth);
    }
    private Build() {}
}
