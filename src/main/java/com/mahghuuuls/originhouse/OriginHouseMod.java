package com.mahghuuuls.originhouse;

import com.mahghuuuls.originhouse.arrival.FirstArrival;
import com.mahghuuuls.originhouse.config.HouseSettings;
import com.mahghuuuls.originhouse.placement.HousePlacement;
import com.mahghuuuls.originhouse.world.HouseInitialization;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;

@Mod(
        modid = Tags.MOD_ID,
        name = Tags.MOD_NAME,
        version = Tags.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        acceptableRemoteVersions = "*",
        dependencies = "required-after:structureabstractions@[1.2.0,)"
)
public final class OriginHouseMod {
    private HousePlacement placement;
    private World freshOverworld;
    private WorldServer activeWorld;
    private FirstArrival arrival;
    private HouseInitialization initialization;

    @Mod.EventHandler
    public void configure(FMLPreInitializationEvent event) {
        HouseSettings settings = HouseSettings.load(event.getSuggestedConfigurationFile());
        placement = new HousePlacement(settings, event.getModConfigurationDirectory());
        MinecraftForge.EVENT_BUS.register(placement);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Mod.EventHandler
    public void validate(FMLLoadCompleteEvent event) {
        placement.validate();
    }

    @SubscribeEvent
    public void creatingSpawn(WorldEvent.CreateSpawnPosition event) {
        World world = event.getWorld();
        if (!world.isRemote && world.provider.getDimension() == 0) {
            freshOverworld = world;
        }
    }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent event) {
        activeWorld = FMLCommonHandler.instance().getMinecraftServerInstance().getWorld(0);
        initialization = new HouseInitialization(activeWorld);
        arrival = initialization.start(activeWorld, activeWorld == freshOverworld, placement);
        freshOverworld = null;
    }

    @SubscribeEvent
    public void loadingPlayer(PlayerEvent.LoadFromFile event) {
        if (arrival != null && event.getEntityPlayer().world == activeWorld) {
            arrival.load(event, activeWorld);
        }
    }

    @SubscribeEvent
    public void joined(PlayerLoggedInEvent event) {
        if (arrival != null && event.player instanceof EntityPlayerMP && event.player.world == activeWorld) {
            arrival.joined((EntityPlayerMP) event.player, activeWorld);
        }
    }

    @Mod.EventHandler
    public void stopped(FMLServerStoppedEvent event) {
        resetSession();
    }

    @SubscribeEvent
    public void unloaded(WorldEvent.Unload event) {
        if (event.getWorld() == activeWorld || event.getWorld() == freshOverworld) {
            resetSession();
        }
    }

    @SubscribeEvent
    public void saved(WorldEvent.Save event) {
        if (event.getWorld() == activeWorld && initialization != null) {
            initialization.saved();
        }
    }

    private void resetSession() {
        initialization = null;
        arrival = null;
        freshOverworld = null;
        activeWorld = null;
    }
}
