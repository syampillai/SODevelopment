package com.storedobject.ui.iot;

import com.storedobject.core.DateUtility;
import com.storedobject.core.Id;
import com.storedobject.core.P5;
import com.storedobject.core.SingletonLogic;
import com.storedobject.iot.*;
import com.storedobject.ui.*;
import com.storedobject.ui.Application;
import com.storedobject.vaadin.*;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.shared.Registration;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.function.Consumer;

public class BlockDashboard extends View implements SingletonLogic, CloseableView {

    private final GUI gui = new GUI();
    private Consumer<Id> refresher;
    private final Application application = Application.get();
    private final ELabel lastUpdated = new ELabel(), blockLabel = new ELabel("Block: ");
    private final SiteComboField siteField = new SiteComboField();
    private final BlockComboField blockField = new BlockComboField();
    private final P5Canvas canvas = new P5Canvas();
    private final List<Unit> units = new ArrayList<>();
    private Registration resizeListener;
    private final Semaphore semaphore = new Semaphore(1);
    private final DSView dsView = new DSView();

    public BlockDashboard() {
        setCaption("Dashboard");
        gui.dashboard = this;
        VerticalLayout layout = new VerticalLayout();
        layout.setPadding(false);
        layout.setSpacing(false);
        ButtonLayout buttons = new ButtonLayout();
        buttons.add(new ELabel("Site: "), siteField, blockLabel, blockField, new ELabel("Last Updated: "),
                lastUpdated);
        Button b;
        b = new Button("Charts", (String)null, e -> {
            gui.setBlock(getBlock());
            gui.showChart();
        });
        buttons.add(b);
        b = new Button("Alarms", (String)null, e -> {
            gui.setBlock(getBlock());
            gui.showStatusGrid();
        });
        buttons.add(b);
        buttons.add(new Button("Exit", (String)null, e -> close()));
        layout.add(buttons, canvas);
        setComponent(layout);
        siteField.attachBlockField(blockField);
        blockField.addValueChangeListener(e -> drawBlock(e.getValue()));
        blockField.setSiteConsumer(this::bLabel);
        canvas.setFeedbackConsumer(s -> {
            DataSet.DataStatus<?> ds = DataSet.findDataStatus(blockField.getValue(), s);
            if(ds != null) clicked(ds);
        });
    }

    private void bLabel(Site site) {
        blockLabel.clearContent().append(site.getBlockLabel() + ": ").update();
    }

    protected void clicked(DataSet.DataStatus<?> ds) {
        dsView.setDataStatus(ds);
    }

    private void resize(int width, int height) {
        application.access(() -> {
            canvas.updateParameter("data.size.width", width - 20);
            canvas.updateParameter("data.size.height", height - 60);
        });
    }

    @Override
    public void clean() {
        if(resizeListener != null) {
            resizeListener.remove();
        }
        if(refresher != null) {
            DataSet.unregister(refresher);
            refresher = null;
        }
        application.stopPolling(this);
        super.clean();
    }

    public Site getSite() {
        return blockField.getSite();
    }

    public void setSite(Site site) {
        if(site == null) return;
        bLabel(site);
        Site s = siteField.getValue();
        if(s != null && s.getId().equals(site.getId())) return;
        siteField.setValue(site);
    }

    public Block getBlock() {
        return blockField.getValue();
    }

    public void setBlock(Block block) {
        if(block == null) return;
        Block b = blockField.getValue();
        if(b != null && b.getId().equals(block.getId())) return;
        blockField.setValue(block);
    }

    private void drawBlock(Block block) {
        if(block == null) return;
        setSite(block.getSite());
        setCaption(block.getName());
        P5 p5 = block.getDashboard();
        if(p5 == null) {
            Application.error("No dashboard definition found for - " + block.getName());
            close();
            return;
        }
        semaphore.acquireUninterruptibly();
        canvas.setSketch(p5.getContent());
        resize(application.getContentWidth(), application.getContentHeight());
        buildTree(block);
        semaphore.release();
    }

    private void buildTree(Block block) {
        units.clear();
        block.listUnits().collectAll(units);
        Id siteId = block.getSiteId();
        DataSet.getSites().stream().filter(s -> s.getSite().getId().equals(siteId))
                .forEach(this::buildBranches);
    }

    private void buildBranches(DataSet.AbstractData parent) {
        parent.children().forEach(row -> {
            if(row instanceof DataSet.UnitData ud) {
                if(units.contains(ud.getUnit())) {
                    ud.getDataStatus().forEach(this::process);
                }
            }
            buildBranches(row);
        });
    }

    private void process(DataSet.DataStatus<?> ds) {
        ValueDefinition<?> d = ds.getValueDefinition();
        Unit unit = ds.getUnit();
        application.access(() ->
                canvas.updateParameter("data." + unit.getUniqueName() + ".sensor-"
                + d.getName() + ".value", ds instanceof DataSet.LimitStatus ls ? ls.getValue() : ds.value()));
    }

    @Override
    protected void execute(View parent, boolean doNotLock) {
        if(resizeListener != null) {
            resizeListener.remove();
        }
        resizeListener = application.addContentResizedListener(this::resize);
        if(refresher == null) {
            lastUpdated.clearContent().update();
            application.setPollInterval(this, 30000);
            refresher = this::refreshStatus;
            DataSet.register(refresher);
        }
        super.execute(parent, doNotLock);
        application.closeMenu();
        long time = DataSet.getTime();
        if(time == 0) {
            lastUpdated.clearContent().append("Unknown").update();
        } else {
            Date d = DateUtility.now();
            d.setTime(time);
            d = application.getTransactionManager().date(d);
            lastUpdated.clearContent().append(DateUtility.formatWithTimeHHMM(d)).update();
        }
        Block block = blockField.getValue();
        if(block == null) {
            try {
                blockField.setValue(blockField.get(0));
            } catch (Throwable ignored) {
            }
        } else {
            drawBlock(block);
        }
    }

    private void refreshStatus(Id blockId) {
        Date time = application.getTransactionManager().date(new Date());
        application.access(() -> {
            lastUpdated.clearContent().append(DateUtility.formatWithTimeHHMM(time)).update();
            Block b = getBlock();
            if(b == null || !b.getId().equals(blockId)) return;
            drawBlock(b);
        });
    }

    private static class DSView extends DataForm {

        private DataSet.DataStatus<?> dataStatus;
        private final Button command = new Button("Send Command", VaadinIcon.TRENDING_UP, e -> command());
        private final ELabelField status = new ELabelField("Value");
        private final ELabelField section = new ELabelField("S");
        private final ELabelField unit = new ELabelField("Unit");

        public DSView() {
            super("S");
            addField(status, section, unit);
        }

        @Override
        protected void buildButtons() {
            super.buildButtons();
            cancel.setVisible(false);
            buttonPanel.add(command);
            command.setVisible(false);
        }

        private void command() {
            close();
            ValueDefinition<?> d = dataStatus.getValueDefinition();
            Unit u = dataStatus.getUnit();
            new SendCommand(null, u, d).execute();
        }

        @Override
        protected boolean process() {
            return true;
        }

        void setDataStatus(DataSet.DataStatus<?> ds) {
            dataStatus = ds;
            ValueDefinition<?> d = ds.getValueDefinition();
            command.setVisible(d.getCommand());
            setCaption(d.getCaption());
            status.clearContent().append(ds.value()).update();
            Unit u = ds.getUnit();
            unit.clearContent().append(u.getName()).update();
            Block b = u.getBlock();
            section.setLabel(b.getSite().getBlockLabel());
            section.clearContent().append(b.getName()).update();
            execute();
        }
    }
}
