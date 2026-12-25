package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.loot.BarelyCoreLoot;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.neoforge.script.OiApi;
import com.itmecasey.oi.script.KubeJsBridge;
import com.itmecasey.oi.script.ModJsBridge;
import com.itmecasey.oi.script.ScriptEvents;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.common.Mod;

@Mod(ModInfo.ID)
public final class NeoForgeEntry {
    public NeoForgeEntry() {
        OiConfig.register();
        PainSounds.register();
        Content.register();
        Medical.register();
        for (var chest : Specs.read("/oi_chests.json").getAsJsonArray()) {
            // a pack turns these off by datapack
            BarelyCoreLoot.addTable(Identifier.withDefaultNamespace("chests/" + chest.getAsString()), Ids.id("extra/" + chest.getAsString()));
        }
        BarelyCoreEvents.reloadListener(Ids.id("item_stats"), new Specs());
        BarelyCorePayloads.playToClient(SpecsPayload.TYPE, SpecsPayload.CODEC, (payload, player) -> Specs.use(payload.files()));
        BarelyCoreEvents.datapackSync(player -> BarelyCorePayloads.sendToPlayer(player, Specs.payload()));
        BarelyCorePayloads.playToServer(TreatPayload.TYPE, TreatPayload.CODEC, Treatment::start);
        BarelyCoreEvents.serverTick(Medical::tick);
        BarelyCoreEvents.serverTick(Treatment::tick);
        BarelyCoreEvents.serverStopping(server -> {
            Medical.clear();
            Treatment.clear();
        });
        BarelyCoreEvents.playerRespawn((player, alive) -> Medical.respawn(player));
        // optional scripting: without ModJS or KubeJS neither does anything
        ModJsBridge.install(type -> {
            ScriptEvents.clear(type);
            return new OiApi(type);
        });
        KubeJsBridge.install(BarelyCoreMods.gameDir());
        BarelyCoreEvents.serverStarted(OiApi::server);
        BarelyCoreEvents.serverStarted(server -> TheaterLink.connect());
        BarelyCoreEvents.serverStarted(server -> ArmoryLink.connect());
        BarelyCoreEvents.serverStopping(server -> OiApi.server(null));
        BarelyCoreEvents.commands((dispatcher, context) -> OiCommands.register(dispatcher));
        // OI_SELFTEST runs ours alone beside other mods of ours, whose release jars stop on MOD_SELFTEST
        if (System.getenv("MOD_SELFTEST") != null || System.getenv("OI_SELFTEST") != null) {
            try {
                Class.forName("com.itmecasey.oi.neoforge.dev.SelfTest").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("MOD_SELFTEST is set but the self test is not in this build (run with -PdevTools)", e);
            }
        }
    }
}
