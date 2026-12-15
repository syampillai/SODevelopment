package com.storedobject.ui.iot;

import com.storedobject.core.DateUtility;
import com.storedobject.core.SOException;
import com.storedobject.core.StringUtility;
import com.storedobject.iot.MQTTDataCollector;
import com.storedobject.tools.ColumnDefinition;
import com.storedobject.tools.TableDefinition;
import com.storedobject.ui.Application;
import com.storedobject.ui.ELabelField;
import com.storedobject.ui.Transactional;
import com.storedobject.vaadin.DataForm;
import com.storedobject.vaadin.View;
import com.vaadin.flow.component.icon.VaadinIcon;

import java.util.*;
import java.util.concurrent.Semaphore;

public class MQTTCaptureAttributes extends DataForm implements Transactional {

    private final Application application = Application.get();
    private boolean started = false;
    private final ELabelField status = new ELabelField("Status", "Press 'Start' button to start capturing...");
    private final ELabelField errors = new ELabelField("Errors");
    private final ELabelField lastUpdated = new ELabelField("Last Updated");
    private int errorCount = 0, sensorCount = 0;
    private record Attribute(String name, boolean value, boolean existing) {}
    private final Map<String, List<Attribute>> attributes = new HashMap<>();
    private final Semaphore semaphore = new Semaphore(1);

    public MQTTCaptureAttributes() {
        super("Capture Attributes from MQTT");
        setButtonsAtTop(true);
        addField(lastUpdated, status, errors);
        errors.append("None", Application.COLOR_SUCCESS).update();
        lastUpdated.append("None", Application.COLOR_SUCCESS).update();
    }

    @Override
    protected void buildButtons() {
        super.buildButtons();
        ok.setText("Start");
        cancel.setText("Exit");
        cancel.setIcon(VaadinIcon.EXIT);
    }

    @Override
    public int getMinimumContentWidth() {
        return 80;
    }

    @Override
    public int getMinimumContentHeight() {
        return 60;
    }

    @Override
    protected boolean process() {
        if(started) {
            if(!save()) {
                ok.setVisible(false);
                return false;
            }
        }
        attributes.clear();
        status.clearContent();
        errors.clearContent().append("None", Application.COLOR_SUCCESS).update();
        errorCount = 0;
        started = !started;
        if(started) {
            try {
                ok.setText("Stop");
                MQTTDataCollector.setNoAttributeAction(this::capture);
                status.append("Capturing...");
            } catch (SOException e) {
                status.append("Not started...");
                err("", e.getEndUserMessage());
                ok.setVisible(false);
                started = false;
            }
        } else {
            ok.setText("Start");
            status.append("Stopped");
        }
        status.update();
        return false;
    }

    @Override
    protected void execute(View parent, boolean doNotLock) {
        super.execute(parent, doNotLock);
        Application.get().startPolling(this);
    }

    @Override
    public void clean() {
        super.clean();
        Application.get().stopPolling(this);
    }

    private void capture(String dataClassName, String name, Object value) {
        if(!semaphore.tryAcquire()) {
            return;
        }
        try {
            process(dataClassName, name, value);
        } finally {
            semaphore.release();
        }
    }

    private void process(String dataClassName, String name, Object value) {
        application.access(() -> lastUpdated.clearContent()
                .append(dataClassName + ", " + name + " = " + StringUtility.toString(value)).update());
        List<Attribute> list = attributes.get(dataClassName);
        if(list == null) {
            TableDefinition td = TableDefinition.get(dataClassName);
            if(td == null || !td.getClassName().equals(dataClassName)) {
                err("Invalid data class name: ", dataClassName);
                return;
            }
            final List<Attribute> finalList = new ArrayList<>();
            td.listLinks(ColumnDefinition.class)
                    .forEach(cd ->
                            finalList.add(new Attribute(cd.getName(), cd.getType() != 5, true)));
            list = finalList;
            attributes.put(dataClassName, list);
        }
        if(!(Character.isLetter(name.charAt(0)) && StringUtility.isLetterOrDigit(name))) {
            err("Invalid sensor name for " + dataClassName, name);
            return;
        }
        if(list.stream().anyMatch(a -> a.name.equals(name))) {
            return;
        }
        if(!(value instanceof Number || value instanceof Boolean)) {
            err("Invalid value type for " + dataClassName + " sensor " + name,
                    "(" + StringUtility.makeLabel(value.getClass()) + ") " + StringUtility.toString(value));
            return;
        }
        list.add(new Attribute(name, value instanceof Number, false));
        ++sensorCount;
        application.access(() -> status.clearContent().append("Sensors identified: ", Application.COLOR_INFO)
                .append("" + sensorCount, Application.COLOR_SUCCESS)
                .append(" (Last: " + name + " of " + dataClassName + ")", Application.COLOR_NORMAL).update());
    }

    private void err(String m, String e) {
        if(errorCount > 10) {
            ++errorCount;
            return;
        }
        application.access(() -> {
            if (errorCount == 10) {
                errors.newLine(true).append("Too many errors...", Application.COLOR_ERROR).update();
            } else {
                errors.newLine(true).append(m, Application.COLOR_INFO).append(e, Application.COLOR_ERROR).update();
            }
        });
        ++errorCount;
    }

    private boolean save() {
        for(String dcn: attributes.keySet()) {
            if(!save(dcn, attributes.get(dcn))) return false;
        }
        return true;
    }

    private boolean save(String className, List<Attribute> list) {
        int total = list.size();
        list.removeIf(a -> a.existing);
        int count = list.size();
        if(count == 0) return true;
        TableDefinition td = TableDefinition.get(className);
        return transact(t -> {
            int order = (total - count) * 100;
            for (Attribute a : list) {
                order += 100;
                ColumnDefinition cd = new ColumnDefinition();
                cd.setName(a.name);
                cd.setType(a.value ? 12 : 5);
                cd.setEmptyAllowed(true);
                cd.setDisplayOrder(order);
                cd.setNotes("Created automatically from MQTT message at " + DateUtility.formatWithTimeHHMM(DateUtility.now()));
                cd.save(t);
                td.addLink(t, cd);
            }
        });
    }
}
