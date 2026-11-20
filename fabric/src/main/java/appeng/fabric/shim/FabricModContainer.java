package appeng.fabric.shim;

import appeng.shim.neoforged.bus.api.BusBuilder;
import appeng.shim.neoforged.bus.api.IEventBus;
import appeng.shim.neoforged.fml.ModContainer;
import appeng.shim.neoforged.fml.event.IModBusEvent;
import appeng.shim.neoforged.neoforgespi.language.IModInfo;

/**
 * Container for a mod that uses the shim, with its own mod event bus.
 */
public final class FabricModContainer extends ModContainer {

    private final IEventBus eventBus;

    public FabricModContainer(IModInfo info) {
        super(info);
        this.eventBus = BusBuilder.builder()
              .markerType(IModBusEvent.class)
              .allowPerPhasePost()
              .build();
    }

    @Override
    public IEventBus getEventBus() {
        return eventBus;
    }
}
