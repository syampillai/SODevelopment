package com.storedobject.ui.ai;

import com.storedobject.ai.KnowledgeModule;
import com.storedobject.common.Executable;
import com.storedobject.common.StringList;
import com.storedobject.common.TriFunction;
import com.storedobject.core.*;
import com.storedobject.ui.Application;
import com.storedobject.ui.P5Viewer;
import com.storedobject.ui.TemplateView;
import com.vaadin.flow.component.Component;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import io.github.fatihcatalkaya.javatypst.JavaTypst;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.sql.Date;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The Knowledge class is an extension of the com.storedobject.ai.Knowledge class 
 * and implements the Executable interface. This class provides functionality to 
 * manage knowledge topics and interact with a chat view for execution and display purposes.
 * 
 * @author Syam
 */
public class Knowledge extends com.storedobject.ai.Knowledge implements Executable {

    final Application application;
    final Semaphore semaphore = new Semaphore(1, true);
    private ChatView chatView;
    private Set<Class<? extends StoredObject>> blockedDataClasses;
    private P5Viewer p5Viewer;

    /**
     * Default constructor.
     */
    public Knowledge() {
        this(null);
    }

    /**
     * Constructor with a topic string.
     *
     * @param topicString Topic (It could be a topic name or topic name followed by | and then class details). Topic
     *                    string may be stored as a Global Property or Text Content and can be specified with the
     *                    respective prefix "GP=" or "TC=".
     */
    public Knowledge(String topicString) {
        this(Application.get(), topicString);
    }

    private Knowledge(Application a, String topicString) {
        super(a, topicString);
        application = a;
        addModules(new UITools());
    }

    @Override
    public StringList getAttributes(Class<? extends StoredObject> c) {
        if(blockedDataClasses == null && isLogging()) {
            blockedDataClasses = new HashSet<>();
        }
        StringList list = super.getAttributes(c);
        if(list == null && isLogging() && !isRestricted(c)) {
            if(blockedDataClasses.add(c)) {
                StringBuilder s = new StringBuilder("Blocked Data Classes:  ");
                blockedDataClasses.forEach(dc -> s.append('\n').append(dc.getName()).append("  "));
                chatView.setSystemMessage(s.toString());
            }
        }
        return list;
    }

    /**
     * Set the topic.
     *
     * @param topic Topic.
     */
    @Override
    public void setTopic(String topic) {
        super.setTopic(topic == null || topic.isBlank() ? "None" : topic);
        if(chatView != null) chatView.setTopic(getTopicCaption());
    }

    /**
     * Get the caption for the topic.
     *
     * @return caption.
     */
    public String getTopicCaption() {
        return getTopic();
    }

    /**
     * Execute the knowledge (opens the chat view).
     */
    @Override
    public void execute() {
        application.access(() -> {
            if (chatView != null) chatView.close();
            chatView = new ChatView(this, getTopicCaption(), getExtraComponents());
            chatView.execute();
            chatView.setStartingPrompt(getStartingPrompt());
            application.closeMenu();
        });
    }

    /**
     * Retrieves an array of additional UI or functional components associated with this knowledge object.
     * This may include supplementary elements for enhanced interactivity or visual representation.
     *
     * @return An array of {@link Component} objects representing the extra components.
     *         If no extra components are available, an empty array is returned.
     */
    public Component[] getExtraComponents() {
        return new Component[0];
    }

    /**
     * Retrieves the starting prompt for the knowledge session.
     *
     * @return The starting prompt as a string. If no starting prompt is defined, it returns {@code null}.
     */
    public String getStartingPrompt() {
        return null;
    }

    /**
     * Retrieves the application instance associated with this knowledge object.
     *
     * @return The application instance.
     */
    public final Application getApplication() {
        return application;
    }

    @Override
    protected void error(Object message) {
        super.error(message);
        Application.error(message);
    }

    @Override
    public <T extends StoredObject> T get(Class<T> objectClass, String purpose) throws SOException {
        T object = get(objectClass, purpose, AcceptObject::new);
        if(object != null) {
            set(object, purpose);
        }
        return object;
    }

