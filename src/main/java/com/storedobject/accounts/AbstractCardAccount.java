package com.storedobject.accounts;

import com.storedobject.core.Columns;

/**
 * Base class for accounts that represent card-based payment methods.
 */
public abstract class AbstractCardAccount extends InstantaneousAccount {

    /**
     * Creates a card account.
     */
    public AbstractCardAccount() {
    }

    /**
     * Adds columns specific to this account type.
     *
     * @param columns the columns to add to
     */
    public static void columns(Columns columns) {
    }
}
