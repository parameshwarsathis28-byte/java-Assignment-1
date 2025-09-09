package javaprg;

 import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Single-file Telemedicine console app with nested classes.
 * Demonstrates: Inheritance, Overloading, Overriding, Polymorphism, Encapsulation.
 */
public class TeleMedAppMain {

    // ===== Enums =====
    enum Role { DOCTOR, PATIENT }
    enum ConsultStatus { SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED }

    // ===== Base User =====
    static abstract class User {
        protected final int id;
        protected String name;
        protected String email;
        protected Role role;
        protected static final AtomicInteger ID_SEQ = new AtomicInteger(1000);

        // Additional vars to satisfy "≥4 variables"
        protected LocalDateTime createdAt = LocalDateTime.now();

        public User(String name, String email, Role role) {
            this.id = ID_SEQ.getAndIncrement();
            this.name = name;
            this.email = email;
            this.role = role;
        }

        public int getId() { return id; }
        public String getName() { return name; }
        public String getEmail() { return email; }
        public Role getRole() { return role; }
        public void setName(String name) { this.name = name; }
        public void setEmail(String email) { this.email = email; }

        public abstract void displayProfile(); // Overridden in subclasses

        // Polymorphic hook
        public void notifyUser(String message) {
            System.out.printf("[Notify %s #%d] %s%n", role, id, message);
        }
    }

    // ===== Patient =====
    static class Patient extends User {
        private String phone;
        private String bloodGroup;
        private final List<Prescription> prescriptionHistory = new ArrayList<>();
        private final List<Consultation> consultations = new ArrayList<>();

        public Patient(String name, String email, String phone, String bloodGroup) {
            super(name, email, Role.PATIENT);
            this.phone = phone;
            this.bloodGroup = bloodGroup;
        }

        @Override
        public void displayProfile() { // Overriding
            System.out.printf("Patient #%d: %s | %s | Phone: %s | Blood: %s%n",
                    id, name, email, phone, bloodGroup);
        }

        public void addPrescriptionToHistory(Prescription p) { prescriptionHistory.add(p); }
        public void addConsultation(Consultation c) { consultations.add(c); }

        public List<Prescription> getPrescriptionHistory() { return Collections.unmodifiableList(prescriptionHistory); }
        public List<Consultation> getConsultations() { return Collections.unmodifiableList(consultations); }
    }

    // ===== Doctor =====
    static class Doctor extends User {
        private String specialization;
        private String licenseNo;
        // Available slots (encapsulation of schedule)
        private final Set<LocalDateTime> availableSlots = new TreeSet<>();
        // Booked consults keyed by slot
        private final Map<LocalDateTime, Consultation> schedule = new TreeMap<>();
        // extra variable to meet "≥4"
        private double rating = 4.8;

        public Doctor(String name, String email, String specialization, String licenseNo) {
            super(name, email, Role.DOCTOR);
            this.specialization = specialization;
            this.licenseNo = licenseNo;
        }

        @Override
        public void displayProfile() { // Overriding
            System.out.printf("Dr. #%d: %s | %s | %s | Lic: %s | ★%.1f%n",
                    id, name, email, specialization, licenseNo, rating);
        }

        // Populate slots utility
        public void addSlot(LocalDateTime dt) { availableSlots.add(dt.withSecond(0).withNano(0)); }

        public Set<LocalDateTime> getAvailableSlots() { return Collections.unmodifiableSet(availableSlots); }
        public Map<LocalDateTime, Consultation> getSchedule() { return Collections.unmodifiableMap(schedule); }

        // Overloaded bookSlot() #1: exact date-time
        public Consultation bookSlot(Patient patient, LocalDateTime dateTime, String notes) {
            LocalDateTime key = dateTime.withSecond(0).withNano(0);
            if (!availableSlots.contains(key))
                throw new IllegalStateException("Requested slot is not available.");
            if (schedule.containsKey(key))
                throw new IllegalStateException("Slot already booked.");
            Consultation c = new Consultation(this, patient, key, notes);
            schedule.put(key, c);
            availableSlots.remove(key);
            patient.addConsultation(c);
            notifyUser("New consultation booked for " + key + " with " + patient.name);
            patient.notifyUser("Consultation booked with Dr. " + name + " at " + key);
            return c;
        }

