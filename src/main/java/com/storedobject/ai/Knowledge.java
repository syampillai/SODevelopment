package com.storedobject.ai;

import com.storedobject.common.SORuntimeException;
import com.storedobject.common.StringList;
import com.storedobject.core.*;

import java.math.BigInteger;
import java.sql.Date;
import java.util.*;
import java.util.concurrent.Future;
import java.util.function.Predicate;

/**
 * The Knowledge class serves as a repository to manage entities and related attributes within the scope of a transactional context.
 * It also provides tools and utility methods for managing stored objects, entities, and their associated attributes.
 *
 * @author Syam
 */
public class Knowledge implements Reporter {

    private final TransactionManager tm;
    private final Map<Class<?>, Map<String, Object>> memory = new HashMap<>();
    final Map<String, Class<? extends StoredObject>> entities = new HashMap<>();
    final Map<Class<? extends StoredObject>, StringList> attributes = new HashMap<>();
    final Collection<Object> modules = new ArrayList<>();
    private Chat chat;
    Date date;
    DatePeriod datePeriod;
    private boolean logging = false;
    private String topic;

    /**
     * Creates an instance of the Knowledge class using the specified Device.
     * The TransactionManager instance required by the Knowledge class is retrieved
     * from the provided Device's server.
     *
     * @param device the Device instance from which the associated TransactionManager
     *               is retrieved to initialize the Knowledge object
     */
    public Knowledge(Device device) {
        this(device, null);
    }

    public Knowledge(Device device, String topicDetails) {
        this(device.getServer().getTransactionManager(), topicDetails);
    }

    /**
     * Creates an instance of the Knowledge class with the specified TransactionManager.
     *
     * @param tm the TransactionManager instance to be used with this Knowledge object
     */
    public Knowledge(TransactionManager tm) {
        this(tm, null);
    }

    public Knowledge(TransactionManager tm, String topicDetails) {
        this.tm = tm;
        setTopic(topicDetails);
    }

    /**
     * Set the topic for the knowledge base.
     * @param topic Topic
     */
    public void setTopic(String topic) {
        this.topic = topic;
    }

    /**
     * Get the topic for the knowledge base.
     * @return Topic
     */
    public String getTopic() {
        return topic;
    }

    /**
     * Log an error message.
     * @param message Error message
     */
    protected void error(Object message) {
        log(message);
    }

    /**
     * Retrieves additional knowledge or metadata in the form of a JSONMap object.
     * This information, if available, will be sent to the AI service each time a request is made.
     *
     * @return a JSONMap containing extra knowledge or metadata, or null if no data is available.
     */
    public JSONMap getExtraKnowledge() {
        return null;
    }

    /**
     * Retrieves a list of attributes associated with the specified class of type {@code StoredObject}.
     *
     * @param c The class of type {@code StoredObject} for which attributes are to be retrieved.
     * @return A {@code StringList} containing the attributes of the specified class, or {@code null}
     *         if access is restricted.
     */
    public StringList getAttributes(Class<? extends StoredObject> c) {
        if(isRestricted(c)) {
            return null;
        }
        return getAtt(c);
    }

    private StringList getAtt(Class<? extends StoredObject> c) {
        StringList a;
        while(StoredObject.class.isAssignableFrom(c)) {
            if(c == StoredObject.class) return null;
            a = this.attributes.get(c);
            if(a != null) return a;
            //noinspection unchecked
            c = (Class<? extends StoredObject>) c.getSuperclass();
        }
        return null;
    }

    /**
     * Determines whether the specified class is a restricted type.
     *
     * @param c the class to check, which should extend StoredObject
     * @return true if the class is restricted, otherwise false
     */
    protected boolean isRestricted(Class<? extends StoredObject> c) {
        return c == SystemEntity.class || c == SystemUser.class || c == SystemUserGroup.class;
    }

    /**
     * Retrieves the TransactionManager instance associated with this Knowledge object.
     *
     * @return The {@code TransactionManager} instance used by this Knowledge object.
     */
    public final TransactionManager getTransactionManager() {
        return tm;
    }

    /**
     * Checks if a chat session is currently active.
     *
     * @return true if a chat session exists and is not closed, false otherwise.
     */
    public boolean isChatting() {
        return chat != null && !chat.isClosed();
    }

