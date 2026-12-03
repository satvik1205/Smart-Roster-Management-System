package com.datastraw.roster.dto;

/**
 * Lean read model for the employee list endpoint. Selecting only these columns
 * avoids hydrating full {@code Employee}, {@code AppUser} and {@code Pod}
 * entities (and their associations) just to render the people ledger.
 */
public interface EmployeeListProjection {
    Long getId();

    Long getUserId();

    String getEmail();

    Long getPodId();

    String getPodName();

    String getName();

    boolean getActive();
}
