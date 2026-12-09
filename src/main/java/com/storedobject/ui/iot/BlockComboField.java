package com.storedobject.ui.iot;

import com.storedobject.common.FilterProvider;
import com.storedobject.iot.Block;
import com.storedobject.iot.Site;
import com.storedobject.ui.ObjectComboField;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

public class BlockComboField extends ObjectComboField<Block> {

    private boolean autoLabel;
    private final Filter filter = new Filter();
    private final Set<SiteComboField> siteFields = new HashSet<>();
    private Consumer<Site> siteConsumer;

    public BlockComboField() {
        this(null);
    }

    public BlockComboField(String label) {
        super(label, Block.class);
        setClearButtonVisible(true);
        setFixedFilter(filter, true);
        addValueChangeListener(e -> {
            Block block = e.getValue();
            if(block != null) {
                Site site = block.getSite();
                siteFields.forEach(sf -> sf.setSite(site));
            }
        });
    }

    public void attachSiteField(SiteComboField siteField) {
        if(siteField == null || siteFields.contains(siteField)) return;
        siteFields.add(siteField);
        if(filter.site != null) siteField.setSite(filter.site);
        siteField.attachBlockField(this);
    }

    public void detachSiteField(SiteComboField siteField) {
        if(siteField != null) {
            if(siteFields.remove(siteField)) {
                siteField.detachBlockField(this);
            }
        }
    }

    public void setAutoLabel(boolean autoLabel) {
        this.autoLabel = autoLabel;
    }

    public boolean isAutoLabel() {
        return autoLabel;
    }

    public void setSiteConsumer(Consumer<Site> siteConsumer) {
        if(siteConsumer == null) return;
        if(this.siteConsumer == null) {
            this.siteConsumer = siteConsumer;
            return;
        }
        final Consumer<Site> c = this.siteConsumer;
        this.siteConsumer = s -> {
            c.accept(s);
            siteConsumer.accept(s);
        };
    }

    public void setSite(Site site) {
        if(site == null || (filter.site != null && site.getId().equals(filter.site.getId()))) return;
        filter.site = site;
        applyFilter();
        if(getValue() == null && size() > 0) {
            setValue((Block)null);
            setValue(get(0));
        }
        if(isAutoLabel()) {
            setLabel(site.getBlockLabel());
        }
        if(siteConsumer != null) {
            siteConsumer.accept(site);
        }
    }

    public Site getSite() {
        return filter.site;
    }

    public Block getBlock() {
        return getValue();
    }

    public void setBlock(Block block) {
        setValue(block);
    }

    @Override
    public void setValue(Block block) {
        if(block == null) {
            super.setValue((Block) null);
            return;
        }
        Site site = block.getSite();
        if(site == null || (filter.site != site && site.equals(filter.site))) {
            super.setValue(block);
            return;
        }
        filter.site = site;
        applyFilter();
        super.setValue(block);
    }

    private static class Filter implements FilterProvider {

        private Site site;

        @Override
        public String getFilterCondition() {
            return "Active" + (site == null ? "" : (" AND Site = " + site.getId()));
        }
    }
}