    /**
     * Add class details to the knowledge base. The class names could be data classes or knowledge modules.
     *
     * @param classDetails Class details (Format: className1|className2|... or friendlyName,className1,param1,param2|...).
     *                     Class names could be data classes or knowledge modules.
     *                     Class names can be ended with "/ANY" or other filter conditions.
     */
    public void add(String classDetails) {
    }

    /**
     * Adds one or more knowledge modules to the knowledge. Modules provide additional
     * functionality or capabilities to enhance the knowledge interaction.
     *
     * @param modules The knowledge modules to be added. Each module can be any non-null object implementing {@link KnowledgeModule}.
     *              If any module is null, it is ignored.
     */
    public final void addModules(KnowledgeModule... modules) {
        if(isChatting()) {
            throw new SORuntimeException("Cannot add knowledge modules when a chat is active");
        }
        if(modules != null) {
            for(KnowledgeModule module : modules) {
                if(module != null) {
                    this.modules.add(module);
                }
            }
        }
    }

    /**
     * Adds a data class to the knowledge base with an optional list of attributes.
     * The data class is associated with a friendly name for easier identification.
     * Optionally, attributes can be specified to define additional metadata.
     *
     * @param friendlyName The user-friendly name to associate with the data class. If null or empty,
     *                     a default label based on the class name will be used.
     * @param c The class type that extends {@code StoredObject} to add to the knowledge base.
     * @param attributes Optional attributes to associate with the data class.
     */
    public final void addDataClass(String friendlyName, Class<? extends StoredObject> c, String... attributes) {
        if(isChatting()) {
            throw new SORuntimeException("Cannot add data class when a chat is active");
        }
        if(friendlyName == null || friendlyName.isEmpty()) {
            friendlyName = StringUtility.makeLabel(c).toLowerCase();
        }
        entities.put(friendlyName.toLowerCase(), c);
        if(attributes != null) {
            StringList s = StringList.create(attributes);
            if(!s.isEmpty()) {
                this.attributes.put(c, s);
            }
        }
    }

    /**
     * Adds a data class to the internal configuration using the specified class type and optional attributes.
     *
     * @param c         The class type to be added, extending {@link StoredObject}.
     * @param attributes Optional attributes associated with the class, represented as an array of strings.
     */
    public final void addDataClass(Class<? extends StoredObject> c, String... attributes) {
        addDataClass(null, c, attributes);
    }

    /**
     * Adds a data class to the knowledge base with an optional list of attributes.
     * The data class is associated with a friendly name for easier identification.
     * Optionally, attributes can be specified to define additional metadata.
     *
     * @param friendlyName The user-friendly name to associate with the data class. If null or empty,
     *                     a default label based on the class name will be used.
     * @param dataClassName The name of the data class to add to the knowledge base.
     * @param attributes Optional attributes to associate with the data class.
     */
    public final void addDataClass(String friendlyName, String dataClassName, String... attributes) {
        dataClassName = ApplicationServer.guessClass(dataClassName);
        Class<?> clazz;
        try {
            clazz = JavaClassLoader.getLogic(dataClassName);
        } catch (ClassNotFoundException e) {
            throw new SORuntimeException("Class not found: " + dataClassName, e);
        }
        if(StoredObject.class.isAssignableFrom(clazz)) {
            //noinspection unchecked
            addDataClass(friendlyName, (Class<? extends StoredObject>) clazz);
        } else {
            throw new SORuntimeException("Class is not a data class: " + dataClassName);
        }
    }

    /**
     * Adds a data class to the knowledge base.
     *
     * @param dataClassName The name of the data class to add to the knowledge base.
     */
    public final void addDataClass(String dataClassName) {
        addDataClass((String) null, dataClassName);
    }

    /**
     * Creates a new chat instance using a default memory retention limit of 10 messages.
     * This method is a convenience overload of the {@code createChat(int rememberHistory)} method and
     * delegates to it with a predefined value for {@code rememberHistory}.
     *
     * @return A new {@code Chat} instance with default parameters.
     * @throws Exception If there is an issue, creating the chat instance or accessing required resources.
     */
    public final Chat createChat() throws Exception {
        return createChat(10);
    }

