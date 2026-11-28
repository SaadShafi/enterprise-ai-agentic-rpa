package com.saadshafi.enterpriseai.agenticrpa.domain.port.in;

import com.saadshafi.enterpriseai.agenticrpa.domain.model.TaskRequest;
import com.saadshafi.enterpriseai.agenticrpa.domain.model.TaskResult;

/** Inbound port (driving side): what the outside world can ask this service to do. */
public interface AnalyzeTaskUseCase {

    TaskResult analyze(TaskRequest request);
}
