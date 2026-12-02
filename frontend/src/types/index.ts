export type Role = 'ADMIN' | 'POD_LEAD' | 'EMPLOYEE';

export type ProcessName = 'CS' | 'ACC' | 'RETENTION' | 'NDR' | 'OPS';

export type CalendarType = 'DAYS_365' | 'EXCEPT_HOLIDAYS' | 'SUN_HOLIDAY_OFF';

export type Weekday =
  | 'MONDAY'
  | 'TUESDAY'
  | 'WEDNESDAY'
  | 'THURSDAY'
  | 'FRIDAY'
  | 'SATURDAY'
  | 'SUNDAY';

export type LeaveType = 'LEAVE' | 'COMP_OFF';

export type LeaveStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export interface User {
  id: number;
  email: string;
  role: Role;
  active: boolean;
  employeeId: number | null;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: User;
}

export interface Employee {
  id: number;
  userId: number;
  email: string;
  podId: number;
  podName: string;
  name: string;
  active: boolean;
}

export interface Brand {
  id: number;
  name: string;
  active: boolean;
}

export interface Process {
  id: number;
  name: ProcessName;
}

export interface Pod {
  id: number;
  name: string;
  podLeadId: number;
  podLeadEmail: string;
}

export interface Assignment {
  id: number;
  employeeId: number;
  employeeName: string;
  podId: number;
  podName: string;
  brandId: number;
  brandName: string;
  processId: number;
  processName: ProcessName;
}

export interface EmployeeInput {
  email: string;
  password: string;
  name: string;
  podId: number;
  active?: boolean;
}

export interface EmployeeUpdateInput {
  name: string;
  podId: number;
  active?: boolean;
}

export interface BrandInput {
  name: string;
  active?: boolean;
}

export interface PodInput {
  name: string;
  podLeadId: number;
}

export interface AssignmentInput {
  employeeId: number;
  brandId: number;
  processId: number;
}

export interface BrandProcessRule {
  processId: number;
  processName: string;
  minHeadcount: number;
}

export interface BrandOperatingRule {
  brandId: number;
  calendarType: CalendarType;
  processRules: BrandProcessRule[];
}

export interface BrandOperatingRuleInput {
  calendarType: CalendarType;
  processRules: Array<{ processId: number; minHeadcount: number }>;
}

export interface EmployeeAvailability {
  employeeId: number;
  weeklyOffDays: Weekday[];
  maxWeeklyOffDays: number;
}

export interface EmployeeAvailabilityInput {
  weeklyOffDays: Weekday[];
}

export interface LeaveRequest {
  id: number;
  employeeId: number;
  employeeName: string;
  podId: number;
  podName: string;
  type: LeaveType;
  startDate: string;
  endDate: string;
  status: LeaveStatus;
  reason: string | null;
  decisionNote: string | null;
  createdAt: string;
  decidedAt: string | null;
}

export interface LeaveRequestInput {
  employeeId: number;
  type: LeaveType;
  startDate: string;
  endDate: string;
  reason?: string;
}

export interface PublicHoliday {
  id: number;
  name: string;
  date: string;
}

export interface PublicHolidayInput {
  name: string;
  date: string;
}

export type ConflictType =
  | 'NO_AVAILABLE_EMPLOYEE'
  | 'INSUFFICIENT_COVERAGE'
  | 'OVERLAP'
  | 'RULE_VIOLATED'
  | 'PREFERENCE_VIOLATED'
  | 'COVERAGE_GAP';

export type ConflictSeverity = 'HIGH' | 'LOW';

export interface RosterEntry {
  id: number;
  employeeId: number;
  employeeName: string;
  podId: number;
  podName: string;
  brandId: number;
  brandName: string;
  processId: number;
  processName: ProcessName;
  workDate: string;
  published: boolean;
  overrideReason: string | null;
  lastEditedAt: string | null;
  lastEditedBy: string | null;
}

export interface RosterCoverage {
  brandId: number;
  brandName: string;
  processId: number;
  processName: ProcessName;
  calendarType: CalendarType;
  minHeadcount: number;
  openDays: number;
  requiredSlots: number;
  scheduledSlots: number;
  coveragePercent: number;
  conflictCount: number;
  highConflictCount: number;
}

export interface RosterMonth {
  year: number;
  month: number;
  generated: boolean;
  published: boolean;
  generatedAt: string | null;
  publishedAt: string | null;
  conflictCount: number;
  highConflictCount: number;
  entries: RosterEntry[];
  coverage: RosterCoverage[];
}

