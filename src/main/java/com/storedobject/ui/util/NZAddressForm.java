package com.storedobject.ui.util;

import com.storedobject.common.Address;
import com.storedobject.common.NZAddress;
import com.storedobject.core.StringUtility;
import com.storedobject.vaadin.TextField;

public class NZAddressForm extends AddressForm {

    private final TextField suburbField = new TextField("RD Number / Suburb Name / Box Lobby Name");

    @Override
    protected void buildFields() {
        super.buildFields();
        removeField(areaField);
        addField(suburbField, areaField);
        setRequired(suburbField);
    }

    @Override
    protected void loadAddress(Address address) {
        super.loadAddress(address);
        NZAddress a = (NZAddress) address;
        String r = suburbField.getValue();
        if(StringUtility.isDigit(r)) {
            a.setRD(Integer.parseInt(r));
        } else {
            a.setSuburb(r);
        }
    }

    @Override
    public void setAddress(Address address) {
        super.setAddress(address);
        NZAddress a = (NZAddress) address;
        int rd = a.getRD();
        if(rd != 0) {
            suburbField.setValue(String.valueOf(rd));
        } else {
            suburbField.setValue(a.getSuburb());
        }
    }
}