        // Overloaded bookSlot() #2: preferred day + time (books next occurrence)
        public Consultation bookSlot(Patient patient, DayOfWeek day, LocalTime time, String notes) {
            LocalDate today = LocalDate.now();
            for (int i = 0; i < 60; i++) { // search next ~2 months
                LocalDate target = today.plusDays(i);
                if (target.getDayOfWeek() == day) {
                    LocalDateTime proposed = LocalDateTime.of(target, time).withSecond(0).withNano(0);
                    if (availableSlots.contains(proposed) && !schedule.containsKey(proposed)) {
                        return bookSlot(patient, proposed, notes); // delegate to exact-time overload
                    }
                }
            }
            throw new IllegalStateException("No matching preferred-day slot found in the next 60 days.");
        }
    }

    // ===== Consultation =====
    static class Consultation {
        private static final AtomicInteger SEQ = new AtomicInteger(5000);
        private final int consultId;
        private final Doctor doctor;
        private final Patient patient;
        private final LocalDateTime dateTime;
        private String notes;
        private ConsultStatus status = ConsultStatus.SCHEDULED;
        // Encapsulation: restrict transitions via methods
        private final List<String> diagnoses = new ArrayList<>();
        private Prescription prescription; // issued once completed
        private Integer followUpConsultId; // track scheduled follow-up

        public Consultation(Doctor doctor, Patient patient, LocalDateTime dateTime, String notes) {
            this.consultId = SEQ.getAndIncrement();
            this.doctor = doctor;
            this.patient = patient;
            this.dateTime = dateTime;
            this.notes = notes;
        }

        public int getConsultId() { return consultId; }
        public Doctor getDoctor() { return doctor; }
        public Patient getPatient() { return patient; }
        public LocalDateTime getDateTime() { return dateTime; }
        public ConsultStatus getStatus() { return status; }
        public List<String> getDiagnoses() { return Collections.unmodifiableList(diagnoses); }
        public Prescription getPrescription() { return prescription; }
        public Integer getFollowUpConsultId() { return followUpConsultId; }

        public void startConsult() {
            if (status != ConsultStatus.SCHEDULED)
                throw new IllegalStateException("Consult can start only from SCHEDULED.");
            status = ConsultStatus.IN_PROGRESS;
            doctor.notifyUser("Consultation " + consultId + " started.");
            patient.notifyUser("Your consultation " + consultId + " is in progress.");
        }

        public void addDiagnosis(String line) {
            if (status != ConsultStatus.IN_PROGRESS)
                throw new IllegalStateException("Add diagnosis only when IN_PROGRESS.");
            diagnoses.add(line);
        }

        public void completeConsult() {
            if (status != ConsultStatus.IN_PROGRESS)
                throw new IllegalStateException("Can complete only when IN_PROGRESS.");
            status = ConsultStatus.COMPLETED;
        }

        public void cancelConsult(String reason) {
            if (status == ConsultStatus.COMPLETED)
                throw new IllegalStateException("Cannot cancel completed consult.");
            status = ConsultStatus.CANCELLED;
            notes = (notes == null ? "" : notes + " | ") + "Cancelled: " + reason;
        }

        public Prescription issuePrescription(int validityDays) {
            if (status != ConsultStatus.COMPLETED)
                throw new IllegalStateException("Issue prescription only after COMPLETED.");
            if (prescription != null)
                throw new IllegalStateException("Prescription already issued.");
            prescription = new Prescription(this, validityDays);
            patient.addPrescriptionToHistory(prescription);
            doctor.notifyUser("Issued Rx #" + prescription.getRxId() + " for consult " + consultId);
            patient.notifyUser("New e-prescription issued: Rx #" + prescription.getRxId());
            return prescription;
        }

