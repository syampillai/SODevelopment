package com.storedobject.core;

import com.storedobject.core.annotation.Column;
import com.storedobject.core.annotation.SetNotAllowed;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Represents all types of virtual locations for inventory items. These are auto-created by the platform as
 * and when needed.
 * 
 * @author Syam
 */
public final class InventoryVirtualLocation extends InventoryLocation implements HasChildren {

    static final Map<Id, InventoryVirtualLocation> cache = new HashMap<>();
    private static final EntityRole DUMMY = new EntityRole() { };
    private static final String[] statusValues = new String[] { "Active", "Inactive" };
    private static InventoryVirtualLocation recycle;
    private Id systemEntityId = Id.ZERO;
    private int type = 1;
    private Id entityId;
    private String code = "";
    private int status = 0;
    private EntityRole role;

    public InventoryVirtualLocation() {
    }

    public static void columns(Columns columns) {
        columns.add("SystemEntity", "id");
        columns.add("Entity", "id");
        columns.add("Type", "int");
        columns.add("Code", "text");
        columns.add("Status", "int");
    }

    public static void indices(Indices indices) {
        indices.add("Type, Entity, SystemEntity, lower(Name)", true);
        indices.add("Type, Entity, SystemEntity, Code", "Code<>''", true);
    }

    public static String[] browseColumns() {
        return new String[] { "SystemEntity", "Name", "Type", "Entity", "Status" };
    }

    public static String[] protectedColumns() {
        return new String[] { "SystemEntity", "Code", "Status" };
    }

    public static String[] links() {
        return new String[] {
                "Work Centers|com.storedobject.core.InventoryVirtualLocation|||0",
        };
    }

    public void setSystemEntity(Id systemEntityId) {
        if(!loading()) {
            throw new Set_Not_Allowed("System Entity");
        }
        this.systemEntityId = systemEntityId;
    }

    public void setSystemEntity(BigDecimal idValue) {
        setSystemEntity(new Id(idValue));
    }

    public void setSystemEntity(SystemEntity systemEntity) {
        setSystemEntity(systemEntity == null ? null : systemEntity.getId());
    }

    @Override
    @SetNotAllowed
    @Column(order = 100, caption = "Of", required = false)
    public Id getSystemEntityId() {
        return systemEntityId;
    }

    public SystemEntity getSystemEntity() {
        return get(SystemEntity.class, systemEntityId);
    }

    public void setEntity(Id entityId) {
        if(!loading()) {
            throw new Set_Not_Allowed("Entity");
        }
        this.entityId = entityId;
    }

    public void setEntity(BigDecimal idValue) {
        setEntity(new Id(idValue));
    }

    public void setEntity(Entity entity) {
        setEntity(entity == null ? null : entity.getId());
    }

    @Override
    @SetNotAllowed
    @Column(order = 200)
    public Id getEntityId() {
        return entityId;
    }

    public Entity getEntity() {
        return get(Entity.class, entityId);
    }

    @SetNotAllowed
    @Override
    @Column(order = 300)
    public int getType() {
        return type;
    }

    public void setType(int type) {
        if(!loading()) {
            throw new Set_Not_Allowed("Type");
        }
        this.type = type;
    }

    public void setCode(String code) {
        this.code = code;
    }

