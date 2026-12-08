package com.neuroalz.controller;

import com.neuroalz.entity.Notification;
import com.neuroalz.entity.NotificationType;
import com.neuroalz.entity.User;
import com.neuroalz.repository.NotificationRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class CaregiverNotificationNavigationTest {

    @Autowired
    private DashboardController dashboardController;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    private User caregiverA;
    private User caregiverB;
    private User patientUser;

    @BeforeEach
    public void setup() {
        notificationRepository.deleteAll();
        patientCaregiverRepository.deleteAll();

        // Caregiver A
        caregiverA = new User();
        caregiverA.setEmail("caregiver_notif_a_" + System.currentTimeMillis() + "@test.com");
        caregiverA.setPassword("SecretPass123!");
        caregiverA.setFullName("Caregiver Alice");
        caregiverA.setRole("CAREGIVER");
        caregiverA = userRepository.save(caregiverA);

        // Caregiver B (for data isolation testing)
        caregiverB = new User();
        caregiverB.setEmail("caregiver_notif_b_" + System.currentTimeMillis() + "@test.com");
        caregiverB.setPassword("SecretPass123!");
        caregiverB.setFullName("Caregiver Bob");
        caregiverB.setRole("CAREGIVER");
        caregiverB = userRepository.save(caregiverB);

        // Patient User
        patientUser = new User();
        patientUser.setEmail("patient_notif_" + System.currentTimeMillis() + "@test.com");
        patientUser.setPassword("SecretPass123!");
        patientUser.setFullName("Patient Charlie");
        patientUser.setRole("PATIENT");
        patientUser.setPatientCode("PAT_NOTIF_" + (System.currentTimeMillis() % 10000));
        patientUser = userRepository.save(patientUser);
    }

    @Test
    @DisplayName("Unauthenticated request with missing session redirects to /login")
    void testCaregiverNotificationsUnauthenticatedMissingSessionRedirectsToLogin() {
        Model model = new ConcurrentModel();
        String view = dashboardController.caregiverNotifications(null, model);
        assertEquals("redirect:/login", view);
    }

    @Test
    @DisplayName("Unauthenticated request with empty session redirects to /login")
    void testCaregiverNotificationsUnauthenticatedEmptySessionRedirectsToLogin() {
        MockHttpSession emptySession = new MockHttpSession();
        Model model = new ConcurrentModel();
        String view = dashboardController.caregiverNotifications(emptySession, model);
        assertEquals("redirect:/login", view);
    }

    @Test
    @DisplayName("Patient role attempting to access caregiver notifications returns 403 Forbidden")
    void testCaregiverNotificationsPatientRoleForbidden() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patientUser.getId());
        session.setAttribute("role", "PATIENT");
        Model model = new ConcurrentModel();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                dashboardController.caregiverNotifications(session, model)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Access denied"));
    }

    @Test
    @DisplayName("Authenticated caregiver loads notifications page with unread badge count")
    void testCaregiverNotificationsLoadsPageWithUnreadCount() {
        // Create 2 notifications for Caregiver A (1 unread, 1 read)
        notificationService.createNotification(caregiverA, NotificationType.SAFETY_ALERT, "Safety Alert", "Patient outside safe zone");
        notificationService.createNotification(caregiverA, NotificationType.MEDICATION_MISSED, "Medication Alert", "Patient missed dose");
        
        // Mark one as read
        var notifs = notificationRepository.findByRecipientAndReadFalseOrderByCreatedAtDesc(caregiverA);
        if (!notifs.isEmpty()) {
            Notification first = notifs.get(0);
            notificationService.markAsRead(first.getId(), caregiverA.getId());
        }

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", caregiverA.getId());
        session.setAttribute("role", "CAREGIVER");
        session.setAttribute("fullName", caregiverA.getFullName());
        Model model = new ConcurrentModel();

        String view = dashboardController.caregiverNotifications(session, model);

        assertEquals("caregiver/notifications", view);
        assertEquals("Caregiver Alice", model.getAttribute("fullName"));
        assertEquals(1L, model.getAttribute("unreadNotificationCount"));
    }

    @Test
    @DisplayName("Notification data isolation: Each caregiver only sees their own unread count and notifications")
    void testNotificationDataIsolationBetweenCaregivers() {
        // Caregiver A gets 3 unread notifications
        notificationService.createNotification(caregiverA, NotificationType.SAFETY_ALERT, "Alert A1", "Msg A1");
        notificationService.createNotification(caregiverA, NotificationType.MEDICATION_MISSED, "Alert A2", "Msg A2");
        notificationService.createNotification(caregiverA, NotificationType.PERSON_ADDED, "Alert A3", "Msg A3");

        // Caregiver B gets 1 unread notification
        notificationService.createNotification(caregiverB, NotificationType.SAFETY_ALERT, "Alert B1", "Msg B1");

        // Test Caregiver A
        MockHttpSession sessionA = new MockHttpSession();
        sessionA.setAttribute("userId", caregiverA.getId());
        sessionA.setAttribute("role", "CAREGIVER");
        Model modelA = new ConcurrentModel();

        dashboardController.caregiverNotifications(sessionA, modelA);
        assertEquals(3L, modelA.getAttribute("unreadNotificationCount"));

        // Test Caregiver B
        MockHttpSession sessionB = new MockHttpSession();
        sessionB.setAttribute("userId", caregiverB.getId());
        sessionB.setAttribute("role", "CAREGIVER");
        Model modelB = new ConcurrentModel();

        dashboardController.caregiverNotifications(sessionB, modelB);
        assertEquals(1L, modelB.getAttribute("unreadNotificationCount"));

        // Verify list contents isolation
        var listA = notificationService.getUserNotifications(caregiverA, 50);
        assertEquals(3, listA.size());
        assertTrue(listA.stream().allMatch(n -> n.getTitle().startsWith("Alert A")));

        var listB = notificationService.getUserNotifications(caregiverB, 50);
        assertEquals(1, listB.size());
        assertTrue(listB.stream().allMatch(n -> n.getTitle().startsWith("Alert B")));
    }

    @Test
    @DisplayName("Caregiver dashboard model contains unreadNotificationCount for sidebar badge")
    void testCaregiverDashboardContainsUnreadNotificationCount() {
        notificationService.createNotification(caregiverA, NotificationType.SAFETY_ALERT, "Alert", "Patient out of safe zone");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", caregiverA.getId());
        session.setAttribute("role", "CAREGIVER");
        session.setAttribute("fullName", caregiverA.getFullName());
        Model model = new ConcurrentModel();

        String view = dashboardController.caregiverDashboard(session, model);

        assertEquals("caregiver/dashboard", view);
        assertEquals(1L, model.getAttribute("unreadNotificationCount"));
    }

    @Test
    @DisplayName("Marking notification as read decrements the unread count")
    void testMarkAsReadDecrementsUnreadCount() {
        notificationService.createNotification(caregiverA, NotificationType.SAFETY_ALERT, "Alert", "Safe zone breached");
        assertEquals(1L, notificationService.getUnreadCount(caregiverA));

        var unread = notificationRepository.findByRecipientAndReadFalseOrderByCreatedAtDesc(caregiverA);
        assertFalse(unread.isEmpty());

        notificationService.markAsRead(unread.get(0).getId(), caregiverA.getId());
        assertEquals(0L, notificationService.getUnreadCount(caregiverA));
    }
}
