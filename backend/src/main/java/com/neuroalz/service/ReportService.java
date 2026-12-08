package com.neuroalz.service;

import com.neuroalz.dto.PatientReportDto;
import com.neuroalz.entity.*;
import com.neuroalz.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private MedicationLogRepository medicationLogRepository;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Autowired
    private ConversationMemoryRepository conversationMemoryRepository;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private GeofenceRepository geofenceRepository;

    @Autowired
    private SafetyAlertRepository safetyAlertRepository;

    public User validateCaregiverAccess(User caregiver, Long patientId) {
        if (caregiver == null || !"CAREGIVER".equals(caregiver.getRole())) {
            throw new SecurityException("Unauthorized access: Caregiver role required");
        }
        if (patientId == null) {
            throw new IllegalArgumentException("Patient ID is required");
        }

        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));

        if (!"PATIENT".equals(patient.getRole())) {
            throw new IllegalArgumentException("Requested user is not a patient");
        }

        if (!patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver)) {
            throw new SecurityException("Unauthorized: Patient is not linked to this caregiver");
        }

        return patient;
    }

    @Transactional(readOnly = true)
    public PatientReportDto generateReport(User caregiver, Long patientId, int days) {
        if (days != 7 && days != 30) {
            if (days <= 0 || days > 365) {
                throw new IllegalArgumentException("Invalid report period. Allowed standard periods are 7 or 30 days.");
            }
        }

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(days - 1);

        return generateReport(caregiver, patientId, startDate, endDate, days);
    }

    @Transactional(readOnly = true)
    public PatientReportDto generateReport(User caregiver, Long patientId, LocalDate startDate, LocalDate endDate, int days) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date");
        }
        if (endDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("End date cannot be in the future");
        }
        long diff = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (diff > 365) {
            throw new IllegalArgumentException("Report date range cannot exceed 365 days");
        }

        User patient = validateCaregiverAccess(caregiver, patientId);

        PatientReportDto report = new PatientReportDto();
        report.setPatientId(patient.getId());
        report.setPatientName(patient.getFullName());
        report.setPatientCode(patient.getPatientCode());
        report.setDays(days > 0 ? days : (int) diff);
        report.setStartDate(startDate);
        report.setEndDate(endDate);
        report.setReportPeriod(String.format("%s to %s (%d days)", startDate, endDate, diff));

        // 1. Medication Adherence
        buildMedicationAdherenceSection(report, patient, startDate, endDate);

        // 2. Patient Activity
        buildActivitySection(report, patient, startDate, endDate);

        // 3. Conversation & Memory Summary
        buildConversationSection(report, patient, startDate, endDate);

        // 4. Safety Summary
        buildSafetySection(report, patient, startDate, endDate);

        return report;
    }

    private void buildMedicationAdherenceSection(PatientReportDto report, User patient, LocalDate startDate, LocalDate endDate) {
        List<MedicationLog> medLogs = medicationLogRepository
                .findByPatientAndScheduledDateBetweenOrderByScheduledDateDescScheduledTimeDesc(patient, startDate, endDate);

        PatientReportDto.MedicationAdherenceReportDto medSection = report.getMedicationAdherence();
        long total = medLogs.size();
        long taken = medLogs.stream().filter(l -> l.getStatus() == MedicationLogStatus.TAKEN).count();
        long skipped = medLogs.stream().filter(l -> l.getStatus() == MedicationLogStatus.SKIPPED).count();
        long missed = medLogs.stream().filter(l -> l.getStatus() == MedicationLogStatus.MISSED).count();
        long pending = medLogs.stream().filter(l -> l.getStatus() == MedicationLogStatus.PENDING).count();

        medSection.setTotalScheduled(total);
        medSection.setTakenCount(taken);
        medSection.setSkippedCount(skipped);
        medSection.setMissedCount(missed);
        medSection.setPendingCount(pending);

        if (total == 0) {
            medSection.setHasData(false);
            medSection.setAdherencePercentage(null);
            medSection.setStatusNote("Insufficient data: No scheduled medications recorded for this period.");
        } else {
            medSection.setHasData(true);
            double rate = (taken * 100.0) / total;
            medSection.setAdherencePercentage(Math.round(rate * 10.0) / 10.0);
            medSection.setStatusNote(String.format("%d of %d scheduled doses taken (%.1f%% adherence rate)", taken, total, medSection.getAdherencePercentage()));
        }

        List<PatientReportDto.MedicationLogItemDto> recentLogs = medLogs.stream().limit(25).map(log -> {
            PatientReportDto.MedicationLogItemDto item = new PatientReportDto.MedicationLogItemDto();
            item.setId(log.getId());
            item.setMedicationName(log.getMedication() != null ? log.getMedication().getName() : log.getMedicationNameSnapshot());
            item.setDosage(log.getMedication() != null ? log.getMedication().getDosage() : log.getDosageSnapshot());
            item.setScheduledDate(log.getScheduledDate());
            item.setScheduledTime(log.getScheduledTime());
            item.setStatus(log.getStatus() != null ? log.getStatus().name() : "PENDING");
            item.setRespondedAt(log.getRespondedAt());
            return item;
        }).collect(Collectors.toList());

        medSection.setRecentLogs(recentLogs);
    }

    private void buildActivitySection(PatientReportDto report, User patient, LocalDate startDate, LocalDate endDate) {
        LocalDateTime startDateTime = startDate.atStartOfDay();
        LocalDateTime endDateTime = endDate.atTime(LocalTime.MAX);

        List<ActivityLog> actLogs = activityLogRepository
                .findByPatientAndCreatedAtBetweenOrderByCreatedAtDesc(patient, startDateTime, endDateTime);

        PatientReportDto.ActivityReportDto actSection = report.getActivitySummary();
        actSection.setTotalCount(actLogs.size());

        Map<String, Long> countsByType = new LinkedHashMap<>();
        for (ActivityLog log : actLogs) {
            String typeName = log.getActivityType() != null ? log.getActivityType().name() : "OTHER";
            countsByType.merge(typeName, 1L, Long::sum);
        }
        actSection.setCountsByType(countsByType);

        if (actLogs.isEmpty()) {
            actSection.setHasData(false);
        } else {
            actSection.setHasData(true);
        }

        List<PatientReportDto.ActivityItemDto> recentList = actLogs.stream().limit(20).map(log -> {
            PatientReportDto.ActivityItemDto item = new PatientReportDto.ActivityItemDto();
            item.setId(log.getId());
            String type = log.getActivityType() != null ? log.getActivityType().name() : "OTHER";
            item.setActivityType(type);
            item.setTypeDisplay(formatActivityType(type));
            item.setTitle(log.getTitle());
            item.setDescription(log.getDescription());
            item.setCreatedAt(log.getCreatedAt());
            return item;
        }).collect(Collectors.toList());

        actSection.setRecentActivities(recentList);
    }

    private void buildConversationSection(PatientReportDto report, User patient, LocalDate startDate, LocalDate endDate) {
        LocalDateTime startDateTime = startDate.atStartOfDay();
        LocalDateTime endDateTime = endDate.atTime(LocalTime.MAX);

        List<ConversationMemory> memories = conversationMemoryRepository
                .findByPatientAndCreatedAtBetweenOrderByCreatedAtDesc(patient, startDateTime, endDateTime);

        PatientReportDto.ConversationReportDto convSection = report.getConversationSummary();
        convSection.setTotalConversations(memories.size());

        List<String> dates = memories.stream()
                .map(m -> m.getCreatedAt().toLocalDate().toString())
                .distinct()
                .limit(10)
                .collect(Collectors.toList());
        convSection.setRecentConversationDates(dates);

        // Fetch Main Summaries from People associated with this patient
        List<Person> people = personRepository.findByPatientIdOrderByCreatedAtDesc(patient.getId());
        List<PatientReportDto.MainSummaryItemDto> mainSummaries = new ArrayList<>();
        for (Person person : people) {
            if (person.getMainSummary() != null && !person.getMainSummary().trim().isEmpty() &&
                    !person.getMainSummary().equalsIgnoreCase("No important memories recorded yet.")) {
                PatientReportDto.MainSummaryItemDto mainSummaryItem = new PatientReportDto.MainSummaryItemDto();
                mainSummaryItem.setPersonId(person.getId());
                mainSummaryItem.setPersonName(person.getName());
                mainSummaryItem.setRelationship(person.getRelationship());
                mainSummaryItem.setSummary(person.getMainSummary());
                mainSummaries.add(mainSummaryItem);
            }
        }
        convSection.setMainSummaries(mainSummaries);

        // Recent conversation summaries
        List<PatientReportDto.ConversationItemDto> recentConvList = memories.stream()
                .filter(m -> m.getSummary() != null && !m.getSummary().trim().isEmpty() &&
                        !m.getSummary().equalsIgnoreCase("No understandable speech to summarize."))
                .limit(15)
                .map(m -> {
                    PatientReportDto.ConversationItemDto item = new PatientReportDto.ConversationItemDto();
                    item.setId(m.getId());
                    String personName = "Unknown";
                    if (m.getPerson() != null) {
                        personName = m.getPerson().getName();
                    } else if (m.getFamilyMember() != null) {
                        personName = m.getFamilyMember().getName();
                    }
                    item.setPersonName(personName);
                    item.setCreatedAt(m.getCreatedAt());
                    item.setSummary(m.getSummary());
                    return item;
                }).collect(Collectors.toList());

        convSection.setRecentConversations(recentConvList);

        if (memories.isEmpty() && mainSummaries.isEmpty()) {
            convSection.setHasData(false);
        } else {
            convSection.setHasData(true);
        }
    }

    private void buildSafetySection(PatientReportDto report, User patient, LocalDate startDate, LocalDate endDate) {
        LocalDateTime startDateTime = startDate.atStartOfDay();
        LocalDateTime endDateTime = endDate.atTime(LocalTime.MAX);

        PatientReportDto.SafetyReportDto safetySection = report.getSafetySummary();

        // Geofence status
        Optional<Geofence> geofenceOpt = geofenceRepository.findByPatientId(patient.getId());
        if (geofenceOpt.isPresent()) {
            safetySection.setGeofenceConfigured(geofenceOpt.get().getEnabled() != null && geofenceOpt.get().getEnabled());
            safetySection.setGeofenceRadius(geofenceOpt.get().getRadiusMeters() != null ? geofenceOpt.get().getRadiusMeters().doubleValue() : null);
        } else {
            safetySection.setGeofenceConfigured(false);
            safetySection.setGeofenceRadius(null);
        }

        // Active alerts
        List<SafetyAlert> activeAlerts = safetyAlertRepository.findByPatientAndActiveTrue(patient);
        if (!activeAlerts.isEmpty()) {
            safetySection.setHasActiveAlert(true);
            SafetyAlert latest = activeAlerts.get(0);
            double dist = latest.getDistanceMeters() != null ? latest.getDistanceMeters() : 0.0;
            double rad = latest.getRadiusMeters() != null ? latest.getRadiusMeters() : 0.0;
            safetySection.setActiveAlertMessage(String.format("Active alert: Patient is %.0fm away from center (Safe radius: %.0fm)",
                    dist, rad));
        } else {
            safetySection.setHasActiveAlert(false);
            safetySection.setActiveAlertMessage("No active safety alerts. Patient is within configured safety perimeter.");
        }

        // Zone exits and returns
        List<ActivityLog> actLogs = activityLogRepository
                .findByPatientAndCreatedAtBetweenOrderByCreatedAtDesc(patient, startDateTime, endDateTime);

        long exitsFromActivities = actLogs.stream().filter(l -> l.getActivityType() == ActivityType.SAFETY_ZONE_EXITED).count();
        long returnsFromActivities = actLogs.stream().filter(l -> l.getActivityType() == ActivityType.SAFETY_ZONE_ENTERED).count();

        List<SafetyAlert> alertsInRange = safetyAlertRepository
                .findByPatientAndCreatedAtBetweenOrderByCreatedAtDesc(patient, startDateTime, endDateTime);

        long exitsFromAlerts = alertsInRange.size();
        long returnsFromAlerts = alertsInRange.stream().filter(a -> a.getResolvedAt() != null &&
                !a.getResolvedAt().isBefore(startDateTime) && !a.getResolvedAt().isAfter(endDateTime)).count();

        long totalExits = Math.max(exitsFromActivities, exitsFromAlerts);
        long totalReturns = Math.max(returnsFromActivities, returnsFromAlerts);

        safetySection.setSafetyZoneExits(totalExits);
        safetySection.setSafetyZoneReturns(totalReturns);

        List<PatientReportDto.SafetyAlertItemDto> recentAlerts = alertsInRange.stream().limit(15).map(a -> {
            PatientReportDto.SafetyAlertItemDto item = new PatientReportDto.SafetyAlertItemDto();
            item.setId(a.getId());
            item.setStatus(a.getStatus() != null ? a.getStatus().name() : "OUTSIDE");
            item.setDistanceMeters(a.getDistanceMeters());
            item.setRadiusMeters(a.getRadiusMeters());
            item.setCreatedAt(a.getCreatedAt());
            item.setResolvedAt(a.getResolvedAt());
            item.setActive(a.isActive());
            return item;
        }).collect(Collectors.toList());

        safetySection.setRecentAlerts(recentAlerts);

        if (!safetySection.isGeofenceConfigured() && alertsInRange.isEmpty()) {
            safetySection.setHasData(false);
        } else {
            safetySection.setHasData(true);
        }
    }

    private String formatActivityType(String type) {
        if (type == null) return "Activity";
        switch (type) {
            case "LOGIN": return "Patient Login";
            case "LOGOUT": return "Patient Logout";
            case "FAMILY_ALBUM_VIEW": return "Family Album View";
            case "FAMILY_PHOTO_ADDED": return "Family Photo Added";
            case "PERSON_ADDED": return "Person Added";
            case "PERSON_APPROVED": return "Person Approved";
            case "PERSON_REJECTED": return "Person Rejected";
            case "FACE_RECOGNIZED": return "Face Recognized";
            case "CONVERSATION_RECORDED": return "Conversation Recorded";
            case "CONVERSATION_PROCESSED": return "Conversation Processed";
            case "MEMORY_GAME_PLAYED": return "Mind Game Played";
            case "MEDICATION_TAKEN": return "Medication Taken";
            case "MEDICATION_SKIPPED": return "Medication Skipped";
            case "MEDICATION_MISSED": return "Medication Missed";
            case "LOCATION_TRACKING_STARTED": return "Tracking Started";
            case "LOCATION_TRACKING_STOPPED": return "Tracking Stopped";
            case "SAFETY_ZONE_ENTERED": return "Safety Zone Entered";
            case "SAFETY_ZONE_EXITED": return "Safety Zone Exited";
            default: return type.replace("_", " ");
        }
    }
}
