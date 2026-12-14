import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Scanner;

public class C$ {

    // -------------------- MEMBERSHIP PLANS --------------------
    static abstract class MembershipPlan {
        private final String name;
        private final double price;
        private final int durationDays;

        MembershipPlan(String name, double price, int durationDays) {
            this.name = name;
            this.price = price;
            this.durationDays = durationDays;
        }

        public String getName() { return name; }
        public double getPrice() { return price; }
        public int getDurationDays() { return durationDays; }

        public abstract boolean allBranchAccess();
        public abstract int classLimit(); // -1 = unlimited
        public abstract boolean personalTrainerIncluded();
    }

    static class BasicPlan extends MembershipPlan {
        BasicPlan() { super("Basic", 999, 30); }
        public boolean allBranchAccess() { return false; }
        public int classLimit() { return 2; }
        public boolean personalTrainerIncluded() { return false; }
    }

    static class PremiumPlan extends MembershipPlan {
        PremiumPlan() { super("Premium", 1999, 30); }
        public boolean allBranchAccess() { return true; }
        public int classLimit() { return 8; }
        public boolean personalTrainerIncluded() { return false; }
    }

    static class ElitePlan extends MembershipPlan {
        ElitePlan() { super("Elite", 2999, 30); }
        public boolean allBranchAccess() { return true; }
        public int classLimit() { return -1; }
        public boolean personalTrainerIncluded() { return true; }
    }

    static MembershipPlan createPlan(int choice) {
        switch (choice) {
            case 1: return new BasicPlan();
            case 2: return new PremiumPlan();
            case 3: return new ElitePlan();
            default: return null;
        }
    }

    // -------------------- BRANCH --------------------
    static class Branch {
        private final int id;
        private final String name;
        private final String city;

        Branch(int id, String name, String city) {
            this.id = id;
            this.name = name;
            this.city = city;
        }

        public int getId() { return id; }
        public String getName() { return name; }

        public String toString() {
            return id + ". " + name + " - " + city;
        }
    }

    // -------------------- MEMBERSHIP STATE PATTERN --------------------
    interface MembershipState {
        String getName();
        boolean canAccess();
        void freeze(Member member);
        void unfreeze(Member member);
    }

    static class ActiveState implements MembershipState {
        public String getName() { return "ACTIVE"; }
        public boolean canAccess() { return true; }

        public void freeze(Member member) {
            member.startFreeze();
            member.setState(new FrozenState());
            System.out.println("Membership frozen.");
        }

        public void unfreeze(Member member) {
            System.out.println("Membership is already active.");
        }
    }

    static class FrozenState implements MembershipState {
        public String getName() { return "FROZEN"; }
        public boolean canAccess() { return false; }

        public void freeze(Member member) {
            System.out.println("Membership is already frozen.");
        }

        public void unfreeze(Member member) {
            member.endFreeze();
            member.setState(new ActiveState());
            System.out.println("Membership reactivated.");
        }
    }

    static class ExpiredState implements MembershipState {
        public String getName() { return "EXPIRED"; }
        public boolean canAccess() { return false; }

        public void freeze(Member member) {
            System.out.println("Expired membership cannot be frozen.");
        }

        public void unfreeze(Member member) {
            System.out.println("Please renew the membership first.");
        }
    }

    // -------------------- MEMBER --------------------
    static class Member {
        private final int id;
        private final String name;
        private final Branch homeBranch;
        private MembershipPlan plan;
        private LocalDate expiryDate;
        private MembershipState state;
        private LocalDate freezeDate;
        private int classBookings;

        Member(int id, String name, Branch homeBranch, MembershipPlan plan) {
            this.id = id;
            this.name = name;
            this.homeBranch = homeBranch;
            this.plan = plan;
            this.expiryDate = LocalDate.now().plusDays(plan.getDurationDays());
            this.state = new ActiveState();
            this.classBookings = 0;
        }

        public int getId() { return id; }
        public String getName() { return name; }
        public Branch getHomeBranch() { return homeBranch; }
        public MembershipPlan getPlan() { return plan; }
        public LocalDate getExpiryDate() { return expiryDate; }
        public String getStateName() { refreshExpiry(); return state.getName(); }

