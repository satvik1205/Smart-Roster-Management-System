package com.datastraw.roster.domain;

public enum ConflictType {
    NO_AVAILABLE_EMPLOYEE(ConflictSeverity.HIGH),
    INSUFFICIENT_COVERAGE(ConflictSeverity.HIGH),
    OVERLAP(ConflictSeverity.HIGH),
    RULE_VIOLATED(ConflictSeverity.HIGH),
    PREFERENCE_VIOLATED(ConflictSeverity.LOW),
    COVERAGE_GAP(ConflictSeverity.HIGH);

    private final ConflictSeverity severity;

    ConflictType(ConflictSeverity severity) {
        this.severity = severity;
    }

    public ConflictSeverity getSeverity() {
        return severity;
    }
}