    @Column(order = 400, required = false, style = "(code)")
    public String getCode() {
        return code;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    @Column(order = 500, required = false)
    public int getStatus() {
        return status;
    }

    public static String[] getStatusValues() {
        return statusValues;
    }

    public static String getStatusValue(int value) {
        String[] s = getStatusValues();
        return s[value % s.length];
    }

    public String getStatusValue() {
        return getStatusValue(status);
    }

    @Override
    public void validateData(TransactionManager tm) throws Exception {
        switch(type) {
            // 0 - Store
            // 4 - Production unit
            // 14 - Assembly
            // 18 - Custody
            // 19 - Packaged
            // 20 - Fixed asset
            case 0, 4, 14, 18, 19, 20 -> throw new Invalid_State("Type not allowed: " + getTypeValue());
        }
        SystemEntity se;
        if(!Id.isNull(systemEntityId) && !tm.getEntity().getId().equals(systemEntityId)) {
            se = getSystemEntity();
            throw new Invalid_State("Can't edit, this entry is owned by " + se.toDisplay());
        }
        systemEntityId = requireSystemEntity(type) ? tm.getEntity().getId() : Id.ZERO;
        switch (type) {
            case 1, 2, 12, 15, 16, 17 -> systemEntityId = Id.ZERO;
            default -> systemEntityId = tm.getEntity().getId();
        }
        se = tm.getEntity();
        switch(type) {
            case 1, 2 -> {
                if(isSO(se)) {
                    setName("Cash " + (type == 1 ? "Supplier" : "Customer"));
                }
            }
        }
        checkForDuplicate("SystemEntity", "Entity", "Type", "Name");
        code = toCode(code);
        if(!code.isEmpty()) {
            checkForDuplicate("SystemEntity", "Entity", "Type", "Code");
        }
        if(type == 15) { // Recycle - Entity could be any System Entity
            if(Id.isNull(entityId)) {
                entityId = se.getEntityId();
            }
        }
        entityId = tm.checkType(this, entityId, Entity.class, false);
        switch (type) {
            // Supplier (Cash could be allowed)
            // Consumer (Cash could be allowed)
            // Recycle
            case 1, 2, 15 -> {
            }
            // Repair org.
            // Rented out
            // Rented from
            // External owner
            // External consumption
            case 3, 8, 9, 17, 21 -> {
                if (isSO(se)) {
                    throw new Invalid_State("For location type '" + getTypeValue() + "', entity '" +
                            getEntity() + "' is not allowed");
                }
            }
            default -> { // Internal to org.
                if (!isSO(se)) {
                    throw new Invalid_State("For location type '" + getTypeValue() + "', external entity '" +
                            getEntity() + "' is not allowed");
                }
            }
        }
        if(inserted()) {
            switch(type) {
                // Supplier
                // Consumer
                // Repair org
                // Scrap
                // Inventory shortage
                // Rented out
                // Rented from
                // Initial inventory
                // Service/subscription
                // External owner
                case 1, 2, 3, 6, 7, 8, 9, 12, 13, 17 -> {
                    if(exists(InventoryVirtualLocation.class, "SystemEntity=" + se.getEntityId()
                            + " AND Entity=" + entityId + " AND Type=" + type)) {
                        throw new Invalid_State("Duplicate entry");
                    }
                }
                // Thrash
                case 15 -> {
                    InventoryVirtualLocation recycle = getRecycleLocation();
                    if(recycle != null && !recycle.getId().equals(this.getId())) {
                        throw new Invalid_State("Duplicate thrash location");
                    }
                }
            }
        }
        super.validateData(tm);
    }

    public static boolean requireSystemEntity(int type) {
        return switch (type) {
            case 1, 2, 12, 15, 16, 17 -> false;
            default -> true;
        };
    }

    private boolean isSO(SystemEntity se) {
        return se != null && se.getEntityId().equals(entityId);
    }

    @Override
    void savedCore() throws Exception {
        super.savedCore();
        if(recycle != null && this.getId().equals(recycle.getId())) {
            recycle = get(InventoryVirtualLocation.class, recycle.getId());
        }
        synchronized (cache) {
            cache.remove(this.getId());
        }
    }

    @Override
    public String toString() {
        String name = getName();
        String type = getTypeValue();
        if(name.toLowerCase().contains(type.toLowerCase())) {
            return name;
        }
        return name + " (" + type + ")";
    }

    @Override
    public String toDisplay() {
        return toString();
    }

    private static InventoryVirtualLocation getFor(Id systemEntityId, Id entityId, int type) {
        return get(InventoryVirtualLocation.class, "SystemEntity=" + systemEntityId + " AND Entity="
                + entityId + " AND Type=" + type);
    }

    private static InventoryVirtualLocation getFor0(Id entityId, int type) {
        return getFor(Id.ZERO, entityId, type);
    }

    public static InventoryVirtualLocation getForExternalOwner(Id ownerId) {
        return getFor0(ownerId, 17);
    }

    public static InventoryVirtualLocation getForLoanFrom(SystemEntity systemEntity, Id lenderId) {
        return getFor(systemEntity.getId(), lenderId, 9);
    }

    public static InventoryVirtualLocation getForLoanTo(SystemEntity systemEntity, Id loaneeId) {
        return getFor(systemEntity.getId(), loaneeId, 8);
    }

    public static InventoryVirtualLocation getForSupplier(Id supplierId) {
        return getFor0(supplierId, 1);
    }

    public static InventoryVirtualLocation getForRepairOrganization(SystemEntity systemEntity, Id supplierId) {
        return getFor(systemEntity.getId(), supplierId, 3);
    }

    public static InventoryVirtualLocation getForCustomer(Id customerId) {
        return getFor0(customerId, 2);
    }

    public static InventoryVirtualLocation getScrapLocation(SystemEntity systemEntity) {
        return getFor(systemEntity.getId(), systemEntity.getEntityId(), 6);
    }

    public static InventoryVirtualLocation getShortageLocation(SystemEntity systemEntity) {
        return getFor(systemEntity.getId(), systemEntity.getEntityId(), 7);
    }

    public static InventoryVirtualLocation getConsumptionLocation(SystemEntity systemEntity) {
        return getFor0(systemEntity.getEntityId(), 16);
    }

    public static InventoryVirtualLocation getConsumptionLocation(SystemEntity systemEntity, Entity entity) {
        return getFor(systemEntity.getId(), entity.getId(), 21);
    }

    public static InventoryVirtualLocation getRecycleLocation() {
        if(recycle == null) {
            recycle = get(InventoryVirtualLocation.class, "Type=15");
        }
        return recycle;
    }

    public static InventoryVirtualLocation getRecycleLocation(TransactionManager tm) throws Exception {
        InventoryVirtualLocation recycle = getRecycleLocation();
        if(recycle != null) {
            return recycle;
        }
        recycle = new InventoryVirtualLocation();
        recycle.type = 15;
        recycle.setName("Thrash");
        final InventoryVirtualLocation r = recycle;
        tm.transact(r::save);
        return r;
    }

    @Override
    public void validateChildAttach(StoredObject child, int linkType) throws Exception {
        super.validateChildAttach(child, linkType);
        if(!(child instanceof InventoryVirtualLocation loc)) {
            return;
        }
        if(type != 10 || loc.getType() != 10) {
            throw new Invalid_State("Only 'Service Units / Work Centers' can be added and " +
                    "can be added under other 'Service Units / Work Centers' only.");
        }
    }

    @Override
    public boolean isActive() {
        if(status != 0) return false;
        if(role != null) return role.isActive();
        role = getRole();
        return role.isActive();
    }

    public <R extends EntityRole> EntityRole getRole() {
        if(role == null) {
            switch (type) {
                case 1 -> role = role("SUPPLIER-CLASS");
                case 2 -> role = role("CUSTOMER-CLASS");
                case 3 -> {
                    role = role("REPAIR-ORGANIZATION-CLASS");
                    if(role == null) {
                        role = role("SERVICE-PROVIDER-CLASS");
                    }
                    if(role == null) {
                        role = role("SUPPLIER-CLASS");
                    }
                }
                case 8 -> {
                    role = role("LESSEE-CLASS");
                    if(role == null) {
                        role = role("SUPPLIER-CLASS");
                    }
                }
                case 9 -> {
                    role = role("LESSOR-CLASS");
                    if(role == null) {
                        role = role("SUPPLIER-CLASS");
                    }
                }
            }
        }
        if(role == null) {
            role = DUMMY;
        }
        return role;
    }

    private <R extends EntityRole> EntityRole role(String property) {
        Class<?> rClass;
        try {
            rClass = JavaClassLoader.createClassFromProperty(property);
        } catch (SOException e) {
            return null;
        }
        if(rClass != null && EntityRole.class.isAssignableFrom(rClass)) {
            //noinspection unchecked
            return get((Class<R>)rClass, "Organization=" + entityId);
        }
        return null;
    }
}
