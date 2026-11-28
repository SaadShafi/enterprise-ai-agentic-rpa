package com.saadshafi.enterpriseai.agenticrpa.domain.workflow;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Shared data passed between steps (e.g. reservation id, payment id). */
public final class WorkflowContext {

    private final String workflowId;
    private final Map<String, Object> data = new ConcurrentHashMap<>();

    public WorkflowContext(String workflowId, Map<String, Object> input) {
        this.workflowId = workflowId;
        data.putAll(input);
    }

    public String workflowId() {
        return workflowId;
    }

    public Object get(String key) {
        return data.get(key);
    }

    public void put(String key, Object value) {
        data.put(key, value);
    }

    public String idempotencyKey(String step) {
        return workflowId + ":" + step;
    }
}
