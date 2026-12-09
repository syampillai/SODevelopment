package com.storedobject.ui;

import com.storedobject.svg.chart.Bars;
import com.storedobject.svg.chart.Chart;
import com.storedobject.vaadin.CloseableView;
import com.storedobject.vaadin.DataForm;
import com.storedobject.vaadin.Svg;

public class Test extends DataForm implements CloseableView {

    public Test() {
        super("Test", false);
        add(new Svg(chart()));
    }

    @Override
    protected boolean process() {
        return false;
    }

    private static Chart chart() {
        Bars c = new Bars();
        c.setUnit("%");
        c.setLabelName("Categories");
        c.setValueName("Category");
        c.addValue("Category A", 10);
        c.addValue("Category B", 90);
        c.addValue("Category C", 45);
        c.addValue("Category D", 20);
        c.addValue("Category E", 30);
        c.addValue("Category F", 50);
        c.addValue("Category G", 15);
        c.addValue("Category H", 100);
        return c;
    }
}