    /**
     * Retrieves an instance of the specified data class, configured and customized based on the provided purpose.
     * This method performs operations asynchronously and ensures thread-safety through semaphore synchronization.
     *
     * @param <T>         the type of data to be retrieved
     * @param dataClass   the `Class` object representing the type of data to be retrieved
     * @param purpose     a `String` describing the purpose or context for retrieving the data
     * @param formCreator a `TriFunction` that produces an `AcceptData` instance based on the provided arguments
     * @return an instance of type `T` representing the retrieved data
     * @throws SOException if the data retrieval is canceled, or no data is provided by the user
     */
    public <T> T get(Class<T> dataClass, String purpose, TriFunction<Class<T>, Knowledge, String, AcceptData<T>> formCreator) throws SOException {
        Semaphore semaphore = new Semaphore(1, true);
        semaphore.acquireUninterruptibly();
        AtomicReference<AcceptData<T>> adRef = new AtomicReference<>();
        application.access(() -> {
            AcceptData<T> ad = formCreator.accept(dataClass, this, purpose);
            customize(dataClass, ad, purpose);
            adRef.set(ad);
            semaphore.release();
        });
        semaphore.acquireUninterruptibly();
        semaphore.release();
        AcceptData<T> ad = adRef.get();
        ad.createFields();
        T data = ad.retrieveData();
        if(data == null) {
            throw new SOException("Unable to provide the required information - user cancelled the operation");
        } else {
            String label = ad.getDataLabel();
            if(label != null) {
                putToMemory(data, label);
            }
        }
        return data;
    }

    /**
     * Customizes the data form for a specific purpose.
     *
     * @param <T> The type of data being accepted via the form.
     * @param dataClass The data class.
     * @param acceptData The form that accepts data from the user.
     * @param purpose A string indicating the purpose of customization. This is typically used to provide descriptive context about the customization operation.
     */
    public <T> void customize(Class<T> dataClass, AcceptData<T> acceptData, String purpose) {
    }

    @Override
    public Date getDate(String purpose) throws SOException {
        return get(Date.class, purpose, (c, k, p) -> new AcceptDate(k, p));
    }

    @Override
    public DatePeriod getDatePeriod(String purpose) throws SOException {
        return get(DatePeriod.class, purpose, (c, k, p) -> new AcceptDatePeriod(k, p));
    }

    /**
     * Show a dashboard to the user who is currently chatting.
     *
     * @param name             The name of the dashboard to be displayed.
     * @param dashboardContent    The HTML5/CSS text content of the dashboard to be displayed.
     */
    public void showDashboard(String name, String dashboardContent) {
        application.access(() -> {
            TemplateView dashboard = new TemplateView(name, () -> dashboardContent);
            TemplateView.clearCache();
            dashboard.execute();
        });
    }

    public void drawP5Sketch(String name, String p5Sketch) {
        application.access(() -> {
            if(p5Viewer == null) {
                p5Viewer = new P5Viewer();
            }
            p5Viewer.setCaption(name);
            p5Viewer.setSketch(p5Sketch);
            p5Viewer.execute();
        });
    }

    private class UITools implements KnowledgeModule {

        @Tool("Show a dashboard to the user")
        public void showDashboard(
                @P("Name of the dashboard") String name,
                @P("""
                      HTML5/CSS content of the dashboard.
                      It should be self-containing HTML5/CSS text containing only at most one <style> tag and no JavaScript.
                      Images should be inline SVGs.
                      Do not use dark mode unless requested.
                      Make sure that texts are readable by providing sufficient contrast with the background color.
                      Use a color palette that is easy on the eyes.
                  """) String dashboardContent) {
            Knowledge.this.showDashboard(name, dashboardContent);
        }

        @Tool("Draw a P5.js sketch to the user to illustrate a concept, an idea, a process, or a pattern")
        public void drawP5Sketch(
                @P("Name of the sketch") String name,
                @P("""
                   P5.js sketch content.
                   Do not use any external libraries or functions. Any images used must be inline SVGs or embedded in the sketch.
                   The sketch should strictly follow the following template.
                   // --- TEMPLATE STARTS ---
                   // p.data may be used to store any data. It already contains the canvas size. This value may be changed externally and
                   // the sketch will resize accordingly.
                   p.data = new Map();
                   p.data.set("size", new Map());
                   p.data.get("size").set("width", 900);
                   p.data.get("size").set("height", 600);
                   // Insert any other helper functions here
                   function syncRequestedSize() {
                     const size = p.data.get("size");
                     const width = Math.floor(Number(size?.get("width")));
                     const height = Math.floor(Number(size?.get("height")));
                     if (!Number.isFinite(width) || !Number.isFinite(height) ||
                         width < 1 || height < 1) {
                       return;
                     }
                     if (p.width !== width || p.height !== height) {
                       console.log("Resizing canvas:", width, height);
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
                       // Insert the code for the drawing part
                   };
                   // --- TEMPLATE ENDS ---
                   """) String p5SketchContent) {
            Knowledge.this.drawP5Sketch(name, p5SketchContent);
        }

