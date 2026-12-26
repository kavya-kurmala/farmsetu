package com.farmsetu.exception;

import java.time.Instant;
import java.util.Map;

/** Uniform JSON error body returned by every API endpoint. */
public record ErrorResponse(Instant timestamp, int status, String error, String message, Map<String, String> fieldErrors) {
}
