package com.saadshafi.enterpriseai.agenticrpa.domain.port.out;

import com.saadshafi.enterpriseai.agenticrpa.domain.model.TaskRequest;
import com.saadshafi.enterpriseai.agenticrpa.domain.model.TaskResult;

/** Outbound port for the audit trail (log, database or event store). */
@FunctionalInterface
public interface AuditPort {

    void record(TaskRequest request, TaskResult result);
}
