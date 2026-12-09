package com.storedobject.core;

import java.util.Date;

/**
 * Functional interface representing an entity capable of providing a {@link Date}.
 * This interface is designed for use in scenarios where objects need to supply
 * a specific date value or expose a shared behavior for date-based operations.
 * <p>
 * Note: The implementing class should provide a static method named {@code getDateAttribute} that returns
 * the name of the date attribute if "Date" is not the name of the date attribute.
 * </p>
 *
 * @author Syam
 */
@FunctionalInterface
public interface HasDate {

    /**
     * Retrieves the date associated with the implementing entity.
     *
     * @return the {@link Date} object provided by the entity
     */
    Date getDate();
}