export interface BackupSuggestion {
  employeeId: number;
  employeeName: string;
  podId: number;
  podName: string;
  monthAssignments: number;
}

export interface RosterConflict {
  id: number;
  type: ConflictType;
  severity: ConflictSeverity;
  workDate: string;
  brandId: number | null;
  brandName: string | null;
  processId: number | null;
  processName: ProcessName | null;
  employeeId: number | null;
  employeeName: string | null;
  message: string;
  backups: BackupSuggestion[];
}

export interface RosterPeriodInput {
  year: number;
  month: number;
}

export interface RosterPublishInput {
  override: boolean;
}

export interface PublishResult {
  year: number;
  month: number;
  published: boolean;
  entriesPublished: number;
  conflictCount: number;
  highConflictCount: number;
  overridden: boolean;
  publishedAt: string;
}

// Phase 4 — manual editing, views and change handling.

export interface RosterEntryUpdateInput {
  employeeId: number;
  brandId?: number;
  processId?: number;
  overrideReason: string;
}

export interface RosterEditResult {
  entry: RosterEntry;
  conflicts: RosterConflict[];
  conflictCount: number;
  highConflictCount: number;
}

export interface RosterEditLog {
  id: number;
  entryId: number;
  workDate: string;
  previousEmployeeId: number | null;
  previousEmployeeName: string | null;
  newEmployeeId: number | null;
  newEmployeeName: string | null;
  brandId: number | null;
  brandName: string | null;
  processId: number | null;
  processName: ProcessName | null;
  overrideReason: string;
  editedByUserId: number | null;
  editedByEmail: string | null;
  editedAt: string;
}

export interface RosterSimulateChangeInput {
  entryId?: number;
  proposedEmployeeId?: number;
  employeeId?: number;
  startDate?: string;
  endDate?: string;
}

export interface RosterAffectedSlot {
  brandId: number;
  brandName: string;
  processId: number;
  processName: ProcessName;
  workDate: string;
  required: number;
  scheduledBefore: number;
  scheduledAfter: number;
  covered: boolean;
  entryIds: number[];
  backups: BackupSuggestion[];
}

export interface RosterChangeSimulation {
  mode: 'ABSENCE' | 'REASSIGNMENT';
  employeeId: number;
  employeeName: string;
  startDate: string;
  endDate: string;
  entriesBefore: number;
  entriesAfter: number;
  affectedEntries: number;
  conflictsBefore: number;
  conflictsAfter: number;
  highConflictsBefore: number;
  highConflictsAfter: number;
  affectedSlots: RosterAffectedSlot[];
  introducedConflicts: RosterConflict[];
  resolvedConflicts: RosterConflict[];
}

export interface RosterPodMember {
  employeeId: number;
  employeeName: string;
  email: string;
  active: boolean;
}

export interface RosterPodView {
  podId: number;
  podName: string;
  podLeadId: number;
  podLeadEmail: string;
  year: number;
  month: number;
  generated: boolean;
  published: boolean;
  members: RosterPodMember[];
  entries: RosterEntry[];
  conflicts: RosterConflict[];
  conflictCount: number;
  highConflictCount: number;
}

export interface RosterBrandView {
  brandId: number;
  brandName: string;
  calendarType: CalendarType;
  year: number;
  month: number;
  generated: boolean;
  published: boolean;
  entries: RosterEntry[];
  coverage: RosterCoverage[];
  conflicts: RosterConflict[];
  conflictCount: number;
  highConflictCount: number;
}

export interface RosterProcessView {
  processId: number;
  processName: ProcessName;
  year: number;
  month: number;
  generated: boolean;
  published: boolean;
  entries: RosterEntry[];
  coverage: RosterCoverage[];
  conflicts: RosterConflict[];
  conflictCount: number;
  highConflictCount: number;
}

export interface EmployeeScheduleDay {
  date: string;
  dayOfWeek: Weekday;
  weeklyOff: boolean;
  onApprovedLeave: boolean;
  scheduled: boolean;
  entries: RosterEntry[];
}

export interface EmployeeSchedule {
  employeeId: number;
  employeeName: string;
  podId: number;
  podName: string;
  startDate: string;
  endDate: string;
  days: EmployeeScheduleDay[];
}

export interface ApproveLeaveInput {
  decisionNote?: string;
}

export interface LeaveApprovalResult {
  leave: LeaveRequest;
  revalidatedDates: string[];
  conflictCount: number;
  highConflictCount: number;
  conflicts: RosterConflict[];
}