        private final Typst2PDF typst2PDF = new Typst2PDF();
        private int count = 0;
        @Tool("""
              Print the report content. Returns a JSON string containing the status of the content.
              If the content is valid, the JSON string will contain "status": "OK", otherwise error details.
              If any error is reported, call this tool again after fixing the error.
              """)
        public String printReport(@P("Name of the report") String name,
                              @P("""
                               Generate a complete, self-contained Typst document representing the requested report.
                            
                               OUTPUT REQUIREMENTS:
                               1. Return ONLY valid Typst source code.
                               2. Do NOT include Markdown code fences (```), explanations, introductions, or commentary.
                               3. Do NOT generate Markdown syntax. Use native Typst markup.
                               4. The document must be self-contained and directly compilable without additional files or dependencies.
                               5. Target Typst v0.15+ syntax.
                            
                               TYPOGRAPHY AND PAGE CONFIGURATION:
                               6. Set page geometry at the beginning of the document:
                                  #set page(paper: "a4", margin: 2cm)
                               7. Use standard fonts available in the rendering environment, such as
                                  Linux Libertine, New Computer Modern, or DejaVu Sans.
                                  Do not reference external fonts.
                               8. Use a consistent typographic hierarchy for report titles, section
                                  headings, subtitles, body text, captions, and annotations.
                               9. Use appropriate spacing and alignment. Avoid excessive whitespace
                                  and unnecessary page breaks.
                            
                               TYPOGRAPHY AND CHARACTER ESCAPING:
                               10. Escape special characters in ordinary text whenever they would
                                   otherwise be interpreted as Typst syntax.
                                   Pay particular attention to $, #, @, *, and _.
                                   For example, use \\$100 and \\#1 when these characters are
                                   intended literally.
                               11. Do not escape characters that are intentionally being used for
                                   Typst markup, mathematical expressions, code, labels, or other
                                   valid Typst constructs.
                            
                               TYPOGRAPHIC AND VISUAL ELEMENTS:
                               12. Use Typst's built-in functionality only. Do not import external
                                   packages, use @preview packages, or reference external libraries.
                               13. You may use built-in Typst elements and functions, including
                                   set, show, text, align, block, box, grid, table, stack, place,
                                   rect, line, circle, ellipse, polygon, image (only for embedded
                                   image data, if available), and other standard built-in features.
                               14. Use built-in colors, RGB/CMYK/HSV color definitions, fills,
                                   strokes, borders, and backgrounds.
                               15. Design reports professionally, with restrained colors, clear
                                   visual hierarchy, and consistent styling.
                               16. Use callout boxes, summary panels, and other visual components
                                   where they improve readability.
                               17. Use #block(breakable: false)[...] for small callout boxes or
                                   components that should remain together on a page. Do not use
                                   breakable: false for large content that may exceed one page.
                            
                               TABLE RULES:
                               18. Use native #table(...) for tabular data.
                               19. Always specify the number of columns correctly.
                               20. For column widths, use only valid Typst width values:
                                   - auto
                                   - Relative lengths such as 30% or 5cm
                                   - Fractional widths such as 1fr, 2fr, 3fr
                               21. NEVER use plain integers for column widths.
                                   Incorrect: columns: (2, 1)
                                   Correct:   columns: (2fr, 1fr)
                               22. Ensure that the number of cells in each table row matches
                                   the number of columns.
                               23. Use table.header(...) for header rows where appropriate.
                               24. Align numeric columns consistently, preferably to the right.
                               25. Use appropriate cell padding, borders, and alternating
                                   backgrounds where they improve readability.
                               26. Avoid tables wider than the available page width.
                                   Use sensible column widths and text wrapping.
                            
                               DIMENSION AND TYPE RULES:
                               27. Typst is strongly typed. Always provide values of the type
                                   expected by each element or function parameter.
                               28. Never use bare integers where Typst expects a length,
                                   relative length, fraction, ratio, or other typed value.
                               29. Use explicit units such as pt, cm, mm, em, or fr where required.
                               30. Use valid Typst syntax for colors, lengths, alignments,
                                   strokes, fills, and other styling properties.
                               31. Do not assume that CSS properties or CSS syntax are valid
                                   Typst properties or syntax.
                               32. Do not assume that syntax from other document-generation
                                   languages is compatible with Typst.
                            
                               PAGE LAYOUT AND CONTENT FLOW:
                               33. Ensure that content fits within the page boundaries.
                               34. Avoid awkward page splits, especially within small callouts,
                                   summary panels, and related visual components.
                               35. Allow large tables and lengthy content to flow naturally
                                   across pages.
                               36. Avoid unnecessarily large headings, excessive margins,
                                   oversized text, and excessive vertical spacing.
                               37. Use page breaks only when they improve the report structure.
                               38. Keep headings with their associated content wherever possible.
                            
                               DATA ACCURACY:
                               39. Preserve all supplied figures, dates, names, descriptions,
                                   and other source information accurately.
                               40. Do not invent missing information, figures, or explanations.
                               41. Do not silently modify or reconcile inconsistent figures.
                                   If the source data contains discrepancies, highlight them
                                   explicitly as data-quality observations.
                               42. Clearly distinguish between totals, subtotals, counts,
                                   percentages, and other statistical measures.
                               43. If categories can overlap, do not assume that their counts
                                   must add up to the overall total.
                            
                               VALIDATION:
                               44. Before returning the source, review the complete document
                                   for Typst syntax errors, invalid function arguments,
                                   invalid parameter types, unbalanced delimiters, and
                                   malformed table definitions.
                               45. Ensure that all referenced functions and elements are
                                   available in standard Typst without external packages.
                               46. Do not return pseudocode, incomplete markup, or placeholders.
                               47. The final output must be a complete Typst document ready
                                   for compilation.
                            
                               COMPILATION ERROR CORRECTION:
                               48. If the printReport tool returns status "ERROR", examine
                                   the compiler diagnostics carefully.
                               49. Correct the reported errors in the Typst source and call
                                   printReport again with the corrected complete document.
                               50. Do not merely repeat the previous source or make unrelated
                                   changes while correcting errors.
                               51. Continue the correction and compilation cycle until the
                                   tool reports status "OK".
                               52. If an error cannot be resolved confidently, investigate
                                   the underlying Typst syntax and make a reasonable correction
                                   rather than repeatedly submitting unchanged source.
                            
                               IMPORTANT:
                               The primary objective is to produce a professionally formatted,
                               accurate, complete, and successfully compilable Typst report.
                               Visual sophistication must never take precedence over syntactic
                               correctness or data accuracy.
                               """) String reportContent) {
            JSONMap m = new JSONMap();
            m.put("status", "OK");
            try {
                byte[] pdf = typst2PDF.generatePDF(reportContent);
                application.access(() -> application.view(name, new RawPDF(pdf)));
                count = 0;
            } catch (SOException se) {
                error(se);
                count = 0;
            } catch (Exception e) {
                count++;
                application.access(()-> chatView.setSystemResponse("Error occurred while generating the report... Fixing it..."));
                if(count > 6) {
                    application.log("Content:\n" + reportContent + "\n\n(" + count + ") Error: "
                            + e.getMessage());
                    application.access(()-> Application.error("Retries exceeded to fix report content produced by AI" ));
                    count = 0;
                } else {
                    m.put("status", "ERROR" );
                    m.put("message", e.getMessage());
                }
            }
            return m.toJSON().toString();
        }
    }

