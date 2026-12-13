package com.mindcraft.ai;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(MindCraftAI.MODID)
public class MindCraftAI {
    public static final String MODID = "mindcraftai";
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MODID);
    public static final RegistryObject<MenuType<NpcMenu>> NPC_MENU = MENUS.register("npc_inventory", () -> IForgeMenuType.create((id, inv, data) -> {
        Entity e = inv.player.level().getEntity(data.readInt());
        if (!(e instanceof AiNpcEntity n)) throw new IllegalStateException("NPC not found");
        return new NpcMenu(id, inv, n);
    }));
    public static final RegistryObject<EntityType<AiNpcEntity>> NPC = ENTITIES.register("ai_npc",
            () -> EntityType.Builder.of(AiNpcEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).build("ai_npc"));
    public static final RegistryObject<Item> WAND = ITEMS.register("ai_creation_wand",
            () -> new AiCreationWand(new Item.Properties().stacksTo(1)));

    public MindCraftAI() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        MENUS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(NPC.get(), AiNpcEntity.createAttributes().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(WAND);
        });
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(Net::init));
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, AiConfig.SPEC);
    }
}
