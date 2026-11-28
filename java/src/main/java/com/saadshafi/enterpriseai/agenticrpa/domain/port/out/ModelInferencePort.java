package com.saadshafi.enterpriseai.agenticrpa.domain.port.out;

import com.saadshafi.enterpriseai.agenticrpa.domain.model.Prediction;
import com.saadshafi.enterpriseai.agenticrpa.domain.model.TaskRequest;

/** Outbound port (driven side): any model runtime (Python service, ONNX, DJL) can implement it. */
@FunctionalInterface
public interface ModelInferencePort {

    Prediction predict(TaskRequest request);
}
