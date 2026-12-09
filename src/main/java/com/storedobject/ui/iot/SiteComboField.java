package com.storedobject.ui.iot;

import com.storedobject.iot.Site;
import com.storedobject.ui.ObjectComboField;

import java.util.HashSet;
import java.util.Set;

public class SiteComboField extends ObjectComboField<Site> {

    private final Set<BlockComboField> blockComboFields = new HashSet<>();

    public SiteComboField() {
        this(null);
    }

    public SiteComboField(String label) {
        super(label, Site.class, "Active");
        addValueChangeListener(e -> {
            Site s = getValue();
            if(s != null) {
                blockComboFields.forEach(f -> f.setSite(s));
            }
        });
    }

    public void attachBlockField(BlockComboField blockComboField) {
        if(blockComboField == null || blockComboFields.contains(blockComboField)) return;
        blockComboFields.add(blockComboField);
        Site s = getValue();
        if(s != null) blockComboField.setSite(s);
        blockComboField.attachSiteField(this);
    }

    public void detachBlockField(BlockComboField blockComboField) {
        if(blockComboField != null) {
            if(blockComboFields.remove(blockComboField)) {
                blockComboField.detachSiteField(this);
            }
        }
    }

    public void setSite(Site site) {
        setValue(site);
    }
}
