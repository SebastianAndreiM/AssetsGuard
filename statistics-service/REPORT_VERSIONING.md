# Report Versioning & Schema Validation

## Overview

This document describes the report versioning, schema validation, and backward compatibility system implemented in Step 12.

## Architecture

### 1. Report Envelope Format

All reports are stored in a stable envelope format:

```json
{
  "meta": {
    "analysis_version": "v3",
    "ai_model": "gemini-2.5-flash-lite",
    "generated_at": "2025-01-01T10:00:00Z",
    "schema_revision": 1
  },
  "data": {
    "project_name": "bitcoin",
    "final_score": 72,
    "verdict": "Moderate",
    "score_breakdown": { ... },
    "probabilities": { ... },
    ...
  }
}
```

**Benefits:**
- `meta` is stable and never changes
- `data` can evolve without breaking existing code
- Easy to add new schema versions later

### 2. Entity Fields

`AssetReport` entity now includes:
- `analysisVersion` (String, nullable) - e.g., "v3"
- `aiModel` (String, nullable) - e.g., "gemini-2.5-flash-lite"
- `analysisGeneratedAt` (Instant, nullable) - when analysis was generated

**Migration Notes:**
- Existing rows will have `null` for these fields (backward compatible)
- New reports will always populate these fields
- Null-safe access throughout the codebase

### 3. Schema Validation

**ReportValidator Interface:**
- `validate(JsonNode reportData)` - validates data against schema
- `getSupportedVersion()` - returns version this validator supports

**V3ReportValidator:**
- Validates required fields: `project_name`, `final_score`, `verdict`, `score_breakdown`, `probabilities`, `evidence_sources`
- Validates field types and ranges
- Handles invalid assets (when `is_valid_asset` is false)

**Validation Flow:**
1. AI returns JSON
2. Convert to JsonNode
3. Get validator for analysis version
4. Validate against schema
5. If valid → wrap in envelope and store
6. If invalid → reject, preserve existing report, release lock

### 4. Backward Compatibility

**ReportAdapter:**
- Adapts stored JSON to `ReportEnvelope` format
- Handles:
  - New envelope format → return as-is
  - Legacy raw AI JSON → wrap into envelope with best-effort meta
  - Malformed JSON → return safe placeholder

**Legacy Format Handling:**
- Legacy reports use `analysis_version = "legacy"`
- `generated_at` defaults to `lastUpdatedAt` if not available
- `ai_model` is null for legacy reports

### 5. API Response Format

Stable API response shape:

```json
{
  "asset": "bitcoin",
  "freshness": "FRESH",
  "facts": {
    "normalized_asset_key": "bitcoin",
    "collected_at": "2025-01-01T10:00:00Z"
  },
  "analysis": {
    "meta": { ... },
    "data": { ... }
  },
  "generatedAt": "2025-01-01T10:00:00Z",
  "status": "ready",
  "message": null
}
```

**Guarantees:**
- Always returns this shape, regardless of stored format
- Legacy reports are automatically adapted
- Malformed reports return safe placeholder

## Error Handling

### Validation Failures

**For Existing Reports:**
- Validation failure → do NOT overwrite existing report
- Release lock
- Return existing report (may be stale, but valid)

**For New Reports:**
- Validation failure → store failure marker JSON
- Report marked as invalid

### AI Failures

**Network/Timeout Errors:**
- Store failure marker
- Release lock
- Return existing report if available

**Schema Validation Errors:**
- Do NOT store anything
- Preserve existing report
- Log error clearly

## Example Flows

### Successful Analysis Flow

1. Request comes in for STALE/EXPIRED report
2. Acquire processing lock
3. Call AI provider
4. Receive AI JSON response
5. Convert to JsonNode
6. Validate via `V3ReportValidator`
7. Wrap into `ReportEnvelope`
8. Store envelope JSON + metadata fields
9. Release lock
10. Return updated report

### Validation Failure Flow

1. Request comes in for STALE/EXPIRED report
2. Acquire processing lock
3. Call AI provider
4. Receive AI JSON response
5. Convert to JsonNode
6. Validation fails → `ValidationException` thrown
7. Do NOT store anything
8. Release lock
9. Return existing report (preserved)

### Legacy Report Retrieval Flow

1. Request comes in for report
2. Load `AssetReport` from DB
3. `reportJson` contains legacy raw AI JSON
4. `ReportAdapter.adaptStored()` wraps it into envelope
5. API response uses envelope format
6. Client receives stable format

## Files Created/Modified

### New Files
- `org.example.report.ReportEnvelope` - Envelope model
- `org.example.report.ReportMetadata` - Metadata record
- `org.example.report.ValidationException` - Validation exception
- `org.example.report.ReportValidator` - Validator interface
- `org.example.report.V3ReportValidator` - V3 validator implementation
- `org.example.report.ReportAdapter` - Legacy format adapter
- `org.example.report.ReportValidatorRegistry` - Validator registry

### Modified Files
- `AssetReport` - Added versioning fields
- `AssetReportService` - Integrated validation and envelope wrapping
- `AssetReportEnvelopeResponse` - Updated to use adapter and return stable format
- `StatisticsController` - Updated to pass adapter to response factory

## Testing Examples

### Valid Report Envelope
```json
{
  "meta": {
    "analysis_version": "v3",
    "ai_model": "gemini-2.5-flash-lite",
    "generated_at": "2025-01-01T10:00:00Z",
    "schema_revision": 1
  },
  "data": {
    "project_name": "bitcoin",
    "final_score": 72,
    "verdict": "Moderate",
    "score_breakdown": { ... },
    "probabilities": { ... },
    "evidence_sources": [ ... ]
  }
}
```

### Legacy Report Adaptation
**Stored (legacy):**
```json
{
  "project_name": "bitcoin",
  "final_score": 72,
  "verdict": "Moderate",
  ...
}
```

**Adapted (envelope):**
```json
{
  "meta": {
    "analysis_version": "legacy",
    "ai_model": null,
    "generated_at": "2025-01-01T10:00:00Z",
    "schema_revision": 1
  },
  "data": {
    "project_name": "bitcoin",
    "final_score": 72,
    "verdict": "Moderate",
    ...
  }
}
```

### Invalid Output Handling
**AI returns malformed JSON:**
- Validation fails
- Existing report preserved
- Lock released
- Error logged
- Client receives existing report (may be stale)

## Future Extensibility

### Adding New Schema Version

1. Create `V4ReportValidator implements ReportValidator`
2. Register in `ReportValidatorRegistry`
3. Update `ReportEnvelope.CURRENT_SCHEMA_REVISION` if needed
4. AI provider returns `analysis_version = "v4"`
5. System automatically uses V4 validator

### Schema Evolution

- Add new fields to `data` → backward compatible
- Remove fields from `data` → requires new version
- Change `meta` structure → requires new schema revision
- Change validation rules → requires new validator version

## Benefits

✅ **Versioning**: Reports are versioned and can evolve safely
✅ **Validation**: Bad AI output never enters database
✅ **Backward Compatibility**: Old reports still work
✅ **Stable API**: API shape never breaks
✅ **Production-Ready**: Handles edge cases gracefully

