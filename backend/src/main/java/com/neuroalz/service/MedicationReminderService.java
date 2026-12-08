package com.neuroalz.service;

import com.neuroalz.dto.MedicationLogResponse;
import com.neuroalz.entity.Medication;
import com.neuroalz.entity.MedicationFrequency;
import com.neuroalz.entity.MedicationLog;
import com.neuroalz.entity.MedicationLogStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.MedicationLogRepository;
import com.neuroalz.repository.MedicationRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.entity.PatientCaregiver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class MedicationReminderService {

    @Autowired
    private MedicationRepository medicationRepository;

    @Autowired
    private MedicationLogRepository medicationLogRepository;

    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private com.neuroalz.service.ActivityLogService activityLogService;
    
    @Autowired
    private com.neuroalz.service.NotificationService notificationService;
    
    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Scheduled(fixedRate = 60000) // Runs every minute
    @Transactional
    public void processReminders() {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        // 1. Mark overdue unresolved reminders as MISSED
        // Window is 2 hours.
        LocalDateTime cutoff = LocalDateTime.now().minusHours(2);
        LocalDate cutoffDate = cutoff.toLocalDate();
        LocalTime cutoffTime = cutoff.toLocalTime();
        
        List<MedicationLog> overdueLogs = medicationLogRepository.findOverdueLogs(MedicationLogStatus.PENDING, cutoff, cutoffDate, cutoffTime);
        
        for (MedicationLog log : overdueLogs) {
            log.setStatus(MedicationLogStatus.MISSED);
            log.setUpdatedAt(LocalDateTime.now());
            medicationLogRepository.save(log);
            
            activityLogService.logActivity(log.getPatient(), com.neuroalz.entity.ActivityType.MEDICATION_MISSED, "Medication missed", "A scheduled medication was not responded to within the allowed time");
            
            // Notify caregivers
            java.util.List<PatientCaregiver> links = patientCaregiverRepository.findByPatient(log.getPatient());
            for (PatientCaregiver link : links) {
                notificationService.createNotification(
                    link.getCaregiver(),
                    com.neuroalz.entity.NotificationType.MEDICATION_MISSED,
                    "Medication missed",
                    "A scheduled medication was not responded to within the allowed time.",
                    "MEDICATION_LOG",
                    log.getId()
                );
            }
        }

        // 2. Generate today's required reminder occurrences
        List<Medication> activeMedications = medicationRepository.findAll().stream()
                .filter(Medication::getActive)
                .collect(Collectors.toList());

        for (Medication med : activeMedications) {
            if (med.getFrequency() == MedicationFrequency.AS_NEEDED) continue;
            if (med.getReminderTime() == null) continue;

            List<LocalTime> scheduledTimes = calculateScheduledTimes(med);
            for (LocalTime time : scheduledTimes) {
                createLogIfMissing(med, today, time);
            }
        }
    }

    private List<LocalTime> calculateScheduledTimes(Medication medication) {
        List<LocalTime> times = new ArrayList<>();
        LocalTime baseTime = medication.getReminderTime();
        
        if (medication.getFrequency() == MedicationFrequency.ONCE_DAILY) {
            times.add(baseTime);
        } else if (medication.getFrequency() == MedicationFrequency.TWICE_DAILY) {
            times.add(baseTime);
            times.add(baseTime.plusHours(12));
        } else if (medication.getFrequency() == MedicationFrequency.THREE_TIMES_DAILY) {
            times.add(baseTime);
            times.add(baseTime.plusHours(8));
            times.add(baseTime.plusHours(16));
        }
        return times;
    }

    private void createLogIfMissing(Medication med, LocalDate date, LocalTime time) {
        boolean exists = medicationLogRepository.findByMedicationAndScheduledDateAndScheduledTime(med, date, time).isPresent();
        if (!exists) {
            MedicationLog log = new MedicationLog();
            log.setMedication(med);
            log.setPatient(med.getPatient());
            log.setMedicationNameSnapshot(med.getName());
            log.setDosageSnapshot(med.getDosage());
            log.setScheduledDate(date);
            log.setScheduledTime(time);
            log.setStatus(MedicationLogStatus.PENDING);
            log.setNextReminderAt(LocalDateTime.of(date, time));
            medicationLogRepository.save(log);
        }
    }

    public List<MedicationLogResponse> getTodayLogsForPatient(Long patientId) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        return medicationLogRepository.findByPatientAndScheduledDateOrderByScheduledTimeAsc(patient, LocalDate.now())
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<MedicationLogResponse> getPatientLogHistory(Long patientId) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        return medicationLogRepository.findByPatientOrderByScheduledDateDescScheduledTimeDesc(patient)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Transactional
    public MedicationLogResponse markTaken(Long logId, Long patientId) {
        return updateLogStatus(logId, patientId, MedicationLogStatus.TAKEN);
    }

    @Transactional
    public MedicationLogResponse markSkipped(Long logId, Long patientId) {
        return updateLogStatus(logId, patientId, MedicationLogStatus.SKIPPED);
    }

    private MedicationLogResponse updateLogStatus(Long logId, Long patientId, MedicationLogStatus newStatus) {
        MedicationLog log = medicationLogRepository.findById(logId)
                .orElseThrow(() -> new IllegalArgumentException("Medication log not found"));

        if (!log.getPatient().getId().equals(patientId)) {
            throw new IllegalArgumentException("Unauthorized to modify this log");
        }

        if (log.getStatus() != MedicationLogStatus.PENDING) {
            throw new IllegalArgumentException("Cannot modify a log that is already " + log.getStatus());
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime scheduledDateTime = LocalDateTime.of(log.getScheduledDate(), log.getScheduledTime());

        if (scheduledDateTime.isAfter(now)) {
            throw new IllegalArgumentException("Cannot respond before scheduled time");
        }

        if (newStatus == MedicationLogStatus.SKIPPED) {
            log.setNextReminderAt(LocalDateTime.now().plusMinutes(20));
            // Keep status as PENDING so it can be re-shown
        } else {
            log.setStatus(newStatus);
        }
        
        log.setRespondedAt(now);
        log = medicationLogRepository.save(log);
        
        if (newStatus == MedicationLogStatus.TAKEN) {
            activityLogService.logActivity(log.getPatient(), com.neuroalz.entity.ActivityType.MEDICATION_TAKEN, "Medication taken", "Patient marked a medication as taken");
            notifyCaregivers(log, com.neuroalz.entity.NotificationType.MEDICATION_TAKEN, "Medication taken", "The patient marked a scheduled medication as taken.");
        } else if (newStatus == MedicationLogStatus.SKIPPED) {
            activityLogService.logActivity(log.getPatient(), com.neuroalz.entity.ActivityType.MEDICATION_SKIPPED, "Medication skipped", "Patient marked a medication as skipped");
            notifyCaregivers(log, com.neuroalz.entity.NotificationType.MEDICATION_SKIPPED, "Medication skipped", "The patient marked a scheduled medication as skipped.");
        }
        
        return mapToResponse(log);
    }
    
    private void notifyCaregivers(MedicationLog log, com.neuroalz.entity.NotificationType type, String title, String message) {
        java.util.List<PatientCaregiver> links = patientCaregiverRepository.findByPatient(log.getPatient());
        for (PatientCaregiver link : links) {
            notificationService.createNotification(
                link.getCaregiver(),
                type,
                title,
                message,
                "MEDICATION_LOG",
                log.getId()
            );
        }
    }

    private MedicationLogResponse mapToResponse(MedicationLog log) {
        MedicationLogResponse resp = new MedicationLogResponse();
        resp.setId(log.getId());
        resp.setScheduledDate(log.getScheduledDate());
        resp.setScheduledTime(log.getScheduledTime());
        resp.setStatus(log.getStatus());
        resp.setRespondedAt(log.getRespondedAt());
        
        LocalDateTime nextReminder = log.getNextReminderAt() != null ? log.getNextReminderAt() : LocalDateTime.of(log.getScheduledDate(), log.getScheduledTime());
        resp.setNextReminderAt(nextReminder);

        if (log.getMedication() != null) {
            resp.setMedicationId(log.getMedication().getId());
            resp.setMedicationName(log.getMedication().getName());
            resp.setDosage(log.getMedication().getDosage());
            resp.setFrequency(log.getMedication().getFrequency());
            resp.setInstructions(log.getMedication().getInstructions());
        } else {
            // Snapshot fallback if medication was deleted
            resp.setMedicationName(log.getMedicationNameSnapshot());
            resp.setDosage(log.getDosageSnapshot());
        }
        return resp;
    }
}
