package com.storedobject.core;

import com.storedobject.core.annotation.Column;
import com.storedobject.core.annotation.SetNotAllowed;

import java.math.BigDecimal;

/**
 * Represents a bin within a store where items can be stocked. (There can be a hierarchy of bins within
 * a store and thus, each bin can have a parent bin).
 *
 * @author Syam
 */
public class InventoryBin extends InventoryLocation {

    private Id storeId;
    private int pickingOrder;

    /**
     * Constructor.
     */
    public InventoryBin() {
    }

    public static void columns(Columns columns) {
        columns.add("Store", "id");
        columns.add("PickingOrder", "int");
    }

    public static void indices(Indices indices) {
        indices.add("Store, lower(Name)",true);
    }

    public static String[] displayColumns() {
    	return new String[] { "Name" };
    }

    public static String[] searchColumns() {
    	return new String[] { "Store.Name as Store", "Name as Bin" };
    }

    public static String[] browseColumns() {
    	return new String[] { "Name as Bin", "TypeDescription AS Type","PickingOrder", "Store.Name as Store" };
    }

    @Override
	public String getUniqueCondition() {
        return "Store=" + getStoreId() + " AND lower(Name)='" + getName().trim().toLowerCase()
                .replace("'", "''") + "'";
    }

    public void setStore(Id storeId) {
        if(!loading()) {
            throw new Set_Not_Allowed("Store");
        }
        this.storeId = storeId;
    }

    public void setStore(BigDecimal idValue) {
        setStore(new Id(idValue));
    }

    public void setStore(InventoryStore store) {
        setStore(store == null ? null : store.getId());
    }

    @SetNotAllowed
    @Column(style = "(any)", required = false)
    public Id getStoreId() {
        return storeId;
    }

    public InventoryStore getStore() {
        if(getTransaction() != null) {
            return get(getTransaction(), InventoryStore.class, storeId,true);
        }
        return InventoryStore.getStore(storeId);
    }

    public void setPickingOrder(int pickingOrder) {
        this.pickingOrder = pickingOrder;
    }

    @Column(required = false)
    public int getPickingOrder() {
        return pickingOrder;
    }

    @Override
	public void validateData(TransactionManager tm) throws Exception {
        storeId = tm.checkTypeAny(this, storeId, InventoryStore.class, false);
        super.validateData(tm);
    }

    @Override
    public void validateUpdate() throws Exception {
        super.validateUpdate();
        if(this instanceof InventoryReservedBin) {
            return;
        }
        for(InventoryReservedBin b: list(InventoryReservedBin.class, "Bin=" + getId())) {
            b.illegal = false;
            b.save(getTransaction());
        }
    }

    public static InventoryBin get(String name, InventoryStore store) {
        if(store == null) {
            return null;
        }
    	name = name == null ? "" : name.trim().toLowerCase();
    	InventoryBin loc = list(InventoryBin.class, "Store=" + store.getId() + " AND lower(Name)='" + name
                + "'", true).filter(b -> !(b instanceof InventoryReservedBin)).single(false);
    	if(loc != null) {
    		return loc;
    	}
    	loc = list(InventoryBin.class, "Store=" + store.getId() + " AND lower(Name) LIKE '" + name
                + "%'", true).filter(b -> !(b instanceof InventoryReservedBin)).single(false);
    	return loc;
    }

    public static ObjectIterator<InventoryBin> list(String name, InventoryStore store) {
        if(store == null) {
            return ObjectIterator.create();
        }
        name = name == null ? "" : name.trim().toLowerCase();
        return list(InventoryBin.class, "Store=" + store.getId() + " AND lower(Name) LIKE '" + name + "%'",
                true).filter(b -> !(b instanceof InventoryReservedBin));
    }

    public static ObjectIterator<InventoryBin> list(InventoryStore store) {
        if(store == null) {
            return ObjectIterator.create();
        }
        return list(InventoryBin.class, "Store=" + store.getId(), true)
                .filter(b -> !(b instanceof InventoryReservedBin));
    }

    @Override
    public String toDisplay() {
        return getName() + " (" + getStore().getName() + ")";
    }

    @Override
    public final int getType() {
        return 0;
    }

    @Override
    public final Id getEntityId() {
        return Id.ZERO;
    }

    @Override
    public Id getSystemEntityId() {
        return getStore().getSystemEntityId();
    }

    /**
     * Get the type description of this bin.
     * @return Type description.
     */
    public String getTypeDescription() {
        return "";
    }
}
