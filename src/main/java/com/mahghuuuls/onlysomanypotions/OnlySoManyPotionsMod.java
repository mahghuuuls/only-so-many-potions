package com.mahghuuuls.onlysomanypotions;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(
        modid = Tags.MOD_ID,
        name = Tags.MOD_NAME,
        version = Tags.VERSION,
        dependencies = OnlySoManyPotionsMod.DEPENDENCIES
)
public class OnlySoManyPotionsMod {
    // Shipping minimums use inclusive unbounded ranges; MixinBooter 12.1 matches the target Cleanroom runtime.
    public static final String DEPENDENCIES = "required-after:forge@[14.23.5.2847,);required-after:mixinbooter@[12.1,)";
    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_ID);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LOGGER.info("Initializing {} {}", Tags.MOD_NAME, Tags.VERSION);
    }
}
