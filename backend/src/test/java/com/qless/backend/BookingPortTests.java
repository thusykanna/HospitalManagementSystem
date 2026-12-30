package com.qless.backend;

import com.qless.backend.booking.api.AdmissionActor;
import com.qless.backend.booking.api.AppointmentCheckInPort;
import com.qless.backend.booking.api.WalkInAdmissionPort;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

class BookingPortTests {
    @Test
    void bothOperationsRequireTheCallersTransaction() throws Exception {
        var checkIn = AppointmentCheckInPort.class.getMethod("checkIn", AppointmentCheckInPort.Command.class);
        var admit = WalkInAdmissionPort.class.getMethod("admit", WalkInAdmissionPort.Command.class);
        assertEquals(Propagation.MANDATORY, checkIn.getAnnotation(Transactional.class).propagation());
        assertEquals(Propagation.MANDATORY, admit.getAnnotation(Transactional.class).propagation());
    }

    @Test
    void queueConsumerCanIdentifySourcesAndReplaysWithoutPatientDetails() {
        var actor = new AdmissionActor(UUID.randomUUID());
        UUID hospital = UUID.randomUUID(), session = UUID.randomUUID(), doctor = UUID.randomUUID();
        var command = new AppointmentCheckInPort.Command(actor, hospital, session, "private-code", "key");
        assertFalse(command.toString().contains("private-code"));
        AppointmentCheckInPort checkIns = c -> new AppointmentCheckInPort.CheckInResult(
                UUID.randomUUID(), c.hospitalId(), doctor, c.sessionId(), 12, Instant.EPOCH, true);
        var arrival = checkIns.checkIn(command);
        assertEquals("ONLINE", arrival.source());
        assertTrue(arrival.alreadyCheckedIn());
        assertEquals(12, arrival.appointmentNumber());
        WalkInAdmissionPort admissions = c -> new WalkInAdmissionPort.WalkInAdmissionResult(
                UUID.randomUUID(), c.hospitalId(), doctor, c.sessionId(), Instant.EPOCH, false);
        var walkIn = admissions.admit(new WalkInAdmissionPort.Command(actor, hospital, session, "key"));
        assertEquals("WALK_IN", walkIn.source());
        assertFalse(walkIn.alreadyAdmitted());
    }
}
