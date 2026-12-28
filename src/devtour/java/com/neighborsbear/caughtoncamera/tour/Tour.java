package com.neighborsbear.caughtoncamera.tour;

import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.api.PhotoRecord;
import com.neighborsbear.caughtoncamera.api.PhotoRecords;
import de.maxhenkel.camera.Main;
import de.maxhenkel.camera.entities.ImageEntity;
import de.maxhenkel.camera.inventory.AlbumInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** -Dcaughtoncamera.tour=true 로 켜면 실제 월드에서 Camera Mod로 사진을 찍어 보고, 기록을 검사하고, 화면을 찍은 뒤 끝낸다. */
@EventBusSubscriber(modid = CaughtOnCamera.ID, value = Dist.CLIENT)
public final class Tour {
    private record Step(int ticks, Runnable run) {}

    private static final boolean ON = "true".equals(System.getProperty("caughtoncamera.tour"));
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<ItemStack> PHOTOS = new ArrayList<>();
    private static boolean created, planned;
    private static int wait, next, failed;
    private static BlockPos village, stage;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON) return;
        if (!created) {
            if (mc.screen instanceof TitleScreen) {
                created = true;
                createWorld(mc);
            }
            return;
        }
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) return;
        if (!planned) {
            planned = true;
            plan();
            wait = 40;
        }
        if (--wait > 0) return;
        if (next >= STEPS.size()) {
            CaughtOnCamera.LOG.info("TOUR DONE, failed: {}", failed);
            mc.stop();
            return;
        }
        Step step = STEPS.get(next++);
        step.run.run();
        wait = step.ticks;
    }

    private static void createWorld(Minecraft mc) {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        LevelSettings settings = new LevelSettings("tour", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("tour-" + System.currentTimeMillis(), settings, new WorldOptions(20261228L, true, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(), mc.screen);
    }

    private static void server(BiConsumer<ServerLevel, ServerPlayer> job) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            try {
                job.accept(player.serverLevel(), player);
            } catch (Throwable e) {
                failed++;
                CaughtOnCamera.LOG.error("TOUR FAIL", e);
            }
        });
    }

    private static void add(int ticks, Runnable run) {
        STEPS.add(new Step(ticks, run));
    }

    private static void check(String what, boolean ok) {
        if (!ok) failed++;
        CaughtOnCamera.LOG.info("TOUR {} {}", ok ? "ok" : "FAIL", what);
    }

    private static void shoot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), text -> {});
    }


    private static void stand(ServerLevel level, ServerPlayer player, BlockPos pos, float yaw, float pitch) {
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, pitch);
    }

    /** 진짜 플레이어처럼 카메라를 두 번 눌러 찍고, 사진이 오면 검사한다 */
    private static void takePhoto(String name, int zoom, Predicate<PhotoRecord> expected) {
        Minecraft mc = Minecraft.getInstance();
        add(10, () -> server((level, player) -> {
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Main.CAMERA.get()));
            player.getInventory().setItem(1, new ItemStack(Items.PAPER, 16));
            player.getInventory().selected = 0;
        }));
        add(20, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
        for (int i = 0; i < Math.abs(zoom); i++)
            add(1, () -> NeoForge.EVENT_BUS.post(new InputEvent.MouseScrollingEvent(0, Integer.signum(zoom), false, false, false, 0, 0)));
        add(20, () -> shoot(name + "-viewfinder"));
        add(120, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
        add(5, () -> server((level, player) -> {
            ItemStack photo = player.getInventory().items.stream().filter(s -> s.is(Main.IMAGE.get())).findFirst().orElse(ItemStack.EMPTY).copy();
            PHOTOS.add(photo);
            PhotoRecord record = PhotoRecords.get(photo).orElse(null);
            CaughtOnCamera.LOG.info("TOUR {} {}", name, record);
            check(name, record != null && expected.test(record));
        }));
    }

    private static boolean mob(PhotoRecord record, EntityType<?> type, int count) {
        return record.subjects().stream().filter(s -> s.type().equals(EntityType.getKey(type)) && s.name().isEmpty()).mapToInt(PhotoRecord.Subject::count).sum() == count;
    }

    private static boolean place(PhotoRecord record, PhotoRecord.PlaceKind kind) {
        return record.places().stream().anyMatch(p -> p.kind() == kind);
    }

    /** 마을을 배경으로 소개용 장면을 찍는다. -Plogo */
    private static void scenery() {
        Direction[] sides = {Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST};
        for (Direction side : sides) {
            for (int far : new int[]{30, 48}) {
                add(100, () -> server((level, player) -> {
                    level.setDayTime(24000 * 11 + 1500);
                    BlockPos from = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, village.relative(side, far));
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                    BlockPos cowAt = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, from.relative(side.getOpposite(), 3).relative(side.getClockWise(), 1));
                    Mob cow = put(level, EntityType.COW, cowAt);
                    float yaw = side.toYRot();
                    cow.setYRot(yaw);
                    cow.setYBodyRot(yaw + 25);
                    cow.setYHeadRot(yaw);
                    player.teleportTo(level, from.getX() + 0.5, cowAt.getY() + 0.3, from.getZ() + 0.5, side.getOpposite().toYRot(), 2);
                }));
                add(5, () -> Minecraft.getInstance().options.hideGui = true);
                add(5, () -> shoot("logo-" + side.getName() + far));
            }
        }
    }

    /** 소개 글에 쓸 그림. -Pshowcase -Palone */
    private static void showcase() {
        Minecraft mc = Minecraft.getInstance();
        add(100, () -> server((level, player) -> {
            level.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, level.getServer());
            level.setDayTime(24000 * 11 + 1500);
            stage = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, village.relative(Direction.NORTH, 48));
            BlockPos cowAt = top(level, stage.offset(2, 0, 6));
            put(level, EntityType.COW, cowAt).setYBodyRot(150);
            put(level, EntityType.SHEEP, top(level, stage.offset(-3, 0, 8))).setYBodyRot(200);
            put(level, EntityType.CAT, top(level, stage.offset(0, 0, 4))).setCustomName(Component.literal("Biscuit"));
            level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(stage).inflate(12)).forEach(m -> m.setYHeadRot(m.yBodyRot));
            stand(level, player, stage, 0, 4);
        }));
        takePhoto("showcase", 0, r -> !r.subjects().isEmpty());
        add(20, () -> server((level, player) -> {
            player.getInventory().clearContent();
            player.getInventory().setItem(0, PHOTOS.getFirst().copy());
        }));
        add(40, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
        add(5, () -> shoot("photo"));
        add(20, () -> mc.setScreen(new TooltipScreen(mc.player.getMainHandItem())));
        add(5, () -> shoot("tooltip"));
        add(5, () -> mc.setScreen(null));
        add(60, () -> server((level, player) -> {
            // 오두막 벽
            BlockPos wall = stage.offset(-20, 3, 0);
            for (BlockPos p : BlockPos.betweenClosed(wall.offset(-5, -1, -1), wall.offset(5, 5, 7))) {
                boolean floor = p.getY() < wall.getY(), roof = p.getY() == wall.getY() + 5, side = Math.abs(p.getX() - wall.getX()) == 5 || p.getZ() == wall.getZ() - 1;
                level.setBlockAndUpdate(p, (floor ? Blocks.SPRUCE_PLANKS : roof ? Blocks.STRIPPED_SPRUCE_WOOD : side ? Blocks.OAK_PLANKS : Blocks.AIR).defaultBlockState());
            }
            for (int x : new int[]{-4, 4}) {
                level.setBlockAndUpdate(wall.offset(x, 0, 0), Blocks.BARREL.defaultBlockState());
                level.setBlockAndUpdate(wall.offset(x, 1, 0), Blocks.LANTERN.defaultBlockState());
            }
            ImageEntity frame = new ImageEntity(level);
            frame.setFacing(Direction.SOUTH);
            frame.setImagePosition(wall.offset(-2, 1, 0));
            frame.setFrameWidth(5);
            frame.setFrameHeight(3);
            ItemStack photo = PHOTOS.getFirst().copy();
            photo.set(DataComponents.CUSTOM_NAME, Component.literal("Our first village"));
            frame.setItem(photo);
            frame.setImageUUID(PhotoRecords.get(photo).orElseThrow().photo());
            level.addFreshEntity(frame);
            player.getInventory().clearContent();
            stand(level, player, wall.offset(0, 0, 5), 180, -8);
        }));
        add(5, () -> mc.getToasts().clear());
        add(5, () -> shoot("frame"));
    }

    private static BlockPos top(ServerLevel level, BlockPos pos) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
    }

    private static void plan() {
        Minecraft mc = Minecraft.getInstance();
        add(200, () -> server((level, player) -> {
            var plains = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(BuiltinStructures.VILLAGE_PLAINS);
            village = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(plains), player.blockPosition(), 100, false).getFirst();
            level.setDayTime(24000 * 11 + 6000);
            player.teleportTo(level, village.getX(), 120, village.getZ(), 0, 20);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));
        if (Boolean.getBoolean("caughtoncamera.showcase")) {
            showcase();
            return;
        }
        if (Boolean.getBoolean("caughtoncamera.logo")) {
            scenery();
            return;
        }
        add(100, () -> server((level, player) -> {
            // 마을 남쪽 밖 높은 곳에 무대를 만들고 북쪽 마을을 본다
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, village.offset(8, 0, 40));
            stage = new BlockPos(ground.getX(), ground.getY() + 12, ground.getZ());
            for (BlockPos p : BlockPos.betweenClosed(stage.offset(-9, -1, -9), stage.offset(9, -1, 9))) level.setBlockAndUpdate(p, Blocks.SMOOTH_STONE.defaultBlockState());
            stand(level, player, stage.offset(0, 0, 8), 180, 12);
            put(level, EntityType.COW, stage.offset(-3, 0, 0));
            put(level, EntityType.COW, stage.offset(-5, 0, -2));
            put(level, EntityType.SHEEP, stage.offset(3, 0, 0));
            put(level, EntityType.CAT, stage.offset(1, 0, 2)).setCustomName(Component.literal("나비"));
            // 벽 뒤의 돼지와 등 뒤의 닭은 기록되면 안 된다
            put(level, EntityType.PIG, stage.offset(6, 0, -5));
            for (BlockPos p : BlockPos.betweenClosed(stage.offset(4, 0, -4), stage.offset(8, 2, -4))) level.setBlockAndUpdate(p, Blocks.BRICKS.defaultBlockState());
            put(level, EntityType.CHICKEN, stage.offset(0, 0, 9).east(2));
            // Colony Dynasty와 함께 켜면 마을 주민은 MCA 주민이다
            if (ModList.get().isLoaded("mca")) put(level, mcaVillager(), stage.offset(-2, 0, 3));
            // 식물: 양귀비와 참나무는 보이고, 파란 난초는 벽 뒤, 위더 장미는 등 뒤에 있다
            plant(level, stage.offset(2, 0, 4), Blocks.POPPY);
            plant(level, stage.offset(7, 0, -5), Blocks.BLUE_ORCHID);
            plant(level, stage.offset(-2, 0, 9), Blocks.WITHER_ROSE);
            level.setBlockAndUpdate(stage.offset(-6, 0, -6), Blocks.OAK_LOG.defaultBlockState());
            level.setBlockAndUpdate(stage.offset(-6, 1, -6), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
            // 유리 뒤의 토끼는 보인다
            put(level, EntityType.RABBIT, stage.offset(-1, 0, -3));
            level.setBlockAndUpdate(stage.offset(-1, 0, -2), Blocks.GLASS.defaultBlockState());
        }));
        takePhoto("village", 0, r -> (!ModList.get().isLoaded("mca") || r.subjects().stream().anyMatch(s -> s.type().getNamespace().equals("mca"))) && mob(r, EntityType.COW, 2) && mob(r, EntityType.SHEEP, 1) && mob(r, EntityType.PIG, 0) && mob(r, EntityType.CHICKEN, 0)
                && mob(r, EntityType.RABBIT, 1) && r.subjects().stream().anyMatch(s -> s.name().equals(java.util.Optional.of("나비")))
                && place(r, PhotoRecord.PlaceKind.STRUCTURE) && (!ModList.get().isLoaded("ruralroutes") || place(r, PhotoRecord.PlaceKind.TRADE_STATION)));
        // 확대하면 왼쪽 끝의 소 한 마리가 화면 밖으로 나간다
        add(20, () -> server((level, player) -> stand(level, player, stage.offset(0, 0, 8), 180, 8)));
        takePhoto("zoomed", 9, r -> mob(r, EntityType.COW, 1) && mob(r, EntityType.SHEEP, 1) && mob(r, EntityType.RABBIT, 1));
        if (ModList.get().isLoaded("fieldguide")) add(5, () -> server((level, player) -> Guide.check(player)));
        // 비 오는 밤, 정착지
        add(60, () -> server((level, player) -> {
            level.setDayTime(24000 * 12 + 15000);
            level.setWeatherParameters(0, 100000, true, false);
            if (ModList.get().isLoaded("minecolonies")) colony(level, player);
        }));
        takePhoto("rainy", 0, r -> r.weather() == PhotoRecord.Weather.RAIN && (!ModList.get().isLoaded("minecolonies") || place(r, PhotoRecord.PlaceKind.SETTLEMENT)));
        add(60, () -> server((level, player) -> {
            level.setDayTime(24000 * 11 + 6000);
            level.setWeatherParameters(100000, 0, false, false);
        }));
        showing(mc);
        nether();
    }

    private static void plant(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block flower) {
        level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(pos, flower.defaultBlockState());
    }

    private static Mob put(ServerLevel level, EntityType<? extends Mob> type, BlockPos pos) {
        Mob mob = type.spawn(level, pos, MobSpawnType.COMMAND);
        mob.setNoAi(true);
        return mob;
    }

    @SuppressWarnings("unchecked")
    private static EntityType<? extends Mob> mcaVillager() {
        return (EntityType<? extends Mob>) EntityType.byString("mca:female_villager").orElseThrow();
    }

    private static void showing(Minecraft mc) {
        add(20, () -> server((level, player) -> {
            player.getInventory().clearContent();
            player.getInventory().setItem(0, PHOTOS.getFirst().copy());
        }));
        add(40, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
        add(5, () -> shoot("show-photo"));
        add(5, () -> mc.setScreen(null));
        add(20, () -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
        add(5, () -> {
            var tip = mc.player.getMainHandItem().getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL);
            tip.forEach(line -> CaughtOnCamera.LOG.info("TOUR tooltip {}", line.getString()));
            check("photographer sees coordinates", tip.stream().anyMatch(line -> line.getString().startsWith("좌표")));
            ItemStack others = mc.player.getMainHandItem().copy();
            PhotoRecord r = PhotoRecords.get(others).orElseThrow();
            others.set(CaughtOnCamera.RECORD.get(), new PhotoRecord(r.photo(), java.util.UUID.randomUUID(), r.subjects(), r.places(), r.biome(), r.dimension(), r.dayTime(), r.weather(), r.position()));
            check("others do not", others.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL)
                    .stream().noneMatch(line -> line.getString().startsWith("좌표")));
            mc.setScreen(new TooltipScreen(mc.player.getMainHandItem()));
        });
        add(5, () -> {});
        add(5, () -> shoot("show-tooltip"));
        add(5, () -> mc.setScreen(null));
        // 앨범
        add(20, () -> server((level, player) -> {
            ItemStack album = new ItemStack(Main.ALBUM.get());
            AlbumInventory inside = new AlbumInventory(level.registryAccess(), album);
            for (int i = 0; i < PHOTOS.size(); i++) inside.setItem(i, PHOTOS.get(i).copy());
            check("album", PhotoRecords.inAlbum(level.registryAccess(), album).size() == PHOTOS.size());
            player.getInventory().setItem(0, album);
        }));
        add(40, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
        add(40, () -> mc.screen.mouseScrolled(0, 0, 0, 1));
        add(5, () -> shoot("show-album"));
        add(5, () -> mc.setScreen(null));
        // 독서대
        add(20, () -> server((level, player) -> {
            BlockPos pos = stage.offset(0, 0, 6);
            level.setBlockAndUpdate(pos, Blocks.LECTERN.defaultBlockState());
            net.minecraft.world.level.block.LecternBlock.tryPlaceBook(player, level, pos, level.getBlockState(pos), player.getMainHandItem());
            player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
        }));
        add(40, () -> {});
        add(5, () -> shoot("show-lectern"));
        add(5, () -> mc.player.closeContainer());
        // 액자
        add(20, () -> server((level, player) -> {
            BlockPos corner = stage.offset(-9, 0, 9);
            for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(0, 5, -8))) level.setBlockAndUpdate(p, Blocks.OAK_PLANKS.defaultBlockState());
            ImageEntity frame = new ImageEntity(level);
            frame.setFacing(Direction.EAST);
            frame.setImagePosition(corner.offset(1, 1, -2));
            frame.setFrameWidth(5);
            frame.setFrameHeight(3);
            ItemStack photo = PHOTOS.getFirst().copy();
            photo.set(DataComponents.CUSTOM_NAME, Component.literal("첫 여행"));
            frame.setItem(photo);
            frame.setImageUUID(PhotoRecords.get(photo).orElseThrow().photo());
            level.addFreshEntity(frame);
            player.getInventory().clearContent();
            stand(level, player, corner.offset(6, 0, -4), 90, 0);
        }));
        add(60, () -> {});
        add(5, () -> shoot("show-frame"));
    }

    private static void nether() {
        add(200, () -> server((level, player) -> {
            ServerLevel nether = level.getServer().getLevel(Level.NETHER);
            BlockPos floor = new BlockPos(0, 100, 0);
            for (BlockPos p : BlockPos.betweenClosed(floor.offset(-4, -1, -10), floor.offset(4, 4, 3)))
                nether.setBlockAndUpdate(p, (p.getY() < 100 ? Blocks.OBSIDIAN : Blocks.AIR).defaultBlockState());
            put(nether, EntityType.STRIDER, floor.offset(0, 0, -6));
            stand(nether, player, floor, 180, 5);
        }));
        takePhoto("nether", 0, r -> r.dimension() == Level.NETHER && r.dayTime().isEmpty() && mob(r, EntityType.STRIDER, 1));
        add(20, () -> server((level, player) -> player.getInventory().setItem(0, PHOTOS.getLast().copy())));
        add(40, () -> Minecraft.getInstance().gameMode.useItem(Minecraft.getInstance().player, InteractionHand.MAIN_HAND));
        add(5, () -> shoot("show-nether"));
    }

    private static void colony(ServerLevel level, Player player) {
        try {
            Class<?> type = Class.forName("com.minecolonies.api.colony.IColonyManager");
            Object colony = type.getMethod("createColony", ServerLevel.class, BlockPos.class, Player.class, String.class, String.class)
                    .invoke(type.getMethod("getInstance").invoke(null), level, stage, player, "곰탱이 마을", "Medieval Oak");
            CaughtOnCamera.LOG.info("TOUR colony {}", colony);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Field Guide가 없을 때 불러오지 않도록 따로 둔다 */
    private static final class Guide {
        static void check(ServerPlayer player) {
            var progress = FieldGuideProgressManager.getInstance().getProgress(player);
            for (String id : List.of("cow", "sheep", "rabbit", "pig", "chicken", "poppy", "oak_sapling", "blue_orchid", "wither_rose", "azalea_leaves")) {
                boolean has = progress.isUnlocked(ResourceLocation.withDefaultNamespace(id));
                Tour.check("field guide " + id + "=" + has, has == !List.of("pig", "chicken", "blue_orchid", "wither_rose", "azalea_leaves").contains(id));
            }
        }
    }

    private static final class TooltipScreen extends net.minecraft.client.gui.screens.Screen {
        private final ItemStack stack;

        TooltipScreen(ItemStack stack) {
            super(Component.empty());
            this.stack = stack;
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics graphics, int x, int y, float partial) {
            super.render(graphics, x, y, partial);
            graphics.renderTooltip(font, stack, width / 2 - 90, height / 2 - 40);
        }
    }
}
