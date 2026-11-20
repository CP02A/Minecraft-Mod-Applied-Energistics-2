package appeng.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import appeng.fabric.shim.DataMapLoader;
import appeng.fabric.shim.client.ClientShimLoader;

/**
 * Fabric client entrypoint of AE2: sets up the client side of the shim.
 */
public class AE2FabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(DataMapLoader.SyncPayload.TYPE, (payload, context) -> payload
                .apply(context.player().registryAccess(), context.client().hasSingleplayerServer()));
        ClientShimLoader.init();
    }
}
