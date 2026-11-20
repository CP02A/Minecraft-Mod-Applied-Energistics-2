package appeng.fabric.shim.transfer;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.TransferVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import appeng.shim.neoforged.neoforge.transfer.ResourceHandler;
import appeng.shim.neoforged.neoforge.transfer.resource.Resource;
import appeng.shim.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * Exposes a Fabric storage as a NeoForge resource handler. The indices of storages that aren't slotted are their non-empty views (as of the
 * last call to {@link #size()}); index based insertions and extractions of such storages go to the whole storage.
 */
public class FabricStorageResourceHandler<R extends Resource, V extends TransferVariant<?>> implements ResourceHandler<R> {

    private final Storage<V> storage;
    private final ResourceConversion<R, V> conversion;

    public FabricStorageResourceHandler(Storage<V> storage, ResourceConversion<R, V> conversion) {
        this.storage = storage;
        this.conversion = conversion;
    }

    public Storage<V> getStorage() {
        return storage;
    }

    static net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext toFabric(TransactionContext transaction) {
        return (net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext) ((appeng.shim.neoforged.neoforge.transfer.transaction.Transaction) transaction).nativeHandle();
    }

    /**
     * The non-empty views of a storage that isn't slotted, captured by {@link #size()} so that callers iterating over the indices (such as AE2's
     * storage bus listing the contents) see every resource of the storage rather than only the first one.
     */
    @Nullable
    private List<StorageView<V>> views;

    private List<StorageView<V>> views(boolean refresh) {
        List<StorageView<V>> views = this.views;
        if (views == null || refresh) {
            views = new ArrayList<>();
            for (StorageView<V> view : storage.nonEmptyViews()) {
                views.add(view);
            }
            this.views = views;
        }
        return views;
    }

    @Nullable
    private StorageView<V> view(int index) {
        if (storage instanceof SlottedStorage<V> slotted) {
            return index < slotted.getSlotCount() ? slotted.getSlot(index) : null;
        }
        List<StorageView<V>> views = views(false);
        return index < views.size() ? views.get(index) : null;
    }

    @Override
    public int size() {
        if (storage instanceof SlottedStorage<V> slotted) {
            return slotted.getSlotCount();
        }
        //Report at least one index, like an empty single slot storage
        return Math.max(1, views(true).size());
    }

    @Override
    public R getResource(int index) {
        StorageView<V> view = view(index);
        return view == null || view.isResourceBlank() ? conversion.emptyResource() : conversion.toResource(view.getResource());
    }

    @Override
    public long getAmountAsLong(int index) {
        StorageView<V> view = view(index);
        return view == null || view.isResourceBlank() ? 0 : view.getAmount() / conversion.scale();
    }

    @Override
    public long getCapacityAsLong(int index, R resource) {
        StorageView<V> view = view(index);
        return view == null ? 0 : view.getCapacity() / conversion.scale();
    }

    @Override
    public boolean isValid(int index, R resource) {
        //Fabric storages don't expose validity checks
        return storage.supportsInsertion();
    }

    @Override
    public int insert(int index, R resource, int amount, TransactionContext transaction) {
        if (storage instanceof SlottedStorage<V> slotted) {
            return index < slotted.getSlotCount() ? transfer(slotted.getSlot(index), resource, amount, transaction, true) : 0;
        }
        return insert(resource, amount, transaction);
    }

    @Override
    public int insert(R resource, int amount, TransactionContext transaction) {
        return transfer(storage, resource, amount, transaction, true);
    }

    @Override
    public int extract(int index, R resource, int amount, TransactionContext transaction) {
        if (storage instanceof SlottedStorage<V> slotted) {
            return index < slotted.getSlotCount() ? transfer(slotted.getSlot(index), resource, amount, transaction, false) : 0;
        }
        return extract(resource, amount, transaction);
    }

    @Override
    public int extract(R resource, int amount, TransactionContext transaction) {
        return transfer(storage, resource, amount, transaction, false);
    }

    /**
     * Transfers whole NeoForge units only: if the Fabric storage moves a partial unit, the transfer is redone with the amount rounded down.
     */
    private int transfer(Storage<V> target, R resource, int amount, TransactionContext transaction, boolean insert) {
        if (amount <= 0 || resource.isEmpty()) {
            return 0;
        }
        V variant = conversion.toVariant(resource);
        long scale = conversion.scale();
        net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext fabric = toFabric(transaction);
        long moved;
        try (Transaction nested = fabric.openNested()) {
            moved = insert ? target.insert(variant, amount * scale, nested) : target.extract(variant, amount * scale, nested);
            if (moved % scale == 0) {
                nested.commit();
                return (int) (moved / scale);
            }
        }
        long whole = moved / scale * scale;
        if (whole == 0) {
            return 0;
        }
        try (Transaction nested = fabric.openNested()) {
            moved = insert ? target.insert(variant, whole, nested) : target.extract(variant, whole, nested);
            if (moved == whole) {
                nested.commit();
                return (int) (whole / scale);
            }
        }
        return 0;
    }
}