    /**
     * Creates a new chat instance with a specified memory retention limit for recent chat messages.
     * This method delegates the creation of the chat instance to the AI associated with the current
     * session of the TransactionManager.
     *
     * @param rememberHistory The number of recent chat messages to retain in memory.
     *                         Values below 1 default to 10, and values above 100 are capped at 100.
     * @return A new {@code Chat} instance configured with the current knowledge and memory parameters.
     * @throws Exception If an error occurs during the creation of the chat instance.
     */
    public final Chat createChat(int rememberHistory) throws Exception {
        if(chat != null && !chat.isClosed()) {
            throw new Exception("Chat already exists");
        }
        chat = new Chat() {
            @Override
            public Future<String> ask(String message) {
                return null;
            }

            @Override
            public void abort() {
            }

            @Override
            public void close() {
            }

            @Override
            public boolean isClosed() {
                return false;
            }

            @Override
            public void setChatClosedListener(Runnable listener) {
            }

            @Override
            public int getInputTokenCount() {
                return 0;
            }

            @Override
            public int getOutputTokenCount() {
                return 0;
            }

            @Override
            public int getTotalInputTokenCount() {
                return 0;
            }

            @Override
            public int getTotalOutputTokenCount() {
                return 0;
            }

            @Override
            public void setLogging(boolean logging) {
            }

            @Override
            public boolean isLogging() {
                return false;
            }
        };
        return chat;
    }

    /**
     * Logs the specified object if logging is enabled in the current configuration.
     * This method uses the associated TransactionManager's logging mechanism.
     *
     * @param anything the object to be logged. Can represent any information or data
     *                 the caller wishes to record in the log.
     */
    public void log(Object anything) {
        if(logging) {
            tm.log(anything);
        }
    }

    /**
     * Sets the logging state for the Knowledge object.
     *
     * @param logging a boolean value indicating whether logging should be enabled (true) or disabled (false)
     */
    public void setLogging(boolean logging) {
        this.logging = logging;
    }

    /**
     * Indicates whether logging is currently enabled for the Knowledge instance.
     *
     * @return {@code true} if logging is enabled, {@code false} otherwise.
     */
    public boolean isLogging() {
        return logging;
    }

    /**
     * Retrieves an {@code Id} object based on the provided string representation of the identifier.
     * If the string is invalid, logs an error in the given {@code JSONMap} and returns {@code null}.
     *
     * @param map      The {@code JSONMap} instance to store error details in case of an invalid ID.
     * @param idString The string representation of the identifier to be converted into an {@code Id}.
     * @return An {@code Id} object constructed from the provided string, or {@code null} if the string is invalid.
     */
    public final Id getId(JSONMap map, String idString) {
        Id id;
        try {
            id = new Id(new BigInteger(idString));
        } catch (Throwable ignored) {
            map.put("error", "Invalid ID - " + idString);
            id = null;
        }
        return id;
    }

    /**
     * Retrieves the class of a specified entity by its name.
     * If the entity name is invalid or not found in the available entities,
     * an error message is added to the provided JSONMap and {@code null} is returned.
     *
     * @param <T> the type of the class that extends StoredObject
     * @param map the JSONMap used to store error messages if the entity name is invalid
     * @param entityName the name of the entity for which the class is to be retrieved
     * @return the class of the specified entity if found; otherwise, {@code null}
     */
    public final <T extends StoredObject> Class<T> getClass(JSONMap map, String entityName) {
        if(entityName == null || entityName.isEmpty()) {
            map.put("error", "Invalid entity name - " + entityName);
            return null;
        }
        @SuppressWarnings("unchecked") Class<T> c = (Class<T>) entities.get(entityName);
        if(c == null) {
            map.put("error", "Invalid entity name - " + entityName);
            return null;
        }
        return c;
    }

    /**
     * Returns the cached query builder for the specified class, creating and caching one if necessary.
     *
     * @param <T> the type of stored object
     * @param objectClass the stored object class to query
     * @return the query builder for the specified class
     */
    protected final <T extends StoredObject> QueryBuilder<T> getQueryBuilder(Class<T> objectClass) {
        return QueryBuilder.from(objectClass);
    }

