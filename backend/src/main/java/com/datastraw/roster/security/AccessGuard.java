package com.datastraw.roster.security;

import com.datastraw.roster.domain.Assignment;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.Pod;
import com.datastraw.roster.domain.Role;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component("access")
public class AccessGuard {

    public void requireAdmin(AuthPrincipal current) {
        if (current == null || current.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Admin role required");
        }
    }

    public void requireAuthenticated(AuthPrincipal current) {
        if (current == null) {
            throw new AccessDeniedException("Authentication required");
        }
    }

    public void requireEmployeeRead(AuthPrincipal current, Employee employee) {
        requireAuthenticated(current);
        if (current.getRole() == Role.ADMIN) {
            return;
        }
        if (current.getRole() == Role.POD_LEAD
                && employee.getPod().getPodLead().getId().equals(current.getId())) {
            return;
        }
        if (current.getRole() == Role.EMPLOYEE
                && employee.getUser().getId().equals(current.getId())) {
            return;
        }
        throw new AccessDeniedException("Not allowed to access this employee");
    }

    public void requireEmployeeWrite(AuthPrincipal current) {
        requireAdmin(current);
    }

    public void requireAssignmentRead(AuthPrincipal current, Assignment assignment) {
        requireAuthenticated(current);
        if (current.getRole() == Role.ADMIN) {
            return;
        }
        if (current.getRole() == Role.POD_LEAD
                && assignment.getEmployee().getPod().getPodLead().getId().equals(current.getId())) {
            return;
        }
        if (current.getRole() == Role.EMPLOYEE
                && assignment.getEmployee().getUser().getId().equals(current.getId())) {
            return;
        }
        throw new AccessDeniedException("Not allowed to access this assignment");
    }

    public void requireBrandWrite(AuthPrincipal current) {
        requireAdmin(current);
    }

    public void requirePodWrite(AuthPrincipal current) {
        requireAdmin(current);
    }

    /**
     * Pod views are scoped to the person: admins can read any pod, a pod lead
     * can read only the pod they lead, and an employee can read only their own
     * pod. The viewer employee is resolved by the caller (null for non-employees).
     */
    public void requirePodRead(AuthPrincipal current, Pod pod, Employee viewer) {
        requireAuthenticated(current);
        if (current.getRole() == Role.ADMIN) {
            return;
        }
        if (current.getRole() == Role.POD_LEAD
                && pod.getPodLead().getId().equals(current.getId())) {
            return;
        }
        if (current.getRole() == Role.EMPLOYEE && viewer != null
                && viewer.getPod().getId().equals(pod.getId())) {
            return;
        }
        throw new AccessDeniedException("Not allowed to access this pod");
    }

    public void requireProcessWrite(AuthPrincipal current) {
        requireAdmin(current);
    }

    public void requireAssignmentWrite(AuthPrincipal current) {
        requireAdmin(current);
    }

    public void requireEmployeeScheduleWrite(AuthPrincipal current, Employee employee) {
        requireAuthenticated(current);
        if (current.getRole() == Role.ADMIN) {
            return;
        }
        if (current.getRole() == Role.POD_LEAD
                && employee.getPod().getPodLead().getId().equals(current.getId())) {
            return;
        }
        if (current.getRole() == Role.EMPLOYEE
                && employee.getUser().getId().equals(current.getId())) {
            return;
        }
        throw new AccessDeniedException("Not allowed to change this employee's schedule data");
    }

    public void requireLeaveDecision(AuthPrincipal current, Employee employee) {
        requireAuthenticated(current);
        if (current.getRole() == Role.ADMIN) {
            return;
        }
        if (current.getRole() == Role.POD_LEAD
                && employee.getPod().getPodLead().getId().equals(current.getId())) {
            return;
        }
        throw new AccessDeniedException("Not allowed to decide leave for this employee");
    }
}