        public Consultation scheduleFollowUp(LocalDateTime followUpTime) {
            if (status != ConsultStatus.COMPLETED)
                throw new IllegalStateException("Follow-up after completion only.");
            // Doctor must have the slot available
            Consultation fu = doctor.bookSlot(patient, followUpTime, "Follow-up for consult #" + consultId);
            followUpConsultId = fu.getConsultId();
            return fu;
        }

        @Override
        public String toString() {
            return String.format("Consult #%d | %s with Dr.%s for %s | %s | Status: %s",
                    consultId, dateTime, doctor.name, patient.name, notes, status);
        }
    }

    // ===== Prescription =====
    static class Prescription {
        private static final AtomicInteger SEQ = new AtomicInteger(9000);
        private final int rxId;
        private final Consultation consultation;
        private final Map<String, String> medicines = new LinkedHashMap<>(); // name -> dosage
        private final LocalDate issuedOn = LocalDate.now();
        private final LocalDate validUntil;
        private boolean locked = false; // Encapsulation: prevent edits after lock

        public Prescription(Consultation consultation, int validityDays) {
            this.rxId = SEQ.getAndIncrement();
            this.consultation = consultation;
            this.validUntil = issuedOn.plusDays(validityDays);
        }

        public int getRxId() { return rxId; }
        public LocalDate getIssuedOn() { return issuedOn; }
        public LocalDate getValidUntil() { return validUntil; }
        public Map<String, String> getMedicines() { return Collections.unmodifiableMap(medicines); }
        public boolean isLocked() { return locked; }

        private void ensureEditable() {
            if (locked) throw new IllegalStateException("Prescription is locked.");
            if (LocalDate.now().isAfter(validUntil))
                throw new IllegalStateException("Validity expired; cannot edit.");
        }

        public void addMedicine(String name, String dosage) {
            ensureEditable();
            medicines.put(name, dosage);
        }

        public void updateDosage(String name, String newDosage) {
            ensureEditable();
            if (!medicines.containsKey(name)) throw new NoSuchElementException("Medicine not present.");
            medicines.put(name, newDosage);
        }

        public void removeMedicine(String name) {
            ensureEditable();
            medicines.remove(name);
        }

        public void lock() { locked = true; }

        @Override
        public String toString() {
            return "Rx #" + rxId + " | Issued: " + issuedOn + " | Valid until: " + validUntil +
                    " | Medicines: " + medicines + (locked ? " | [LOCKED]" : "");
        }
    }

    // ===== Simple Registry / Service Layer =====
    static class TeleMedService {
        private final Map<Integer, Doctor> doctors = new HashMap<>();
        private final Map<Integer, Patient> patients = new HashMap<>();
        private final Map<Integer, Consultation> consultations = new HashMap<>();

        public Doctor registerDoctor(String name, String email, String specialization, String license) {
            Doctor d = new Doctor(name, email, specialization, license);
            doctors.put(d.getId(), d);
            return d;
        }

        public Patient registerPatient(String name, String email, String phone, String bloodGroup) {
            Patient p = new Patient(name, email, phone, bloodGroup);
            patients.put(p.getId(), p);
            return p;
        }

        public void addConsultation(Consultation c) { consultations.put(c.getConsultId(), c); }

        public Collection<User> allUsersPolymorphic() {
            List<User> list = new ArrayList<>();
            list.addAll(doctors.values());
            list.addAll(patients.values());
            return list;
        }

        public void printDoctorSchedule(Doctor d) {
            System.out.println("\n-- Schedule for Dr. " + d.getName() + " --");
            if (d.getSchedule().isEmpty()) {
                System.out.println("No booked consultations.");
            } else {
                d.getSchedule().values().forEach(c -> System.out.println("  " + c));
            }
        }

        public void printPatientRxHistory(Patient p) {
            System.out.println("\n-- Prescription History for " + p.getName() + " --");
            if (p.getPrescriptionHistory().isEmpty()) {
                System.out.println("No prescriptions found.");
            } else {
                for (Prescription rx : p.getPrescriptionHistory()) {
                    System.out.println("  " + rx);
                }
            }
        }
    }

