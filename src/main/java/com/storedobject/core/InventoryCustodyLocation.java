package com.storedobject.core;

import com.storedobject.core.annotation.Column;
import com.storedobject.core.annotation.SetNotAllowed;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Represents an inventory location where the item is in the custody of some personnel. Typically, when tools are
 * issued to a person from a store, this sort of location is used to track the responsibility of the person to
 * return it.
 *
 * @author Syam
 */
public final class InventoryCustodyLocation extends InventoryLocation implements OfEntity {

    private Id systemEntityId;
    private Id personId;
    private Person person;
    private byte active = -1;

    public InventoryCustodyLocation() {
    }

    public static void columns(Columns columns) {
        columns.add("SystemEntity", "id");
        columns.add("Person", "id");
    }

    public static void indices(Indices indices) {
        indices.add("Person,SystemEntity", true);
    }

    public static String[] protectedColumns() {
        return new String[] {
                "SystemEntity",
                "Name",
        };
    }

    @Override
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
    @Column(order = 100, caption = "Of")
    public Id getSystemEntityId() {
        return systemEntityId;
    }

    @Override
    public SystemEntity getSystemEntity() {
        return get(SystemEntity.class, systemEntityId);
    }

    public void setPerson(Id personId) {
        if (!loading()) {
            throw new Set_Not_Allowed("Person");
        }
        this.personId = personId;
    }

    public void setPerson(BigDecimal idValue) {
        setPerson(new Id(idValue));
    }

    public void setPerson(Person person) {
        setPerson(person == null ? null : person.getId());
    }

    @SetNotAllowed
    @Column(caption = "Custodian")
    public Id getPersonId() {
        return personId;
    }

    public Person getPerson() {
        if(person == null) {
            person = getRelated(Person.class, personId);
        }
        return person;
    }

    @Override
    public void validateData(TransactionManager tm) throws Exception {
        if(!deleted()) {
            systemEntityId = check(tm, systemEntityId);
        }
        personId = tm.checkType(this, personId, Person.class);
        checkForDuplicate("Person");
        setName(getPerson().getName());
        super.validateData(tm);
    }

    @Override
    public Id getEntityId() {
        return Id.ZERO;
    }

    @Override
    public int getType() {
        return 18;
    }

    @Override
    public String toString() {
        return getPerson().getName();
    }

    public static InventoryCustodyLocation getForPerson(Id personId) {
        return Id.isNull(personId) ? null : get(InventoryCustodyLocation.class, "Person=" + personId);
    }

    public static InventoryCustodyLocation getForPerson(Person person) {
        return person == null ? null : getForPerson(person.getId());
    }

    public static InventoryCustodyLocation get(String personName) {
        return getForPerson(Person.get(personName));
    }

    public static ObjectIterator<InventoryCustodyLocation> list(String personName) {
        return Person.list(personName).convert(InventoryCustodyLocation::getForPerson).filter(Objects::nonNull);
    }

    public boolean isActive() {
        if(active < 0) {
            if(exists(SystemUser.class, "Person=" + personId + " AND (Status & 1)=0")) {
                active = 1;
            } else {
                active = 0;
            }
        }
        return active == 1;
    }
}
