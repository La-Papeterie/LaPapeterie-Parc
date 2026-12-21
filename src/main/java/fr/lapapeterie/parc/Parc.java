package fr.lapapeterie.parc;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import fr.lapapeterie.parc.coaster.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.List;

public class Parc implements ModInitializer {
    public static final String MODID = "lapapeterie_parc";
    static final List<Item> TAB = new ArrayList<>();

    // --- montagnes russes
    public static final Block SUPPORT = block("support_coaster", new AnchorBlock(anchorProps()));
    /** Collier flottant pour les loopings : le rail passe en son centre. */
    public static final Block ATTACHE = block("attache_rail", new AnchorBlock(anchorProps(), true));
    /** Support en béton pour les glissières d'eau. */
    public static final Block SUPPORT_BETON = block("support_beton", new AnchorBlock(anchorProps()));
    public static final Block CANAL = block("canal_eau", new CanalBlock(Properties.copy(Blocks.STONE).noOcclusion(), false));
    public static final Block CANAL_PENTE = block("canal_eau_pente", new CanalBlock(Properties.copy(Blocks.STONE).noOcclusion(), true));
    public static final Block MOTEUR_CHAINE = block("moteur_chaine", new ChainMotorBlock(Properties.copy(Blocks.IRON_BLOCK).noOcclusion()));
    public static final Block ATELIER = block("atelier_wagons", new AtelierBlock(Properties.copy(Blocks.IRON_BLOCK).noOcclusion()));
    public static final Block PUPITRE = block("pupitre", new ControlPanelBlock(Properties.copy(Blocks.IRON_BLOCK).noOcclusion()));
    public static final Block POTEAU = block("poteau_coaster", new PoteauBlock(Properties.copy(Blocks.IRON_BLOCK).noOcclusion()));
    public static final BlockEntityType<AnchorBlockEntity> ANCHOR_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("support"),
            BlockEntityType.Builder.of(AnchorBlockEntity::new, SUPPORT, ATTACHE, SUPPORT_BETON).build(null));
    public static final EntityType<CoasterTrain> TRAIN_TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("train_coaster"),
            EntityType.Builder.<CoasterTrain>of(CoasterTrain::new, MobCategory.MISC).sized(1.6F, 1.2F).clientTrackingRange(16).updateInterval(1)
                    .build("train_coaster"));
    public static final Item RAIL_PARCOURS = item("rail_parcours", new RailItem(TrackType.PARCOURS, new Item.Properties().stacksTo(1)));
    public static final Item RAIL_STATION = item("rail_station", new RailItem(TrackType.STATION, new Item.Properties().stacksTo(1)));
    public static final Item RAIL_DEPOT = item("rail_depot", new RailItem(TrackType.DEPOT, new Item.Properties().stacksTo(1)));
    public static final Item RAIL_FREIN = item("rail_frein", new RailItem(TrackType.FREIN, new Item.Properties().stacksTo(1)));
    public static final Item RAIL_EAU = item("rail_eau", new RailItem(TrackType.EAU, new Item.Properties().stacksTo(1)));
    public static final Item RAIL_GLISSE = item("rail_glisse", new RailItem(TrackType.GLISSE, new Item.Properties().stacksTo(1)));
    public static final Item RAIL_STATION_EAU = item("rail_station_eau", new RailItem(TrackType.STATION_EAU, new Item.Properties().stacksTo(1)));
    public static final Item RAIL_DEPOT_EAU = item("rail_depot_eau", new RailItem(TrackType.DEPOT_EAU, new Item.Properties().stacksTo(1)));
    public static final Item OUTIL_INCLINAISON = item("outil_inclinaison", new InclineToolItem(new Item.Properties().stacksTo(1)));
    public static final Item CHAINE = item("chaine_montee", new ChainItem(new Item.Properties()));
    public static final Item WAGON_TETE = item("wagon_tete", new WagonItem(true, new Item.Properties().stacksTo(16)));
    public static final Item WAGON = item("wagon", new WagonItem(false, new Item.Properties().stacksTo(16)));
    /** Barre de sécurité d'une place : modèle seul, dessiné et animé par le rendu du train. */
    public static final Item CHAINE_ROUE = Registry.register(BuiltInRegistries.ITEM, id("chaine_roue"), new Item(new Item.Properties()));
    public static final Item WAGON_PIECE = Registry.register(BuiltInRegistries.ITEM, id("wagon_piece"), new Item(new Item.Properties()));
    public static final Item WAGON_PERSO_TETE = Registry.register(BuiltInRegistries.ITEM, id("wagon_perso_tete"), new WagonItem(true, true, new Item.Properties().stacksTo(16)));
    public static final Item WAGON_PERSO = Registry.register(BuiltInRegistries.ITEM, id("wagon_perso"), new WagonItem(false, true, new Item.Properties().stacksTo(16)));
    public static final Item WAGON_BARRE = Registry.register(BuiltInRegistries.ITEM, id("wagon_barre"), new Item(new Item.Properties()));
    public static final SoundEvent SND_ROLL = sound("train.roll"), SND_CLACK = sound("train.clack"), SND_CHAIN = sound("train.chain"), SND_BRAKE = sound("train.brake"), SND_BARS = sound("train.bars");
    public static final Block BARRIERE = block("barriere_file", new FenceBlock(Properties.copy(Blocks.IRON_BARS).noOcclusion()));
    public static final Block GUICHET = block("guichet", new DecoBlock(Properties.copy(Blocks.OAK_PLANKS).noOcclusion()));
    public static final Block STAND_POPCORN = block("stand_popcorn", new DecoBlock(Properties.copy(Blocks.OAK_PLANKS).noOcclusion()));
    public static final Block STAND_BARBE_A_PAPA = block("stand_barbe_a_papa", new DecoBlock(Properties.copy(Blocks.OAK_PLANKS).noOcclusion()));
    public static final Block PANNEAU = block("panneau_parc", new DecoBlock(Properties.copy(Blocks.OAK_PLANKS).noOcclusion().noCollission()));
    public static final Block LAMPION = block("lampion", new LanternBlock(Properties.copy(Blocks.LANTERN)));
    public static final Block[] BALLONS = { ballon("rouge"), ballon("jaune"), ballon("bleu") };
    public static final Block[] DALLES = { dalle("rouge", MapColor.COLOR_RED), dalle("jaune", MapColor.COLOR_YELLOW),
            dalle("bleue", MapColor.COLOR_BLUE), dalle("verte", MapColor.COLOR_GREEN) };

    static Properties anchorProps() { return Properties.copy(Blocks.IRON_BLOCK).noOcclusion(); }

    public static ResourceLocation id(String p) { return new ResourceLocation(MODID, p); }

    static SoundEvent sound(String name) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id(name), SoundEvent.createVariableRangeEvent(id(name)));
    }

    static Item item(String name, Item item) { TAB.add(item); return Registry.register(BuiltInRegistries.ITEM, id(name), item); }

    static Block block(String name, Block b) {
        Registry.register(BuiltInRegistries.BLOCK, id(name), b);
        item(name, new BlockItem(b, new Item.Properties()));
        return b;
    }

    static Block ballon(String c) {
        return block("ballon_" + c, new BallonBlock(Properties.of().mapColor(MapColor.WOOL).instabreak().noCollission().noOcclusion()));
    }

    static Block dalle(String c, MapColor col) {
        return block("dalle_" + c, new Block(Properties.of().mapColor(col).instrument(NoteBlockInstrument.BASEDRUM).strength(1.5F, 6F)));
    }

    @Override public void onInitialize() {
        InclineToolItem.register();
        ControlPanelBlock.register();
        AtelierBlock.register();
        RailInteract.register();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("parc"), FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.lapapeterie_parc"))
                .icon(() -> new ItemStack(WAGON_TETE))
                .displayItems((p, out) -> TAB.forEach(out::accept)).build());
    }
}
