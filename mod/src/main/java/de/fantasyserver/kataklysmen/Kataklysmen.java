package de.fantasyserver.kataklysmen;

import com.mojang.logging.LogUtils;
import de.fantasyserver.kataklysmen.arena.ArenaEvents;
import de.fantasyserver.kataklysmen.boss.AufgabenErkennung;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.KataklysmenCommands;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.net.Net;
import de.fantasyserver.kataklysmen.sturm.Sturmfront;
import de.fantasyserver.kataklysmen.sturm.SturmaugeEntity;
import de.fantasyserver.kataklysmen.winter.EwigerWinter;
import de.fantasyserver.kataklysmen.winter.WinterherzEntity;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(Kataklysmen.MODID)
public class Kataklysmen {
    public static final String MODID = "kataklysmen";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Kataklysmen(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, KataklysmenConfig.SPEC);
        modBus.addListener(Net::register);
        modBus.addListener(de.fantasyserver.kataklysmen.net.ConfigPayload.Sync::onReload);
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.net.ConfigPayload.Sync.class);
        NeoForge.EVENT_BUS.register(CataclysmManager.class);
        NeoForge.EVENT_BUS.register(ArenaEvents.class);
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.arena.Flugverbot.class);
        NeoForge.EVENT_BUS.register(Debuffs.class);
        NeoForge.EVENT_BUS.register(AufgabenErkennung.class);
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.boss.Kampfregeln.class);
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.boss.Diener.class);
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.item.OmenBeute.class);
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.item.EventMaterial.class);
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.core.EventMobs.class);
        NeoForge.EVENT_BUS.register(Sturmfront.class);
        Sturmfront.init();
        SturmaugeEntity.registriere();
        NeoForge.EVENT_BUS.register(EwigerWinter.class);
        EwigerWinter.init();
        WinterherzEntity.registriere();
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.asche.Aschesommer.class);
        de.fantasyserver.kataklysmen.asche.Aschesommer.init();
        de.fantasyserver.kataklysmen.asche.GlutfuerstEntity.registriere();
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.wucherung.Wucherung.class);
        de.fantasyserver.kataklysmen.wucherung.Wucherung.init();
        de.fantasyserver.kataklysmen.wucherung.UrwuchsEntity.registriere();
        NeoForge.EVENT_BUS.register(de.fantasyserver.kataklysmen.nacht.EwigeNacht.class);
        de.fantasyserver.kataklysmen.nacht.EwigeNacht.init();
        de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity.registriere();
        NeoForge.EVENT_BUS.addListener(KataklysmenCommands::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