        void setState(MembershipState state) { this.state = state; }

        void refreshExpiry() {
            if (!(state instanceof FrozenState)
                    && LocalDate.now().isAfter(expiryDate)
                    && !(state instanceof ExpiredState)) {
                state = new ExpiredState();
            }
        }

        public boolean isActive() {
            refreshExpiry();
            return state.canAccess();
        }

        public boolean canAccessBranch(Branch branch) {
            refreshExpiry();
            return state.canAccess()
                    && (plan.allBranchAccess() || homeBranch.getId() == branch.getId());
        }

        public boolean canBookClass() {
            refreshExpiry();
            int limit = plan.classLimit();
            return state.canAccess() && (limit == -1 || classBookings < limit);
        }

        public void increaseBookings() { classBookings++; }
        public void decreaseBookings() { if (classBookings > 0) classBookings--; }

        void startFreeze() { freezeDate = LocalDate.now(); }

        void endFreeze() {
            if (freezeDate != null) {
                long days = Math.max(1, ChronoUnit.DAYS.between(freezeDate, LocalDate.now()));
                expiryDate = expiryDate.plusDays(days);
                freezeDate = null;
            }
        }

        public void freeze() { refreshExpiry(); state.freeze(this); }
        public void unfreeze() { state.unfreeze(this); }

        public double renew() {
            refreshExpiry();
            LocalDate start = expiryDate.isBefore(LocalDate.now())
                    ? LocalDate.now() : expiryDate;
            expiryDate = start.plusDays(plan.getDurationDays());
            state = new ActiveState();
            freezeDate = null;
            classBookings = 0;
            return plan.getPrice();
        }

