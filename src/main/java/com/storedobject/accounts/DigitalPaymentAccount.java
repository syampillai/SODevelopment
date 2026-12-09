package com.storedobject.accounts;

import com.storedobject.core.Columns;

/**
 * Base class for accounts that represent digital payment methods.
 */
public abstract class DigitalPaymentAccount extends InstantaneousAccount {

    /**
     * Creates a digital payment account.
     */
    public DigitalPaymentAccount() {
    }

    /**
     * Adds columns specific to this account type.
     *
     * @param columns the columns to add to
     */
    public static void columns(Columns columns) {
    }
}
