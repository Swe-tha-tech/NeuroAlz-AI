package com.neuroalz.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PatientReportDto {

    private Long patientId;
    private String patientName;
    private String patientCode;
    private int days;
    private String reportPeriod;
    private LocalDate startDate;
    private LocalDate endDate;
    private String disclaimer = "Informational caregiver monitoring report only. This report does not provide clinical assessment, medical diagnosis, or treatment recommendations.";

    private MedicationAdherenceReportDto medicationAdherence = new MedicationAdherenceReportDto();
    private ActivityReportDto activitySummary = new ActivityReportDto();
    private ConversationReportDto conversationSummary = new ConversationReportDto();
    private SafetyReportDto safetySummary = new SafetyReportDto();

    public PatientReportDto() {
    }

    // Getters and Setters

    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }

    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }

    public String getPatientCode() { return patientCode; }
    public void setPatientCode(String patientCode) { this.patientCode = patientCode; }

    public int getDays() { return days; }
    public void setDays(int days) { this.days = days; }

    public String getReportPeriod() { return reportPeriod; }
    public void setReportPeriod(String reportPeriod) { this.reportPeriod = reportPeriod; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public String getDisclaimer() { return disclaimer; }
    public void setDisclaimer(String disclaimer) { this.disclaimer = disclaimer; }

    public MedicationAdherenceReportDto getMedicationAdherence() { return medicationAdherence; }
    public void setMedicationAdherence(MedicationAdherenceReportDto medicationAdherence) { this.medicationAdherence = medicationAdherence; }

    public ActivityReportDto getActivitySummary() { return activitySummary; }
    public void setActivitySummary(ActivityReportDto activitySummary) { this.activitySummary = activitySummary; }

    public ConversationReportDto getConversationSummary() { return conversationSummary; }
    public void setConversationSummary(ConversationReportDto conversationSummary) { this.conversationSummary = conversationSummary; }

    public SafetyReportDto getSafetySummary() { return safetySummary; }
    public void setSafetySummary(SafetyReportDto safetySummary) { this.safetySummary = safetySummary; }

    // Nested DTO classes

    public static class MedicationAdherenceReportDto {
        private long totalScheduled;
        private long takenCount;
        private long skippedCount;
        private long missedCount;
        private long pendingCount;
        private Double adherencePercentage;
        private boolean hasData;
        private String statusNote;
        private List<MedicationLogItemDto> recentLogs = new ArrayList<>();

        public long getTotalScheduled() { return totalScheduled; }
        public void setTotalScheduled(long totalScheduled) { this.totalScheduled = totalScheduled; }

        public long getTakenCount() { return takenCount; }
        public void setTakenCount(long takenCount) { this.takenCount = takenCount; }

        public long getSkippedCount() { return skippedCount; }
        public void setSkippedCount(long skippedCount) { this.skippedCount = skippedCount; }

        public long getMissedCount() { return missedCount; }
        public void setMissedCount(long missedCount) { this.missedCount = missedCount; }

        public long getPendingCount() { return pendingCount; }
        public void setPendingCount(long pendingCount) { this.pendingCount = pendingCount; }

        public Double getAdherencePercentage() { return adherencePercentage; }
        public void setAdherencePercentage(Double adherencePercentage) { this.adherencePercentage = adherencePercentage; }

        public boolean isHasData() { return hasData; }
        public void setHasData(boolean hasData) { this.hasData = hasData; }

        public String getStatusNote() { return statusNote; }
        public void setStatusNote(String statusNote) { this.statusNote = statusNote; }

        public List<MedicationLogItemDto> getRecentLogs() { return recentLogs; }
        public void setRecentLogs(List<MedicationLogItemDto> recentLogs) { this.recentLogs = recentLogs; }
    }

    public static class MedicationLogItemDto {
        private Long id;
        private String medicationName;
        private String dosage;
        private LocalDate scheduledDate;
        private LocalTime scheduledTime;
        private String status;
        private LocalDateTime respondedAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public String getMedicationName() { return medicationName; }
        public void setMedicationName(String medicationName) { this.medicationName = medicationName; }

        public String getDosage() { return dosage; }
        public void setDosage(String dosage) { this.dosage = dosage; }

        public LocalDate getScheduledDate() { return scheduledDate; }
        public void setScheduledDate(LocalDate scheduledDate) { this.scheduledDate = scheduledDate; }

        public LocalTime getScheduledTime() { return scheduledTime; }
        public void setScheduledTime(LocalTime scheduledTime) { this.scheduledTime = scheduledTime; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public LocalDateTime getRespondedAt() { return respondedAt; }
        public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
    }

    public static class ActivityReportDto {
        private long totalCount;
        private Map<String, Long> countsByType = new HashMap<>();
        private List<ActivityItemDto> recentActivities = new ArrayList<>();
        private boolean hasData;

        public long getTotalCount() { return totalCount; }
        public void setTotalCount(long totalCount) { this.totalCount = totalCount; }

        public Map<String, Long> getCountsByType() { return countsByType; }
        public void setCountsByType(Map<String, Long> countsByType) { this.countsByType = countsByType; }

        public List<ActivityItemDto> getRecentActivities() { return recentActivities; }
        public void setRecentActivities(List<ActivityItemDto> recentActivities) { this.recentActivities = recentActivities; }

        public boolean isHasData() { return hasData; }
        public void setHasData(boolean hasData) { this.hasData = hasData; }
    }

    public static class ActivityItemDto {
        private Long id;
        private String activityType;
        private String typeDisplay;
        private String title;
        private String description;
        private LocalDateTime createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public String getActivityType() { return activityType; }
        public void setActivityType(String activityType) { this.activityType = activityType; }

        public String getTypeDisplay() { return typeDisplay; }
        public void setTypeDisplay(String typeDisplay) { this.typeDisplay = typeDisplay; }

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }

        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }

    public static class ConversationReportDto {
        private long totalConversations;
        private List<String> recentConversationDates = new ArrayList<>();
        private List<MainSummaryItemDto> mainSummaries = new ArrayList<>();
        private List<ConversationItemDto> recentConversations = new ArrayList<>();
        private boolean hasData;
        private String disclaimer = "Summaries are derived solely from conversation memory transcriptions. They do not constitute clinical assessment or medical diagnosis.";

        public long getTotalConversations() { return totalConversations; }
        public void setTotalConversations(long totalConversations) { this.totalConversations = totalConversations; }

        public List<String> getRecentConversationDates() { return recentConversationDates; }
        public void setRecentConversationDates(List<String> recentConversationDates) { this.recentConversationDates = recentConversationDates; }

        public List<MainSummaryItemDto> getMainSummaries() { return mainSummaries; }
        public void setMainSummaries(List<MainSummaryItemDto> mainSummaries) { this.mainSummaries = mainSummaries; }

        public List<ConversationItemDto> getRecentConversations() { return recentConversations; }
        public void setRecentConversations(List<ConversationItemDto> recentConversations) { this.recentConversations = recentConversations; }

        public boolean isHasData() { return hasData; }
        public void setHasData(boolean hasData) { this.hasData = hasData; }

        public String getDisclaimer() { return disclaimer; }
        public void setDisclaimer(String disclaimer) { this.disclaimer = disclaimer; }
    }

    public static class MainSummaryItemDto {
        private Long personId;
        private String personName;
        private String relationship;
        private String summary;

        public Long getPersonId() { return personId; }
        public void setPersonId(Long personId) { this.personId = personId; }

        public String getPersonName() { return personName; }
        public void setPersonName(String personName) { this.personName = personName; }

        public String getRelationship() { return relationship; }
        public void setRelationship(String relationship) { this.relationship = relationship; }

        public String getSummary() { return summary; }
        public void setSummary(String summary) { this.summary = summary; }
    }

    public static class ConversationItemDto {
        private Long id;
        private String personName;
        private LocalDateTime createdAt;
        private String summary;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public String getPersonName() { return personName; }
        public void setPersonName(String personName) { this.personName = personName; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

        public String getSummary() { return summary; }
        public void setSummary(String summary) { this.summary = summary; }
    }

    public static class SafetyReportDto {
        private boolean geofenceConfigured;
        private Double geofenceRadius;
        private long safetyZoneExits;
        private long safetyZoneReturns;
        private boolean hasActiveAlert;
        private String activeAlertMessage;
        private List<SafetyAlertItemDto> recentAlerts = new ArrayList<>();
        private boolean hasData;

        public boolean isGeofenceConfigured() { return geofenceConfigured; }
        public void setGeofenceConfigured(boolean geofenceConfigured) { this.geofenceConfigured = geofenceConfigured; }

        public Double getGeofenceRadius() { return geofenceRadius; }
        public void setGeofenceRadius(Double geofenceRadius) { this.geofenceRadius = geofenceRadius; }

        public long getSafetyZoneExits() { return safetyZoneExits; }
        public void setSafetyZoneExits(long safetyZoneExits) { this.safetyZoneExits = safetyZoneExits; }

        public long getSafetyZoneReturns() { return safetyZoneReturns; }
        public void setSafetyZoneReturns(long safetyZoneReturns) { this.safetyZoneReturns = safetyZoneReturns; }

        public boolean isHasActiveAlert() { return hasActiveAlert; }
        public void setHasActiveAlert(boolean hasActiveAlert) { this.hasActiveAlert = hasActiveAlert; }

        public String getActiveAlertMessage() { return activeAlertMessage; }
        public void setActiveAlertMessage(String activeAlertMessage) { this.activeAlertMessage = activeAlertMessage; }

        public List<SafetyAlertItemDto> getRecentAlerts() { return recentAlerts; }
        public void setRecentAlerts(List<SafetyAlertItemDto> recentAlerts) { this.recentAlerts = recentAlerts; }

        public boolean isHasData() { return hasData; }
        public void setHasData(boolean hasData) { this.hasData = hasData; }
    }

    public static class SafetyAlertItemDto {
        private Long id;
        private String status;
        private Double distanceMeters;
        private Double radiusMeters;
        private LocalDateTime createdAt;
        private LocalDateTime resolvedAt;
        private boolean active;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public Double getDistanceMeters() { return distanceMeters; }
        public void setDistanceMeters(Double distanceMeters) { this.distanceMeters = distanceMeters; }

        public Double getRadiusMeters() { return radiusMeters; }
        public void setRadiusMeters(Double radiusMeters) { this.radiusMeters = radiusMeters; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

        public LocalDateTime getResolvedAt() { return resolvedAt; }
        public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }

        public boolean isActive() { return active; }
        public void setActive(boolean active) { this.active = active; }
    }
}