    private static final AtomicLong ID = new AtomicLong(1);

    private class RawPDF implements ContentProducer {

        private final long id = ID.getAndIncrement();
        private final byte[] pdf;

        private RawPDF(byte[] pdf) {
            this.pdf = pdf;
        }

        @Override
        public void produce() {
        }

        @Override
        public InputStream getContent() {
            return new ByteArrayInputStream(pdf);
        }

        @Override
        public String getFileExtension() {
            return "pdf";
        }

        @Override
        public String getFileName() {
            return "so-ai-" + id;
        }

        @Override
        public String getContentType() {
            return "application/pdf";
        }

        @Override
        public void setTransactionManager(TransactionManager transactionManager) {
        }

        @Override
        public TransactionManager getTransactionManager() {
            return application.getTransactionManager();
        }
    }

    private static class Typst2PDF implements AutoCloseable {

        private static final Duration COMPILE_TIMEOUT = Duration.ofSeconds(20);
        private final Semaphore cpuGate = new Semaphore(Runtime.getRuntime().availableProcessors());
        private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

        Typst2PDF() {
            // Trigger one-time WASM-to-JVM bytecode warmup on startup
            executor.submit(() -> JavaTypst.render("= Warmup"));
        }

        byte[] generatePDF(String markup) throws Exception {
            markup = markup.trim();
            if (markup.startsWith("```")) {
                markup = markup.replaceFirst("^```(?:typst)?\\s*", "");
            }
            if (markup.endsWith("```")) {
                markup = markup.substring(0, markup.length() - 3);
            }
            markup = markup.trim();
            cpuGate.acquire();
            final String m = markup;
            try {
                Future<byte[]> task = executor.submit(() -> JavaTypst.render(m));
                return task.get(COMPILE_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                throw new SOException("Typst compilation timed out (possible infinite loop in generated markup)");
            } finally {
                cpuGate.release();
            }
        }

        @Override
        public void close() {
            executor.close();
        }
    }
}
