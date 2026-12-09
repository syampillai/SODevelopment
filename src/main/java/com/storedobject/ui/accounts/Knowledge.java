package com.storedobject.ui.accounts;

import com.storedobject.core.*;

import java.util.function.Predicate;

public class Knowledge extends com.storedobject.ui.ai.Knowledge {

    public Knowledge() {
        this(null);
    }

    public Knowledge(String topicString) {
        super(topicString);
        addDataClass(Account.class, "Chart", "FinancialBalance AS Balance");
        addDataClass(AccountChart.class, "Name", "Type");
    }

    @Override
    public <T extends StoredObject> void customize(QueryBuilder<T> queryBuilder) {
        if(queryBuilder.getObjectClass() == Account.class) {
            queryBuilder.any(true);
            queryBuilder.where("SystemEntity=" + getSystemEntity().getId());
        }
        super.customize(queryBuilder);
    }

    @Override
    public <T extends StoredObject> Predicate<T> getFilter(QueryBuilder<T> queryBuilder) {
        if(queryBuilder.getObjectClass() == Account.class) {
            return a -> !(a instanceof OffsetAccount || a instanceof AccountTitle);
        }
        return null;
    }

    @Override
    public String getTopicCaption() {
        return "Accounts";
    }
}