    /**
     * Returns the cached query builder for the specified class, creating and caching one if necessary.
     *
     * @param <T> the type of stored object
     * @param objectClass the stored object class to query
     * @param operation the operation to customize the query builder for -
     *                  Operation code - G: Get, L: List, C: Count, 'l': Links, 'm': Master
     * @return the query builder for the specified class
     */
    protected <T extends StoredObject> QueryBuilder<T> getQueryBuilder(Class<T> objectClass, char operation) {
        QueryBuilder<T> qb = getQueryBuilder(objectClass);
        qb.where(getSelectedDatePeriod());
        customize(qb, operation);
        return qb;
    }

    /**
     * Saves a collection of {@code StoredObject} instances to a specified {@code JSONMap} under
     * the given name. Each object in the collection is individually processed and saved.
     * Errors during the save process for individual objects are ignored.
     *
     * @param map     The {@code JSONMap} in which the objects are to be saved.
     * @param name    The name of the key under which the array of objects will be saved in the map.
     * @param objects An {@code ObjectIterator} containing the objects to be saved. Each object
     *                must extend {@code StoredObject}.
     * @param <T>     The type of the {@code StoredObject}.
     */
    public final  <T extends StoredObject> void save(JSONMap map, String name, ObjectIterator<T> objects) {
        map.put("datePeriod", getSelectedDatePeriod());
        JSONMap.Array a = map.array(name);
        for(T o: objects) {
            try {
                o.save(a.map(), null, false, true, this::getAttributes);
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Saves the provided object using the specified parameters and updates the given JSONMap.
     * If the object is null, the JSONMap will report an error with the provided name.
     *
     * @param map    the {@code JSONMap} where the save operation results or errors will be recorded.
     * @param name   the name or identifier used to associate with the saved object or error message.
     * @param object the {@code StoredObject} to be saved. If null, an error message is added to the map.
     * @param <T>    the type of the object extending {@code StoredObject} to be saved.
     */
    public final <T extends StoredObject> void save(JSONMap map, String name, T object) {
        if(object == null) {
            map.put("error", name + " not found");
        } else {
            try {
                object.save(map, name, false, true, this::getAttributes);
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Lists all stored objects of the specified type.
     * <p>Note: For classes that implement {@link HasDate}, it will apply date filtering.</p>
     *
     * @param <T> the type of stored objects to be listed; it must extend {@code StoredObject}.
     * @param c the {@code Class} object representing the type of stored objects to be listed.
     * @return an {@code ObjectIterator<T>} containing all stored objects of the specified type.
     */
    public <T extends StoredObject> ObjectIterator<T> list(Class<T> c) {
        QueryBuilder<T> queryBuilder = QueryBuilder.from(c);
        customize(queryBuilder);
        return queryBuilder.where(getSelectedDatePeriod()).list();
    }

    /**
     * Counts the number of instances of the specified class that exist in storage.
     * <p>Note: For classes that implement {@link HasDate}, it will apply date filtering.</p>
     *
     * @param <T> the type of the class extending {@code StoredObject}.
     * @param c the class whose instances need to be counted.
     * @return the number of instances of the specified class in storage.
     */
    public <T extends StoredObject> int count(Class<T> c) {
        QueryBuilder<T> queryBuilder = QueryBuilder.from(c);
        customize(queryBuilder);
        return queryBuilder.where(getSelectedDatePeriod()).count();
    }

    /**
     * Retrieves a stored object of the specified type and purpose.
     *
     * @param <T>     The type of the stored object to retrieve, extending {@code StoredObject}.
     * @param c       The class object representing the type of the stored object to retrieve.
     * @param purpose The purpose or reason for retrieving the stored object, represented as a string.
     * @throws SOException if an error occurs while retrieving the stored object or unable to provide the requested object.
     * @return The stored object of the specified type.
     */
    public <T extends StoredObject> T get(Class<T> c, String purpose) throws SOException {
        QueryBuilder<T> queryBuilder = QueryBuilder.from(c);
        customize(queryBuilder);
        T o = queryBuilder.get();
        if(o != null) {
            putToMemory(o);
            set(o, purpose);
        }
        return o;
    }

    /**
     * Sets the specified object with the given purpose. This method is invoked whenever an object is received/selected
     * via {@link #get(Class, String)}. Before setting the object, it is put into memory.
     *
     * @param <T>      the type of the object extending StoredObject
     * @param object   the object to be set
     * @param purpose  the purpose associated with the object
     */
    public <T extends StoredObject> void set(T object, String purpose) {
    }

    /**
     * Customizes the given QueryBuilder instance with specific conditions or modifications
     * for querying objects of type T, where T extends StoredObject.
     *
     * @param queryBuilder the QueryBuilder instance to be customized
     * @param operation Operation code - G: Get, L: List, C: Count, 'l': Links, 'm': Master
     * @param <T>      the type of the object extending StoredObject
     */
    public <T extends StoredObject> void customize(QueryBuilder<T> queryBuilder, char operation) {
        customize(queryBuilder);
    }

    /**
     * Customizes the given QueryBuilder instance with specific conditions or modifications
     * for querying objects of type T, where T extends StoredObject.
     *
     * @param queryBuilder the QueryBuilder instance to be customized
     */
    public <T extends StoredObject> void customize(QueryBuilder<T> queryBuilder) {
    }

    /**
     * Get the load-filter to be applied when query is executed.
     *
     * @param queryBuilder the QueryBuilder instance to be customized
     * @param <T>      the type of the object extending StoredObject
     */
    public <T extends StoredObject> Predicate<T> getFilter(QueryBuilder<T> queryBuilder) {
        return null;
    }

    public String getNameOf(Class<? extends StoredObject> c) {
        String name = StringUtility.makeLabel(c);
        if(c == entities.get(name.toLowerCase())) return name;
        for(String k: entities.keySet()) {
            if(c == entities.get(k)) return k;
        }
        return name;
    }

    /**
     * Retrieves the current date based on the provided purpose.
     *
     * @param purpose A description or context for the date retrieval, used to determine the specific logic if applicable.
     * @return The current date as a {@code Date} object.
     * @throws SOException If an error occurs during date retrieval.
     */
    public Date getDate(String purpose) throws SOException {
        return date;
    }

    /**
     * Retrieves the date period based on the specified purpose.
     *
     * @param purpose the purpose for which the date period is being requested
     * @return a {@code DatePeriod} object representing the calculated date range
     * @throws SOException if an error occurs while determining the date period
     */
    public DatePeriod getDatePeriod(String purpose) throws SOException {
        return datePeriod;
    }

    /**
     * Sets the current date.
     *
     * @param date The date to be assigned. If null, the date is not updated.
     */
    public void setDate(Date date) {
        if(date != null) this.date = date;
    }

    /**
     * Sets the current date period.
     *
     * @param datePeriod the DatePeriod instance to set; if null, the datePeriod will not be updated
     */
    public void setDatePeriod(DatePeriod datePeriod) {
        if(datePeriod != null) this.datePeriod = datePeriod;
    }

    /**
     * Stores a given value into memory with optional settings for keys and metadata.
     *
     * @param value the object to be stored in memory. This parameter must not be null.
     */
    public final void putToMemory(Object value) {
        putToMemory(value, null, null);
    }

    /**
     * Stores the given value in memory with an optional context and associated name.
     *
     * @param value the object to be stored in memory
     * @param name the identifier name associated with the stored object
     */
    public final void putToMemory(Object value, String name) {
        putToMemory(value, null, name);
    }

    /**
     * Stores the given value in memory under the specified type and name.
     * If the name is null, an empty string will be used as the name.
     * If the type is null, the runtime class of the value will be used as the type.
     * If the type is not assignable from the value's class, the operation is ignored.
     *
     * @param value the object to store in memory; must not be null
     * @param type the class under which the value will be stored; if null, the runtime class of the value will be used
     * @param name the identifier for the value; if null, an empty string will be used
     */
    public final void putToMemory(Object value, Class<?> type, String name) {
        if(value == null) {
            return;
        }
        if(type == null) {
            type = value.getClass();
        } else if(!type.isAssignableFrom(value.getClass())) {
            return;
        }
        if(name == null) {
            //noinspection unchecked
            name = StoredObject.class.isAssignableFrom(type) ? getNameOf((Class<? extends StoredObject>) type) : "";
        }
        memory.computeIfAbsent(type, k -> new HashMap<>()).put(name, value);
    }

    /**
     * Removes all instances of the specified type from memory. Optionally, this method
     * can be extended to support specific conditions or filters depending on the
     * implementation of the overloaded method being called.
     *
     * @param type the class type of the objects to be removed from memory; must not be null
     */
    public final void removeFromMemory(Class<?> type) {
        removeFromMemory(type, null);
    }

    /**
     * Removes an entry associated with the specified class type and name from memory.
     *
     * @param type The class type for which the memory entry should be removed. Cannot be null.
     * @param name The name of the entry to remove. If null, an empty string will be used.
     */
    public final void removeFromMemory(Class<?> type, String name) {
        if(type == null) {
            return;
        }
        Map<String, Object> m = memory.get(type);
        if(m == null) {
            return;
        }
        if(name == null) {
            //noinspection unchecked
            name = StoredObject.class.isAssignableFrom(type) ? getNameOf((Class<? extends StoredObject>) type) : "";
        }
        m.remove(name);
        if(m.isEmpty()) {
            memory.remove(type);
        }
    }

    /**
     * Retrieves an object of the specified type from memory.
     * If the object is not found, it may return null or a default value depending on the implementation.
     *
     * @param <O> the type of the object to retrieve
     * @param type the class representation of the type to retrieve from memory
     * @return the object of the specified type from memory, or null if not found
     */
    public final <O> O getFromMemory(Class<O> type) {
        return getFromMemory(type, null);
    }

    /**
     * Retrieves an object of the specified type and name from memory.
     *
     * @param <O> the type of the object to retrieve
     * @param type the class type of the object to retrieve; must not be null
     * @param name the name associated with the object in memory; if null, an empty string is used
     * @return the object from memory if found, or null if no matching entry exists
     */
    public final <O> O getFromMemory(Class<O> type, String name) {
        if(type == null) {
            return null;
        }
        Map<String, Object> m = memory.get(type);
        if(m == null) {
            return null;
        }
        if(name == null) {
            //noinspection unchecked
            name = StoredObject.class.isAssignableFrom(type) ? getNameOf((Class<? extends StoredObject>) type) : "";
        }
        //noinspection unchecked
        return (O)m.get(name);
    }

    /**
     * Clears the memory by removing all stored data.
     * This method provides a mechanism to reset or free up memory resources
     * by clearing the contents of the memory storage. Call this method when
     * memory cleanup is required to release resources or prevent memory-related issues.
     * Note that after invoking this method, all previously stored data
     * will be lost and cannot be retrieved.
     */
    public final void clearMemory() {
        memory.clear();
        date = DateUtility.today();
        datePeriod = new DatePeriod(DateUtility.startOfMonth(DateUtility.addMonth(date, -12)), date);
    }

    /**
     * Retrieves the selected date. If no date is currently stored in memory,
     * the method prompts the user to select a date. If the user fails to
     * select a date or an error occurs during the selection process,
     * the current date is used as the fallback.
     *
     * @return The selected date, either retrieved from memory, chosen by
     *         the user, or the current date as a default if other options fail.
     */
    public final Date getSelectedDate() {
        return date;
    }

    /**
     * Retrieves the selected date period. If no date period is available in memory,
     * attempts to fetch a new date period. If this also fails, defaults to a date
     * period ranging from the start of the current month to today's date.
     *
     * @return the selected date period, either retrieved from memory, fetched
     *         dynamically, or defaulted to the start of the current month to today.
     */
    public final DatePeriod getSelectedDatePeriod() {
        return datePeriod;
    }

    /**
     * Retrieves a selected object of the specified class type. If the object is not found
     * in memory, it attempts to retrieve it using predefined logic and stores it in memory
     * for future reference.
     *
     * @param <O> the type of the object extending StoredObject
     * @param objectClass the class type of the object to retrieve
     * @return the retrieved object of the specified type
     */
    public final <O extends StoredObject> O getSelected(Class<O> objectClass) {
        String name = getNameOf(objectClass);
        O so = getFromMemory(objectClass, name);
        if(so == null) {
            try {
                so = get(objectClass, "Choose");
                putToMemory(so, name);
            } catch (SOException ignored) {
            }
        }
        if(so == null) {
            so = StoredObject.get(objectClass);
            putToMemory(so, name);
        }
        return so;
    }
}
