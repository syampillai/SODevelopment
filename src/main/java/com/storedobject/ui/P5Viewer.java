package com.storedobject.ui;

import com.storedobject.vaadin.CloseableView;
import com.storedobject.vaadin.View;
import com.vaadin.flow.shared.Registration;

public class P5Viewer extends View implements CloseableView {

    private final P5Canvas canvas = new P5Canvas();
    private final Application application = Application.get();
    private Registration resizeListener;

    public P5Viewer() {
        setCaption("Sketch");
        setComponent(canvas);
        canvas.setFeedbackConsumer(this::clicked);
    }

    public void setSketch(String sketch) {
        canvas.setSketch(sketch);
    }

    protected String getSizeName() {
        return "data.size";
    }

    private void resize(int width, int height) {
        application.access(() -> {
            String sn = getSizeName();
            if(sn != null) {
                canvas.updateParameter(sn + ".width", width - 20);
                canvas.updateParameter(sn + ".height", height - 20);
            }
        });
    }

    @Override
    public void clean() {
        if(resizeListener != null) {
            resizeListener.remove();
        }
        super.clean();
    }

    @Override
    protected void execute(View parent, boolean doNotLock) {
        if(resizeListener != null) {
            resizeListener.remove();
        }
        resizeListener = application.addContentResizedListener(this::resize);
        super.execute(parent, doNotLock);
        resize(application.getContentWidth(), application.getContentHeight());
    }

    protected void clicked(String feedback) {
    }
}
