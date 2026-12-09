package com.storedobject.accounts;

import com.storedobject.core.*;

/**
 * Base class for entity accounts that do not use balance control.
 */
public abstract class InstantaneousAccount extends EntityAccount {

    /**
     * Creates an instantaneous account.
     */
    public InstantaneousAccount() {
    }

    /**
     * Adds columns specific to this account type.
     *
     * @param columns the columns to add to
     */
    public static void columns(Columns columns) {
    }

    /**
     * Gets the columns that cannot be changed directly.
     *
     * @return the protected column names
     */
    public static String[] protectedColumns() {
        return new String[] {
                "Entity",
        };
    }

    /**
     * Gets the object hints for this account type.
     *
     * @return a combination of {@link ObjectHint} values
     */
    public static int hints() {
        return ObjectHint.SMALL | ObjectHint.SMALL_LIST;
    }

    /**
     * Ensures a business entity exists for the transaction entity when this account is created.
     *
     * @param tm the transaction manager used to validate the account
     * @throws Exception if the account data cannot be validated or saved
     */
    @Override
    public void validateData(TransactionManager tm) throws Exception {
        if(created()) {
            BusinessEntity be = get(BusinessEntity.class, "Entity=" + tm.getEntity().getEntityId());
            if (be == null) {
                be = new BusinessEntity();
                be.setEntity(tm.getEntity().getEntityId());
                tm.transact(be::save);
            }
            setEntity(be.getId());
        }
        super.validateData(tm);
    }

    /**
     * Validates that this account uses the balance-control state required for instantaneous accounts.
     *
     * @throws Exception if the account has an unsupported balance-control state
     */
    @Override
    protected void validateAccountStatus() throws Exception {
        super.validateAccountStatus();
        if(Financial.getBalanceType(this) == 0) {
            return;
        }
        throw new Invalid_State("Invalid balance control");
    }
}
