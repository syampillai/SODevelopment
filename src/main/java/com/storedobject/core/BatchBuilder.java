package com.storedobject.core;

import java.math.BigInteger;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

/**
 * Builds batched iterators for retrieving {@link StoredObject}s that match a query.
 * Results are fetched in ascending ID order, with each batch starting after the last ID returned.
 *
 * @param <T> the type of stored object to retrieve
 * @author Syam
 */
public class BatchBuilder<T extends StoredObject> {

    private final QueryBuilder<T> queryBuilder;
    private final int batchSize;

    /**
     * Creates a batch builder for all objects of the specified class, using the default batch size.
     *
     * @param objectClass the class of objects to retrieve
     */
    public BatchBuilder(Class<T> objectClass) {
        this(objectClass, 0);
    }

    /**
     * Creates a batch builder for all objects of the specified class.
     *
     * @param objectClass the class of objects to retrieve
     * @param batchSize the maximum number of objects to fetch in each batch; values less than or equal to zero use 100
     */
    public BatchBuilder(Class<T> objectClass, int batchSize) {
        this(objectClass, false, batchSize);
    }

    /**
     * Creates a batch builder for all objects of the specified class, using the default batch size.
     *
     * @param objectClass the class of objects to retrieve
     * @param any whether to retrieve all objects, including those who are inherited or not.
     */
    public BatchBuilder(Class<T> objectClass, boolean any) {
        this(objectClass, false, 0);
    }

    /**
     * Creates a batch builder for all objects of the specified class.
     *
     * @param objectClass the class of objects to retrieve
     * @param any whether to retrieve all objects, including those who are inherited or not.
     * @param batchSize the maximum number of objects to fetch in each batch; values less than or equal to zero use 100
     */
    public BatchBuilder(Class<T> objectClass, boolean any, int batchSize) {
        this(QueryBuilder.from(objectClass).any(any), batchSize);
    }

    /**
     * Creates a batch builder for the specified query, using the default batch size.
     *
     * @param queryBuilder the query defining which objects to retrieve
     */
    public BatchBuilder(QueryBuilder<T> queryBuilder) {
        this(queryBuilder, 0);
    }

    /**
     * Creates a batch builder for the specified query.
     *
     * @param queryBuilder the query defining which objects to retrieve
     * @param batchSize the maximum number of objects to fetch in each batch; values less than or equal to zero use 100
     */
    public BatchBuilder(QueryBuilder<T> queryBuilder, int batchSize) {
        this.queryBuilder = queryBuilder;
        this.batchSize = batchSize <= 0 ? 100 : batchSize;
    }

    /**
     * Creates an iterator that retrieves matching objects in batches.
     *
     * @return an iterator over matching objects in ascending ID order
     */
    public final ObjectIterator<T> list() {
        return ObjectIterator.create(new IteratorSupplier());
    }

    /**
     * Creates an iterator that retrieves the IDs of matching objects in batches.
     *
     * @return an iterator over matching object IDs in ascending order
     */
    public final Iterator<Id> idIterator() {
        return new IdIterator();
    }

    /**
     * Creates an iterable that supplies a new batched ID iterator for each iteration.
     *
     * @return an iterable over matching object IDs in ascending order
     */
    public final Iterable<Id> idIterable() {
        return this::idIterator;
    }

    private class IteratorSupplier implements Supplier<ObjectIterator<T>> {

        private BigInteger id = BigInteger.ZERO;

        @Override
        public ObjectIterator<T> get() {
            if(id == null) return null;
            String where = queryBuilder.getWhereClause();
            if(where == null) {
                where = "T.Id>" + id;
            } else {
                where = "(" + where + ") AND T.Id>" + id;
            }
            List<T> list = StoredObject.list(null, queryBuilder.getObjectClass(), where, "T.Id",
                    queryBuilder.getAny(), 0, batchSize, null).toList();
            if(list.isEmpty()) {
                id = null;
                return null;
            }
            id = list.getLast().getId().get();
            return ObjectIterator.create(list);
        }
    }

    private class IdListSupplier {

        private BigInteger id = BigInteger.ZERO;

        private List<Id> list() {
            if(id == null) return null;
            String where = queryBuilder.getWhereClause();
            if(where == null) {
                where = "T.Id>" + id;
            } else {
                where = "(" + where + ") AND T.Id>" + id;
            }
            List<Id> list = new ArrayList<>();
            try(Query q = StoredObject.query(null, queryBuilder.getObjectClass(), "T.Id", where,
                    "T.Id", queryBuilder.getAny(), 0, batchSize, null)) {
                for(ResultSet rs: q) {
                    try {
                        list.add(new Id(rs.getBigDecimal(1)));
                    } catch (SQLException ignored) {
                    }
                }
            }
            if(list.isEmpty()) {
                id = null;
                return null;
            }
            id = list.getLast().get();
            return list;
        }
    }

    private class IdIterator implements Iterator<Id> {

        private final IdListSupplier supplier = new IdListSupplier();
        private List<Id> list;
        private int index = -1;

        private void tryNext() {
            list = supplier.list();
            if(list != null) index = 0;
        }

        @Override
        public boolean hasNext() {
            if(index < 0) tryNext();
            return index >= 0;
        }

        @Override
        public Id next() {
            if(index < 0) tryNext();
            if(index < 0) throw new NoSuchElementException();
            Id id = list.get(index);
            index++;
            if(index >= list.size()) {
                index = -1;
                list = null;
            }
            return id;
        }
    }
}
