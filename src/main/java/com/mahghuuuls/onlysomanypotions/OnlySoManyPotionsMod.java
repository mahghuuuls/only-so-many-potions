package com.mahghuuuls.onlysomanypotions;

import com.mahghuuuls.onlysomanypotions.command.OsmpCommand;
import com.mahghuuuls.onlysomanypotions.config.GameplayConfig;
import com.mahghuuuls.onlysomanypotions.network.NetworkHandler;
import com.mahghuuuls.onlysomanypotions.server.PlayerPotionStateManager;
import com.mahghuuuls.onlysomanypotions.server.ServerRestrictionEventHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(
        modid = Tags.MOD_ID,
        name = Tags.MOD_NAME,
        version = Tags.VERSION,
        dependencies = OnlySoManyPotionsMod.DEPENDENCIES,
        guiFactory = "com.mahghuuuls.onlysomanypotions.client.ModGuiFactory"
)
public class OnlySoManyPotionsMod {
    // Shipping minimums use inclusive unbounded ranges; MixinBooter 12.1 matches the target Cleanroom runtime.
    public static final String DEPENDENCIES = "required-after:forge@[14.23.5.2847,);required-after:mixinbooter@[12.1,)";
    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_ID);

    @SidedProxy(
            clientSide = "com.mahghuuuls.onlysomanypotions.client.ClientProxy",
            serverSide = "com.mahghuuuls.onlysomanypotions.CommonProxy"
    )
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LOGGER.info("Initializing {} {}", Tags.MOD_NAME, Tags.VERSION);
        GameplayConfig.init(event.getModConfigurationDirectory());
        NetworkHandler.init();
        proxy.preInit(event.getModConfigurationDirectory());
        MinecraftForge.EVENT_BUS.register(new ServerRestrictionEventHandler());
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        GameplayConfig.validateRegistries();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new OsmpCommand());
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        PlayerPotionStateManager.flushAllOnline(FMLCommonHandler.instance().getMinecraftServerInstance());
        PlayerPotionStateManager.clearCache();
    }
}
