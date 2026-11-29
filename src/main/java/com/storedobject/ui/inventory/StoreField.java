package com.storedobject.ui.inventory;

import com.storedobject.core.*;
import com.storedobject.ui.Application;
import com.storedobject.ui.ObjectField;

import java.util.List;

/**
 * Store field.
 *
 * @author Syam
 */
public class StoreField extends ObjectField<InventoryStore> {

    private final int storeCount;

    /**
     * Creates a store field using all stores or those belonging to the current entity.
     */
    public StoreField() {
        this((String) null);
    }

    /**
     * Creates a store field using all stores or those belonging to the current entity.
     *
     * @param label the field label
     */
    public StoreField(String label) {
        this(label, false);
    }

    /**
     * Creates a store field using all stores or those belonging to the current entity.
     *
     * @param label the field label
     * @param all whether to include all stores
     */
    public StoreField(String label, boolean all) {
        this(label, stores(Application.get(), all));
    }

    /**
     * Creates a store field with the specified choices.
     *
     * @param stores the available stores
     */
    public StoreField(List<InventoryStore> stores) {
        this(null, stores);
    }

    /**
     * Creates a store field with the specified label and choices.
     *
     * @param label the field label
     * @param stores the available stores
     */
    public StoreField(String label, List<InventoryStore> stores) {
        super(label, InventoryStore.class, stores, true);
        if(!stores.isEmpty()) {
            setValue(stores.getFirst());
        }
        storeCount = stores.size();
    }

    private static List<InventoryStore> stores(Application a, boolean all) {
        if(all) return StoredObject.list(InventoryStore.class, true).toList();
        return stores(a.getTransactionManager().getEntity());
    }

    private static List<InventoryStore> stores(SystemEntity systemEntity) {
        return StoredObject.list(InventoryStore.class, "SystemEntity=" + systemEntity.getId(), true).toList();
    }

    /**
     * Creates a field using stores linked to the user, or the entity's stores if none are linked.
     *
     * @param tm the transaction manager
     * @return the store field
     */
    public static StoreField create(TransactionManager tm) {
        return create(null, tm);
    }

    /**
     * Creates a labeled field using stores linked to the user, or the entity's stores if none are linked.
     *
     * @param label the field label
     * @param tm the transaction manager
     * @return the store field
     */
    public static StoreField create(String label, TransactionManager tm) {
        List<InventoryStore> stores = tm.getUser().listLinks(InventoryStore.class, true).toList();
        if(!stores.isEmpty()) return new StoreField(label, stores);
        return new StoreField(label, stores(tm.getEntity()));
    }

    /**
     * Get the number of stores available.
     * @return the number of stores available
     */
    public final int getStoreCount() {
        return storeCount;
    }
}
