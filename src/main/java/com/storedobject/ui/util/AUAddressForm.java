package com.storedobject.ui.util;

import com.storedobject.common.AUAddress;
import com.storedobject.common.Address;
import com.storedobject.common.SOException;
import com.storedobject.vaadin.ChoiceField;

public class AUAddressForm extends AddressForm {

    private final ChoiceField statesField = new ChoiceField("State", AUAddress.getStates());

    @Override
    protected void buildFields() {
        super.buildFields();
        addField(statesField);
    }

    @Override
    protected void loadAddress(Address address) {
        super.loadAddress(address);
        ((AUAddress) address).setState(statesField.getValue());
    }

    @Override
    public void setAddress(Address address) {
        super.setAddress(address);
        try {
            statesField.setValue(((AUAddress) address).getState());
        } catch (SOException ignored) {
        }
    }
}
