package dev.draconicarsenal;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Entry point for the independent GWRE / Saint's Dragons addon. */
@Mod(DraconicArsenal.MOD_ID)
public final class DraconicArsenal {
    public static final String MOD_ID = "draconic_arsenal";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MOD_ID);
    public static final RegistryObject<SoundEvent> PULSE = sound("storm_pulse");
    public static final RegistryObject<SoundEvent> GATHER = sound("storm_gather");
    public static final RegistryObject<SoundEvent> SWEEP = sound("storm_sweep");
    public static final RegistryObject<SoundEvent> OVERLOAD_LOOP = sound("storm_overload_loop");
    public static final RegistryObject<SoundEvent> FOCUS = sound("storm_focus");
    public static final RegistryObject<SoundEvent> LINK = sound("storm_link");
    public static final RegistryObject<SoundEvent> LOCK = sound("storm_lock");
    public static final RegistryObject<SoundEvent> BITE = sound("storm_bite");
    public static final RegistryObject<SoundEvent> CONTACT = sound("storm_contact");
    public static final RegistryObject<SoundEvent> FALL = sound("storm_fall");
    public static final RegistryObject<SoundEvent> HOWL = sound("storm_howl");
    public static final RegistryObject<SoundEvent> INHALE = sound("storm_inhale");
    public static final RegistryObject<SoundEvent> SURGE = sound("storm_surge");
    public static final RegistryObject<SoundEvent> TAIL = sound("storm_tail");
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    public static final RegistryObject<StormcallItem> STORMCALL = ITEMS.register("stormcall", StormcallItem::new);
    public static final RegistryObject<Item> RAEVYX_CELL = ITEMS.register("raevyx_cell", RaevyxCell::new);
    public static final RegistryObject<CindermawItem> CINDERMAW = ITEMS.register("cindermaw", CindermawItem::new);
    public static final RegistryObject<Item> IGNIVORUS_SHELL = ITEMS.register("ignivorus_shell",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()));
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.draconic_arsenal"))
            .icon(() -> new ItemStack(STORMCALL.get()))
            .displayItems((parameters, output) -> {
                output.accept(STORMCALL.get());
                output.accept(RAEVYX_CELL.get());
                output.accept(CINDERMAW.get());
                output.accept(IGNIVORUS_SHELL.get());
            })
            .build());
    public static final RegistryObject<EntityType<StormBreath>> BREATH = ENTITIES.register("storm_breath", () ->
            EntityType.Builder.<StormBreath>of(StormBreath::new, MobCategory.MISC)
                    .sized(0.1f, 0.1f).clientTrackingRange(6).updateInterval(2)
                    .noSave().noSummon().build(MOD_ID + ":storm_breath"));

    public static final RegistryObject<EntityType<CinderVolley>> CINDER_VOLLEY = ENTITIES.register("cinder_volley", () ->
            EntityType.Builder.<CinderVolley>of(CinderVolley::new, MobCategory.MISC)
                    .sized(.1f, .1f).clientTrackingRange(7).updateInterval(1)
                    .noSave().noSummon().build(MOD_ID + ":cinder_volley"));

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MOD_ID, name)));
    }

    public DraconicArsenal(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.CLIENT, StormHudConfig.SPEC);
        var bus = context.getModEventBus();
        SOUNDS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::addCreativeItems);
    }

    private void addCreativeItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(STORMCALL);
            event.accept(RAEVYX_CELL);
            event.accept(CINDERMAW);
            event.accept(IGNIVORUS_SHELL);
        }
    }
}
