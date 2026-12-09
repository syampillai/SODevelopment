package com.storedobject.ui.iot;

import com.storedobject.common.MathUtility;
import com.storedobject.core.Id;
import com.storedobject.core.StringUtility;
import com.storedobject.iot.*;
import com.storedobject.ui.Application;
import com.storedobject.vaadin.DataForm;
import com.storedobject.vaadin.TextArea;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PromptForP5Dashboard extends BlockSelector {

    private Block block;
    private final List<Unit> units = new ArrayList<>();
    private final Map<String, Object> dataMap = new HashMap<>();
    private final Map<Id, Map<String, Object>> unitMaps = new HashMap<>();

    public PromptForP5Dashboard() {
        super("AI Prompt for P5 Dashboard");
    }

    @Override
    protected boolean accept(Block block) throws Exception {
        close();
        this.block = block;
        units.clear();
        block.listUnits().collectAll(units);
        buildTree();
        StringBuilder s = new StringBuilder();
        stringify(s, dataMap, "p.data", 0);
        new TextBox(s.toString()).execute();
        return false;
    }

    private static void stringify(StringBuilder s, Map<String, Object> map, String name, int level) {
        String pad = StringUtility.padLeft("", level << 1);
        if(level == 0) {
            s.append(name).append(" =");
        } else {
            s.append(pad).append("[\"").append(name).append('"').append(",");
        }
        s.append(" new Map([\n");
        Object v;
        boolean first = true;
        for(Map.Entry<String, Object> e: map.entrySet()) {
            if(first) {
                first = false;
            } else {
                s.append(",\n");
            }
            v = e.getValue();
            if(v instanceof Map<?, ?> m) {
                //noinspection unchecked
                stringify(s, (Map<String, Object>) m, e.getKey(), level + 1);
            } else {
                if(v instanceof Double || v instanceof Float) {
                    v = StringUtility.toString(v);
                } else if(v instanceof Number) {
                    v = "" + v;
                } else if(v instanceof Boolean b) {
                    v = b ? "\"On\"" : "\"Off\"";
                } else {
                    v = "\"" + StringUtility.toString(v) + "\"";
                }
                s.append("  ").append(pad).append("[\"").append(e.getKey()).append('"').append(", ").append(v).append(']');
            }
        }
        s.append('\n').append(pad).append("])");
        if(level == 0) {
            s.append(";\n");
        } else {
            s.append("]");
        }
    }

    private void buildTree() {
        paint(block);
        Id siteId = block.getSiteId();
        List<Unit> unprocessed = new ArrayList<>(units);
        DataSet.getSites().stream().filter(s -> s.getSite().getId().equals(siteId))
                .forEach(s -> buildBranches(s, unprocessed));
    }

    private void buildBranches(DataSet.AbstractData parent, List<Unit> unprocessed) {
        parent.children().forEach(row -> {
            if(row instanceof DataSet.UnitData ud) {
                if(units.contains(ud.getUnit())) {
                    ud.getDataStatus().forEach(ds -> process(ds, unprocessed));
                }
            }
            buildBranches(row, unprocessed);
        });
    }

    private void process(DataSet.DataStatus<?> ds, List<Unit> unprocessed) {
        Unit unit = ds.getUnit();
        if(unprocessed.contains(unit)) {
            unprocessed.remove(unit);
            paint(unit);
        }
        Map<String, Object> parent = unitMaps.get(unit.getId());
        if(ds instanceof DataSet.LimitStatus ls) {
            paint(ls, parent);
        } else if(ds instanceof DataSet.AlarmStatus as) {
            paint(as, parent);
        }
    }

    private void paint(Block block) {
        dataMap.clear();
        dataMap.put("title", block.getName());
        Map<String, Object> m = new HashMap<>();
        dataMap.put("size", m);
        Application a = Application.get();
        m.put("width", a.getContentWidth() - 10);
        m.put("height", a.getContentHeight() - 10);
    }

    private void paint(Unit unit) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", unit.getName());
        dataMap.put(unit.getUniqueName(), m);
        unitMaps.put(unit.getId(), m);
    }

    private void paint(DataSet.LimitStatus limitStatus, Map<String, Object> parent) {
        Map<String, Object> m = new HashMap<>();
        ValueLimit d = limitStatus.getValueDefinition();
        parent.put("sensor-" + d.getName(), m);
        m.put("name", d.getName());
        m.put("label", d.getCaption());
        m.put("type", "value");
        m.put("value", limitStatus.getValue());
        String u = d.getUnitSuffix();
        if(!u.isEmpty()) {
            m.put("measurementUnit", u);
        }
        if(d.getUnlimited()) {
            m.put("range", "unlimited");
        } else {
            Map<String, Object> r = new HashMap<>();
            m.put("range", r);
            r.put("min", d.getMinimum());
            r.put("max", d.getMaximum());
            double v = d.getLow();
            r.put("low", v);
            double nv = d.getLower();
            if(!MathUtility.equals(nv, v)) {
                r.put("lower", nv);
                v = nv;
            }
            nv = d.getLowest();
            if(!MathUtility.equals(nv, v)) {
                r.put("lowest", nv);
            }
            v = d.getHigh();
            r.put("high", v);
            nv = d.getHigher();
            if(!MathUtility.equals(nv, v)) {
                r.put("higher", nv);
                v = nv;
            }
            nv = d.getHighest();
            if(!MathUtility.equals(nv, v)) {
                r.put("highest", nv);
            }
        }
    }

    private void paint(DataSet.AlarmStatus alarmStatus, Map<String, Object> parent) {
        Map<String, Object> m = new HashMap<>();
        AlarmSwitch d = alarmStatus.getValueDefinition();
        parent.put("sensor-" + d.getName(), m);
        m.put("name", d.getName());
        m.put("label", d.getCaption());
        m.put("type", "On/Off");
        m.put("value", alarmStatus.value());
        m.put("alarmWhen", d.getAlarmWhenValue());
    }

    private static class TextBox extends DataForm {

        public TextBox(String dataMap) {
            super("AI Prompt");
            setButtonsAtTop(true);
            TextArea p = new TextArea("Prompt");
            addField(p);
            String a, b;
            a = """
                Create a standalone P5 sketch as per the following template.
                Notes:
                (1) The sketch is used within a web-component and that component will be injecting the real
                values for the sensors. The web component knows about data structure used in the sketch (p.data)
                and will be setting the appropriate values at run-time.
                (2) The sketch output should be a verbatim copy of the template with necessary code inserted
                at the commented locations. Do not change the code that is already there.
                (3) The whole drawing part should fit the canvas size because the web-component may be setting
                the size of the canvas at run-time.
                (4) On/off type sensors may indicate on/off states of certain devices or moving objects.
                (5) A sensor value or a sensor on/off status shown on the canvas should be mouse-clickable and should
                invoke the p.feedback(sensorId) function. The p.feedback(String) function is automatically inserted and
                thus, no such function should be defined by you in the sketch.
                The sensorId is the concatenated keys (delimited by a dot character) used for the sensor in the p.data structure.
                // --- TEMPLATE STARTS ---
                // p.data that contains details of all sensors and units with initial data values
                """;
            b = """
                // Insert any helper functions here
                function syncRequestedSize() {
                  const size = p.data.get("size");
                  const width = Math.floor(Number(size?.get("width")));
                  const height = Math.floor(Number(size?.get("height")));
                  if (!Number.isFinite(width) || !Number.isFinite(height) ||
                      width < 1 || height < 1) {
                    return;
                  }
                  if (p.width !== width || p.height !== height) {
                    p.resizeCanvas(width, height, true);
                  }
                }
                p.setup = () => {
                  const size = p.data.get("size");
                  p.createCanvas(size.get("width"), size.get("height"));
                  p.frameRate(24);
                  // Insert additional setup code if any here
                };
                p.draw = () => {
                    syncRequestedSize(); // Resize the canvas if the requested size has changed
                    // Insert the code for the drawing part based on the values in the p.data
                };
                // --- TEMPLATE ENDS ---
                """;
            p.setText(a + dataMap + b);
        }

        @Override
        protected boolean process() {
            return true;
        }

        @Override
        public int getMinimumContentWidth() {
            return 80;
        }
    }
}
