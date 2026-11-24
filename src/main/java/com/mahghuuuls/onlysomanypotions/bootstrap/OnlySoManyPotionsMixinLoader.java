package com.mahghuuuls.onlysomanypotions.bootstrap;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import zone.rong.mixinbooter.IEarlyMixinLoader;

@IFMLLoadingPlugin.Name("OnlySoManyPotionsMixinLoader")
@IFMLLoadingPlugin.MCVersion("1.12.2")
public class OnlySoManyPotionsMixinLoader implements IFMLLoadingPlugin, IEarlyMixinLoader {
    @Override
    public List<String> getMixinConfigs() {
        return Collections.singletonList("mixins.onlysomanypotions.json");
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[0];
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Nullable
    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
        // No early injection data needed.
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
