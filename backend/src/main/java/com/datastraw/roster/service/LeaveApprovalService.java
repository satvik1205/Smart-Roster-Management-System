package com.datastraw.roster.service;

import com.datastraw.roster.domain.ConflictSeverity;
import com.datastraw.roster.domain.LeaveRequest;
import com.datastraw.roster.domain.LeaveStatus;
import com.datastraw.roster.domain.RosterConflict;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.dto.ApproveLeaveRequest;
import com.datastraw.roster.dto.LeaveApprovalResultDto;
import com.datastraw.roster.dto.LeaveRequestDto;
import com.datastraw.roster.dto.RosterConflictDto;
import com.datastraw.roster.repository.LeaveRequestRepository;
import com.datastraw.roster.repository.RosterEntryRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Approving leave is a roster-affecting decision: only the dates where the
 * employee actually has roster entries are revalidated, leaving every other
 * conflict row untouched.
 */
@Service
@RequiredArgsConstructor
public class LeaveApprovalService {
    private final LeaveRequestRepository leaveRepository;
    private final RosterEntryRepository entryRepository;
    private final RosterValidationService validationService;
    private final RosterContextLoader contextLoader;
    private final BackupSuggestionService backupSuggestionService;
    private final AccessGuard accessGuard;
    private final Clock clock;

    @Transactional
    public LeaveApprovalResultDto approve(Long leaveId, ApproveLeaveRequest request,
                                          AuthPrincipal current) {
        LeaveRequest leave = leaveRepository.findById(leaveId)
                .orElseThrow(() -> ApiException.notFound("Leave request not found"));
        accessGuard.requireLeaveDecision(current, leave.getEmployee());
        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw ApiException.conflict("LEAVE_ALREADY_DECIDED",
                    "This leave request has already been decided");
        }

        leave.setStatus(LeaveStatus.APPROVED);
        leave.setDecisionNote(request == null || request.decisionNote() == null
                || request.decisionNote().isBlank()
                ? null
                : request.decisionNote().trim());
        leave.setDecidedAt(clock.instant());
        leaveRepository.save(leave);

        List<RosterEntry> impactedEntries = entryRepository
                .findAllByEmployeeIdAndWorkDateBetween(
                        leave.getEmployee().getId(), leave.getStartDate(), leave.getEndDate());
        Map<YearMonth, Set<LocalDate>> datesByMonth = new TreeMap<>();
        for (RosterEntry entry : impactedEntries) {
            datesByMonth.computeIfAbsent(YearMonth.from(entry.getWorkDate()),
                            ignored -> new java.util.TreeSet<>())
                    .add(entry.getWorkDate());
        }

        List<LocalDate> revalidatedDates = new ArrayList<>();
        List<RosterConflictDto> conflicts = new ArrayList<>();
        for (Map.Entry<YearMonth, Set<LocalDate>> scoped : datesByMonth.entrySet()) {
            YearMonth month = scoped.getKey();
            List<LocalDate> dates = scoped.getValue().stream().sorted().toList();
            List<RosterConflict> revalidated = validationService.recomputeDates(month, dates);
            RosterContext context = contextLoader.load(month);
            List<RosterEntry> monthEntries = entryRepository.findAllByWorkDateBetween(
                    month.atDay(1), month.atEndOfMonth());
            conflicts.addAll(toDtos(revalidated, context, monthEntries));
            revalidatedDates.addAll(dates);
        }

        revalidatedDates.sort(LocalDate::compareTo);
        return new LeaveApprovalResultDto(
                LeaveRequestDto.from(leave),
                revalidatedDates,
                conflicts.size(),
                (int) conflicts.stream()
                        .filter(conflict -> conflict.severity() == ConflictSeverity.HIGH)
                        .count(),
                conflicts);
    }

    private List<RosterConflictDto> toDtos(List<RosterConflict> conflicts,
                                           RosterContext context,
                                           List<RosterEntry> entries) {
        return conflicts.stream()
                .map(conflict -> RosterConflictDto.from(conflict,
                        backupSuggestionService.suggest(conflict, context, entries)))
                .toList();
    }
}
