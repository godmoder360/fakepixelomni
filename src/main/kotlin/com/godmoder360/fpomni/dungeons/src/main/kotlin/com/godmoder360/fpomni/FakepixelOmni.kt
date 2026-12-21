package com.godmoder360.fpomni

import com.godmoder360.fpomni.advisor.AlertsModule
import com.godmoder360.fpomni.advisor.GuideModule
import com.godmoder360.fpomni.advisor.MagicFindModule
import com.godmoder360.fpomni.advisor.SetupModule
import com.godmoder360.fpomni.config.ConfigManager
import com.godmoder360.fpomni.extras.CoordsModule
import com.godmoder360.fpomni.extras.DeathMarkerModule
import com.godmoder360.fpomni.extras.InfoHudModule
import com.godmoder360.fpomni.extras.LowEndModule
import com.godmoder360.fpomni.extras.ZoomModule
import com.godmoder360.fpomni.extras.ShortcutsModule
import com.godmoder360.fpomni.extras.SkillXpModule
import com.godmoder360.fpomni.extras.StatusModule
import com.godmoder360.fpomni.extras.ToolsModule
import com.godmoder360.fpomni.hud.HudStyleModule
import com.godmoder360.fpomni.extras.HealthModule
import com.godmoder360.fpomni.extras.PerformanceModule
import com.godmoder360.fpomni.extras.ReminderModule
import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Patterns
import com.godmoder360.fpomni.core.Recorder
import com.google.gson.GsonBuilder
import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.ForgeBridge
import com.godmoder360.fpomni.core.ModuleManager
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.OmniCommand
import com.godmoder360.fpomni.core.Scheduler
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.gui.ClickGuiModule
import com.godmoder360.fpomni.crimson.CrimsonModule
import com.godmoder360.fpomni.dungeons.BreakerModule
import com.godmoder360.fpomni.dungeons.BlessingsModule
import com.godmoder360.fpomni.dungeons.BuffBarsModule
import com.godmoder360.fpomni.dungeons.DungeonState
import com.godmoder360.fpomni.dungeons.PartyFinderModule
import com.godmoder360.fpomni.dungeons.PartyHudModule
import com.godmoder360.fpomni.fishing.SeaCreatureModule
import com.godmoder360.fpomni.inventory.ChestSearchModule
import com.godmoder360.fpomni.mining.ForgeModule
import com.godmoder360.fpomni.mining.HotmModule
import com.godmoder360.fpomni.mining.NucleusModule
import com.godmoder360.fpomni.slayers.BestiaryModule
import com.godmoder360.fpomni.slayers.SlayerModule
import com.godmoder360.fpomni.inventory.AccessoryModule
import com.godmoder360.fpomni.inventory.HowtoModule
import com.godmoder360.fpomni.inventory.ContainerWatcher
import com.godmoder360.fpomni.inventory.CraftingModule
import com.godmoder360.fpomni.inventory.LoadoutModule
import com.godmoder360.fpomni.inventory.MinionModule
import com.godmoder360.fpomni.inventory.StorageModule
import com.godmoder360.fpomni.social.RadialModule
import com.godmoder360.fpomni.social.SplitModule
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.SessionHudModule
import net.minecraftforge.client.ClientCommandHandler
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.fml.common.Mod
import net.minecraftforge.fml.common.event.FMLInitializationEvent
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import java.io.File

@Mod(
    modid = FakepixelOmni.MOD_ID,
    name = FakepixelOmni.NAME,
    version = FakepixelOmni.VERSION,
    clientSideOnly = true,
    acceptedMinecraftVersions = "[1.8.9]"
)
class FakepixelOmni {
    private lateinit var configDir: File

    @Mod.EventHandler
    fun preInit(event: FMLPreInitializationEvent) {
        val root = File(event.modConfigurationDirectory, MOD_ID)
        configDir = root
        ConfigManager.init(File(root, "config.json"))
        ProfileStore.init(File(root, "data"))
        // Before any feature reads a pattern.
        val rejected = Patterns.load(JsonStore.read(File(root, "patterns.json")))
        if (rejected.isNotEmpty()) log.warn("Ignored patterns: ${rejected.joinToString()}")
    }

    @Mod.EventHandler
    fun init(event: FMLInitializationEvent) {
        // Core services subscribe first so modules see up-to-date state.
        OmniCommand.registerBasics()
        GameData.init(configDir)
        Scheduler.register()
        SkyBlockState.register()
        Notifications.register()
        HudManager.register()

        // Feature modules. Later phases add one line each here.
        ModuleManager.add(ClickGuiModule)
        ModuleManager.add(SessionHudModule)
        // Storage first: the features after it read what it records.
        ContainerWatcher.register()
        ModuleManager.add(StorageModule)
        ModuleManager.add(MinionModule)
        ModuleManager.add(CraftingModule)
        ModuleManager.add(AccessoryModule)
        ModuleManager.add(LoadoutModule)
        ModuleManager.add(SplitModule)
        ModuleManager.add(RadialModule)

        Recorder.register()
        Commands.register("patterns", "/fpomni patterns - write patterns.json for editing") { _, reply ->
            val file = File(configDir, "patterns.json")
            JsonStore.write(file, GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(Patterns.export()))
            reply("Wrote ${file.path}; edit it and restart")
        }
        ModuleManager.add(ChestSearchModule)
        // Dungeon state first: the dungeon features read it.
        DungeonState.register()
        ModuleManager.add(PartyFinderModule)
        ModuleManager.add(PartyHudModule)
        ModuleManager.add(BlessingsModule)
        ModuleManager.add(BuffBarsModule)
        ModuleManager.add(SlayerModule)
        ModuleManager.add(BestiaryModule)
        ModuleManager.add(ForgeModule)
        ModuleManager.add(HotmModule)
        ModuleManager.add(NucleusModule)
        ModuleManager.add(SeaCreatureModule)
        ModuleManager.add(CrimsonModule)
        ModuleManager.add(BreakerModule)
        // Advisors read loadouts and storage, so they come after both.
        ModuleManager.add(SetupModule)
        ModuleManager.add(MagicFindModule)
        ModuleManager.add(GuideModule)
        ModuleManager.add(AlertsModule)
        ModuleManager.add(CoordsModule)
        ModuleManager.add(ReminderModule)
        ModuleManager.add(HealthModule)
        ModuleManager.add(PerformanceModule)
        ModuleManager.add(SkillXpModule)
        ModuleManager.add(StatusModule)
        ModuleManager.add(ShortcutsModule)
        ModuleManager.add(ToolsModule)
        ModuleManager.add(HowtoModule)
        ModuleManager.add(LowEndModule)
        ModuleManager.add(InfoHudModule)
        ModuleManager.add(DeathMarkerModule)
        ModuleManager.add(ZoomModule)
        ModuleManager.add(HudStyleModule)

        ConfigManager.load()
        MinecraftForge.EVENT_BUS.register(ForgeBridge)
        ClientCommandHandler.instance.registerCommand(OmniCommand())

        Runtime.getRuntime().addShutdownHook(Thread {
            ConfigManager.save()
            ProfileStore.flush()
            GameData.save()
            ConfigManager.writer.close()
        })
    }

    companion object {
        const val MOD_ID = "fpomni"
        const val NAME = "FakepixelOmni"
        const val VERSION = "1.6.0"
        val log: Logger = LogManager.getLogger(NAME)
    }
}