        public double upgrade(MembershipPlan newPlan) {
            refreshExpiry();
            if (!state.canAccess()) {
                System.out.println("Only an active member can upgrade.");
                return -1;
            }
            if (newPlan.getPrice() <= plan.getPrice()) {
                System.out.println("Select a higher-priced plan.");
                return -1;
            }
            long daysLeft = Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), expiryDate));
            double charge = ((newPlan.getPrice() - plan.getPrice()) / 30.0) * daysLeft;
            plan = newPlan;
            return charge;
        }

        public String toString() {
            refreshExpiry();
            return "ID: " + id + " | Name: " + name + " | Plan: " + plan.getName()
                    + " | Status: " + state.getName() + " | Expires: " + expiryDate;
        }
    }

    // -------------------- TRAINER --------------------
    static class Trainer {
        private final int id;
        private final String name;
        private final ArrayList<Integer> assignedMemberIds = new ArrayList<>();

        Trainer(int id, String name) {
            this.id = id;
            this.name = name;
        }

        public int getId() { return id; }
        public String getName() { return name; }

        public void assign(Member member) {
            if (!assignedMemberIds.contains(member.getId())) {
                assignedMemberIds.add(member.getId());
            }
            System.out.println(member.getName() + " assigned to " + name);
        }

        public String toString() {
            return "Trainer ID: " + id + " | " + name
                    + " | Assigned members: " + assignedMemberIds.size();
        }
    }

    // -------------------- FITNESS CLASS + ARRAYLIST WAITLIST --------------------
    static class FitnessClass {
        private final int id;
        private final String name;
        private final Branch branch;
        private final int capacity;
        private final ArrayList<Member> bookedMembers = new ArrayList<>();
        private final ArrayList<Member> waitlist = new ArrayList<>();

        FitnessClass(int id, String name, Branch branch, int capacity) {
            this.id = id;
            this.name = name;
            this.branch = branch;
            this.capacity = capacity;
        }

        public int getId() { return id; }

        public void book(Member member) {
            if (!member.canAccessBranch(branch)) {
                System.out.println("Booking denied: membership/branch access not allowed.");
                return;
            }
            if (!member.canBookClass()) {
                System.out.println("Booking denied: inactive membership or class limit reached.");
                return;
            }
            if (bookedMembers.contains(member) || waitlist.contains(member)) {
                System.out.println("Member is already booked or waitlisted.");
                return;
            }

            if (bookedMembers.size() < capacity) {
                bookedMembers.add(member);
                member.increaseBookings();
                System.out.println("Booking confirmed for " + member.getName());
            } else {
                waitlist.add(member);
                System.out.println("Class is full. " + member.getName() + " added to waitlist.");
            }
        }

        public void cancel(Member member) {
            if (bookedMembers.remove(member)) {
                member.decreaseBookings();
                System.out.println("Booking cancelled.");
                promoteWaitlistedMember();
            } else if (waitlist.remove(member)) {
                System.out.println("Removed from waitlist.");
            } else {
                System.out.println("Booking not found.");
            }
        }

        private void promoteWaitlistedMember() {
            while (bookedMembers.size() < capacity && !waitlist.isEmpty()) {
                Member next = waitlist.remove(0); // FIFO using ArrayList
                if (next.canAccessBranch(branch) && next.canBookClass()) {
                    bookedMembers.add(next);
                    next.increaseBookings();
                    System.out.println("Waitlist promotion: " + next.getName() + " is booked.");
                } else {
                    System.out.println(next.getName() + " skipped (no longer eligible).");
                }
            }
        }

        public String toString() {
            return "Class ID: " + id + " | " + name + " | Branch: " + branch.getName()
                    + " | Seats: " + bookedMembers.size() + "/" + capacity
                    + " | Waitlist: " + waitlist.size();
        }
    }

    // -------------------- ATTENDANCE / PAYMENT / SESSION --------------------
    static class Attendance {
        private final int memberId;
        private final String memberName;
        private final String branchName;
        private final LocalDate date;

        Attendance(Member member, Branch branch) {
            memberId = member.getId();
            memberName = member.getName();
            branchName = branch.getName();
            date = LocalDate.now();
        }

        public LocalDate getDate() { return date; }
        public String toString() {
            return date + " | " + memberName + " | " + branchName;
        }
    }

    static class Payment {
        private final int memberId;
        private final double amount;
        private final String description;
        private final LocalDate date;

        Payment(Member member, double amount, String description) {
            memberId = member.getId();
            this.amount = amount;
            this.description = description;
            date = LocalDate.now();
        }

        public double getAmount() { return amount; }
        public LocalDate getDate() { return date; }

        public String toString() {
            return date + " | Member ID: " + memberId + " | ₹"
                    + String.format("%.2f", amount) + " | " + description;
        }
    }

    static class TrainingSession {
        private final String memberName;
        private final String trainerName;
        private final int minutes;
        private final LocalDate date;

        TrainingSession(Member member, Trainer trainer, int minutes) {
            memberName = member.getName();
            trainerName = trainer.getName();
            this.minutes = minutes;
            date = LocalDate.now();
        }

        public String toString() {
            return date + " | " + memberName + " | " + trainerName + " | " + minutes + " minutes";
        }
    }

    // -------------------- ARRAYLIST DATA STORAGE --------------------
    static ArrayList<Member> members = new ArrayList<>();
    static ArrayList<Branch> branches = new ArrayList<>();
    static ArrayList<Trainer> trainers = new ArrayList<>();
    static ArrayList<FitnessClass> fitnessClasses = new ArrayList<>();
    static ArrayList<Attendance> attendanceRecords = new ArrayList<>();
    static ArrayList<Payment> payments = new ArrayList<>();
    static ArrayList<TrainingSession> trainingSessions = new ArrayList<>();

    static Scanner sc = new Scanner(System.in);
    static int nextMemberId = 101;
    static int nextBranchId = 1;
    static int nextTrainerId = 301;
    static int nextClassId = 501;

    // -------------------- INPUT HELPERS --------------------
    static int readInt(String message) {
        while (true) {
            System.out.print(message);
            try {
                int value = Integer.parseInt(sc.nextLine().trim());
                return value;
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid whole number.");
            }
        }
    }

    static String readText(String message) {
        System.out.print(message);
        return sc.nextLine().trim();
    }

    static double readDouble(String message) {
        while (true) {
            System.out.print(message);
            try {
                double value = Double.parseDouble(sc.nextLine().trim());
                if (value >= 0) return value;
                System.out.println("Amount cannot be negative.");
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid amount.");
            }
        }
    }

    // -------------------- SEARCH METHODS --------------------
    static Member findMember(int id) {
        for (Member member : members) {
            if (member.getId() == id) return member;
        }
        return null;
    }

    static Branch findBranch(int id) {
        for (Branch branch : branches) {
            if (branch.getId() == id) return branch;
        }
        return null;
    }

    static Trainer findTrainer(int id) {
        for (Trainer trainer : trainers) {
            if (trainer.getId() == id) return trainer;
        }
        return null;
    }

    static FitnessClass findClass(int id) {
        for (FitnessClass fitnessClass : fitnessClasses) {
            if (fitnessClass.getId() == id) return fitnessClass;
        }
        return null;
    }

    static void showPlans() {
        System.out.println("1. Basic   - ₹999 / 30 days");
        System.out.println("2. Premium - ₹1999 / 30 days");
        System.out.println("3. Elite   - ₹2999 / 30 days");
    }

    static MembershipPlan choosePlan() {
        showPlans();
        int choice = readInt("Choose plan: ");
        MembershipPlan plan = createPlan(choice);
        if (plan == null) System.out.println("Invalid plan.");
        return plan;
    }

    static void showBranches() {
        if (branches.isEmpty()) {
            System.out.println("No branches available.");
            return;
        }
        for (Branch branch : branches) System.out.println(branch);
    }

    static void showMembers() {
        if (members.isEmpty()) {
            System.out.println("No members registered.");
            return;
        }
        for (Member member : members) System.out.println(member);
    }

    static void showClasses() {
        if (fitnessClasses.isEmpty()) {
            System.out.println("No classes available.");
            return;
        }
        for (FitnessClass c : fitnessClasses) System.out.println(c);
    }

    // -------------------- MENU OPERATIONS --------------------
    static void addBranch() {
        String name = readText("Enter branch name: ");
        String city = readText("Enter city: ");
        branches.add(new Branch(nextBranchId++, name, city));
        System.out.println("Branch added successfully.");
    }

    static void registerMember() {
        if (branches.isEmpty()) {
            System.out.println("Add a branch before registering members.");
            return;
        }
        String name = readText("Enter member name: ");
        showBranches();
        int branchId = readInt("Enter home branch ID: ");
        Branch branch = findBranch(branchId);
        if (branch == null) {
            System.out.println("Invalid branch ID.");
            return;
        }
        MembershipPlan plan = choosePlan();
        if (plan == null) return;

        Member member = new Member(nextMemberId++, name, branch, plan);
        members.add(member);
        payments.add(new Payment(member, plan.getPrice(), "New membership - " + plan.getName()));
        System.out.println("Member registered. Member ID: " + member.getId());
    }

    static void addTrainer() {
        String name = readText("Enter trainer name: ");
        trainers.add(new Trainer(nextTrainerId++, name));
        System.out.println("Trainer added successfully.");
    }

    static void assignTrainer() {
        if (members.isEmpty() || trainers.isEmpty()) {
            System.out.println("Register a member and add a trainer first.");
            return;
        }
        showMembers();
        int memberId = readInt("Member ID: ");
        Member member = findMember(memberId);
        showTrainers();
        int trainerId = readInt("Trainer ID: ");
        Trainer trainer = findTrainer(trainerId);
        if (member == null || trainer == null) {
            System.out.println("Invalid member or trainer ID.");
            return;
        }
        if (!member.getPlan().personalTrainerIncluded()) {
            System.out.println("Note: this plan does not include personal training; assignment is recorded as an optional service.");
        }
        trainer.assign(member);
    }

    static void showTrainers() {
        if (trainers.isEmpty()) {
            System.out.println("No trainers available.");
            return;
        }
        for (Trainer trainer : trainers) System.out.println(trainer);
    }

    static void recordTrainingSession() {
        if (members.isEmpty() || trainers.isEmpty()) {
            System.out.println("Add members and trainers first.");
            return;
        }
        showMembers();
        Member member = findMember(readInt("Member ID: "));
        showTrainers();
        Trainer trainer = findTrainer(readInt("Trainer ID: "));
        if (member == null || trainer == null) {
            System.out.println("Invalid member or trainer ID.");
            return;
        }
        if (!member.isActive()) {
            System.out.println("Member must have an active membership.");
            return;
        }
        int minutes = readInt("Session duration in minutes: ");
        if (minutes <= 0) {
            System.out.println("Duration must be positive.");
            return;
        }
        trainingSessions.add(new TrainingSession(member, trainer, minutes));
        System.out.println("Training session recorded.");
    }

    static void addFitnessClass() {
        if (branches.isEmpty()) {
            System.out.println("Add a branch first.");
            return;
        }
        String name = readText("Enter class name: ");
        showBranches();
        Branch branch = findBranch(readInt("Branch ID: "));
        if (branch == null) {
            System.out.println("Invalid branch.");
            return;
        }
        int capacity = readInt("Enter class capacity: ");
        if (capacity <= 0) {
            System.out.println("Capacity must be positive.");
            return;
        }
        fitnessClasses.add(new FitnessClass(nextClassId++, name, branch, capacity));
        System.out.println("Fitness class created.");
    }

    static void bookFitnessClass() {
        if (fitnessClasses.isEmpty() || members.isEmpty()) {
            System.out.println("Add a class and register members first.");
            return;
        }
        showClasses();
        FitnessClass c = findClass(readInt("Class ID: "));
        showMembers();
        Member m = findMember(readInt("Member ID: "));
        if (c == null || m == null) {
            System.out.println("Invalid class or member ID.");
            return;
        }
        c.book(m);
    }

    static void cancelFitnessBooking() {
        showClasses();
        FitnessClass c = findClass(readInt("Class ID: "));
        showMembers();
        Member m = findMember(readInt("Member ID: "));
        if (c == null || m == null) {
            System.out.println("Invalid class or member ID.");
            return;
        }
        c.cancel(m);
    }

    static void markAttendance() {
        if (members.isEmpty() || branches.isEmpty()) {
            System.out.println("Register members and branches first.");
            return;
        }
        showMembers();
        Member member = findMember(readInt("Member ID: "));
        showBranches();
        Branch branch = findBranch(readInt("Branch ID: "));
        if (member == null || branch == null) {
            System.out.println("Invalid member or branch ID.");
            return;
        }
        if (member.canAccessBranch(branch)) {
            attendanceRecords.add(new Attendance(member, branch));
            System.out.println("Attendance marked successfully.");
        } else {
            System.out.println("Access denied: membership is inactive or plan does not allow this branch.");
        }
    }

    static void freezeMember() {
        showMembers();
        Member member = findMember(readInt("Member ID: "));
        if (member == null) {
            System.out.println("Member not found.");
            return;
        }
        member.freeze();
    }

    static void unfreezeMember() {
        showMembers();
        Member member = findMember(readInt("Member ID: "));
        if (member == null) {
            System.out.println("Member not found.");
            return;
        }
        member.unfreeze();
    }

    static void renewMember() {
        showMembers();
        Member member = findMember(readInt("Member ID: "));
        if (member == null) {
            System.out.println("Member not found.");
            return;
        }
        double amount = member.renew();
        payments.add(new Payment(member, amount, "Membership renewal"));
        System.out.println("Renewal successful. Amount: ₹" + amount);
    }

    static void upgradeMember() {
        showMembers();
        Member member = findMember(readInt("Member ID: "));
        if (member == null) {
            System.out.println("Member not found.");
            return;
        }
        System.out.println("Choose a higher plan:");
        MembershipPlan newPlan = choosePlan();
        if (newPlan == null) return;
        double amount = member.upgrade(newPlan);
        if (amount >= 0) {
            payments.add(new Payment(member, amount, "Plan upgrade to " + newPlan.getName()));
            System.out.println("Upgrade successful. Prorated charge: ₹" + String.format("%.2f", amount));
        }
    }

    static void showAttendance() {
        if (attendanceRecords.isEmpty()) {
            System.out.println("No attendance records.");
            return;
        }
        for (Attendance a : attendanceRecords) System.out.println(a);
    }

    static void showPayments() {
        if (payments.isEmpty()) {
            System.out.println("No payment records.");
            return;
        }
        for (Payment p : payments) System.out.println(p);
    }

    static void showTrainingSessions() {
        if (trainingSessions.isEmpty()) {
            System.out.println("No training sessions recorded.");
            return;
        }
        for (TrainingSession session : trainingSessions) System.out.println(session);
    }

    static void monthlyReport() {
        YearMonth month = YearMonth.now();
        int visits = 0;
        double revenue = 0;
        for (Attendance a : attendanceRecords) {
            if (YearMonth.from(a.getDate()).equals(month)) visits++;
        }
        for (Payment p : payments) {
            if (YearMonth.from(p.getDate()).equals(month)) revenue += p.getAmount();
        }
        System.out.println("\n===== MONTHLY REPORT: " + month + " =====");
        System.out.println("Total members: " + members.size());
        System.out.println("Attendance visits: " + visits);
        System.out.println("Revenue: ₹" + String.format("%.2f", revenue));
        System.out.println("Personal training sessions: " + trainingSessions.size());
    }

    // -------------------- MAIN MENU --------------------
    static void printMenu() {
        System.out.println("\n========== GYM MANAGEMENT SYSTEM ==========");
        System.out.println("1.  Add branch");
        System.out.println("2.  Register member");
        System.out.println("3.  View members");
        System.out.println("4.  Add trainer");
        System.out.println("5.  Assign trainer to member");
        System.out.println("6.  Record personal training session");
        System.out.println("7.  Create fitness class");
        System.out.println("8.  View fitness classes");
        System.out.println("9.  Book a fitness class");
        System.out.println("10. Cancel class booking");
        System.out.println("11. Mark attendance / check-in");
        System.out.println("12. Freeze membership");
        System.out.println("13. Unfreeze membership");
        System.out.println("14. Renew membership");
        System.out.println("15. Upgrade membership");
        System.out.println("16. View attendance records");
        System.out.println("17. View payment history");
        System.out.println("18. Monthly report");
        System.out.println("19. View trainers");
        System.out.println("20. View training sessions");
        System.out.println("0.  Exit");
        System.out.println("===========================================");
    }

    public static void main(String[] args) {
        // Optional starter branches. The user can add more through the menu.
        branches.add(new Branch(nextBranchId++, "Main Branch", "Hyderabad"));
        branches.add(new Branch(nextBranchId++, "City Branch", "Secunderabad"));

        System.out.println("Welcome to Gym Membership Management System!");
        System.out.println("Two sample branches have been added. You can add unlimited records during this run.");

        boolean running = true;
        while (running) {
            printMenu();
            int choice = readInt("Enter your choice: ");

            switch (choice) {
                case 1: addBranch(); break;
                case 2: registerMember(); break;
                case 3: showMembers(); break;
                case 4: addTrainer(); break;
                case 5: assignTrainer(); break;
                case 6: recordTrainingSession(); break;
                case 7: addFitnessClass(); break;
                case 8: showClasses(); break;
                case 9: bookFitnessClass(); break;
                case 10: cancelFitnessBooking(); break;
                case 11: markAttendance(); break;
                case 12: freezeMember(); break;
                case 13: unfreezeMember(); break;
                case 14: renewMember(); break;
                case 15: upgradeMember(); break;
                case 16: showAttendance(); break;
                case 17: showPayments(); break;
                case 18: monthlyReport(); break;
                case 19: showTrainers(); break;
                case 20: showTrainingSessions(); break;
                case 0:
                    running = false;
                    System.out.println("Thank you for using the Gym Management System!");
                    break;
                default:
                    System.out.println("Invalid option. Please choose from the menu.");
            }
        }
        sc.close();
    }
}