    // ===== Demo Main =====
    public static void main(String[] args) {
        TeleMedService svc = new TeleMedService();

        // Register doctors and patients
        Doctor d1 = svc.registerDoctor("Asha Nair", "asha@clinic.com", "Dermatology", "DL-12345");
        Doctor d2 = svc.registerDoctor("Ravi Kumar", "ravi@health.org", "Cardiology", "DL-77777");

        Patient p1 = svc.registerPatient("Meera Shenoy", "meera@gmail.com", "90000-11111", "O+");
        Patient p2 = svc.registerPatient("Arjun Patel", "arjun@yahoo.com", "90000-22222", "B+");

        // Seed some slots (next few days at 10:00 & 15:00)
        for (int i = 0; i < 7; i++) {
            LocalDate day = LocalDate.now().plusDays(i);
            d1.addSlot(LocalDateTime.of(day, LocalTime.of(10, 0)));
            d1.addSlot(LocalDateTime.of(day, LocalTime.of(15, 0)));
            d2.addSlot(LocalDateTime.of(day, LocalTime.of(11, 0)));
            d2.addSlot(LocalDateTime.of(day, LocalTime.of(16, 0)));
        }

        // Polymorphism: print profiles from a User collection
        System.out.println("== Registered Users ==");
        for (User u : svc.allUsersPolymorphic()) {
            u.displayProfile(); // role-specific behavior
        }

        System.out.println("\n== Booking Consultations ==");
        // Overloading demo #1: exact datetime
        LocalDateTime exact = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0);
        Consultation c1 = d1.bookSlot(p1, exact, "Skin rash for 1 week");
        svc.addConsultation(c1);

        // Overloading demo #2: preferred day+time
        Consultation c2 = d2.bookSlot(p2, DayOfWeek.FRIDAY, LocalTime.of(16, 0), "Chest discomfort on exertion");
        svc.addConsultation(c2);

        // Print schedules
        svc.printDoctorSchedule(d1);
        svc.printDoctorSchedule(d2);

        // Conduct first consult: start -> add diagnoses -> complete -> issue Rx
        System.out.println("\n== Conduct Consultation #" + c1.getConsultId() + " ==");
        c1.startConsult();
        c1.addDiagnosis("Atopic dermatitis suspected");
        c1.addDiagnosis("Advise moisturizers and trigger avoidance");
        c1.completeConsult();
        Prescription rx1 = c1.issuePrescription(14);
        rx1.addMedicine("Cetirizine 10mg", "1-0-0 for 5 days after dinner");
        rx1.addMedicine("Hydrocortisone 1% cream", "Apply thin layer BID for 7 days");
        // lock Rx after finalizing
        rx1.lock();

        // Schedule follow-up
        LocalDateTime fuTime = LocalDateTime.now().plusDays(7).withHour(15).withMinute(0).withSecond(0).withNano(0);
        // Ensure follow-up slot exists for d1
        d1.addSlot(fuTime);
        Consultation followUp = c1.scheduleFollowUp(fuTime);
        svc.addConsultation(followUp);

        // Try second consult basic flow
        System.out.println("\n== Conduct Consultation #" + c2.getConsultId() + " ==");
        c2.startConsult();
        c2.addDiagnosis("Likely stable angina; advise TMT and lipid profile");
        c2.completeConsult();
        Prescription rx2 = c2.issuePrescription(30);
        rx2.addMedicine("Aspirin 75mg", "1-0-0 after breakfast");
        rx2.addMedicine("Atorvastatin 10mg", "0-0-1 at bedtime");

        // Output summaries
        svc.printDoctorSchedule(d1);
        svc.printDoctorSchedule(d2);
        svc.printPatientRxHistory(p1);
        svc.printPatientRxHistory(p2);

        // Encapsulation check (uncomment to see guards in action)
        // rx1.addMedicine("NewDrug", "1-1-1"); // would throw: locked
        // c1.addDiagnosis("extra");             // would throw: not IN_PROGRESS
    }
}
