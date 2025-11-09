import java.util.*;

import java.util.*;

// --- Data Structure for a Unit ---
class Unit {
    String creator;
    int round;
    String hash; // Simplified hash, e.g., "P1:R0"
    String data;
    List<Unit> parents;
    Set<Unit> ancestors; // Cache for efficient lookups

    public Unit(String creator, int round, String hash, String data, List<Unit> parents) {
        this.creator = creator;
        this.round = round;
        this.hash = hash;
        this.data = data;
        this.parents = parents;
        this.ancestors = null; // Will be computed later
    }

    // Helper to get all ancestors (including itself)
    public Set<Unit> getAncestors() {
        if (this.ancestors != null) {
            return this.ancestors;
        }
        Set<Unit> allAncestors = new HashSet<>();
        allAncestors.add(this);
        for (Unit p : this.parents) {
            allAncestors.addAll(p.getAncestors()); // Recursive call
        }
        this.ancestors = allAncestors;
        return this.ancestors;
    }

    @Override
    public String toString() {
        return hash; // Simple representation for logging
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Unit unit = (Unit) o;
        return hash.equals(unit.hash);
    }

    @Override
    public int hashCode() {
        return Objects.hash(hash);
    }
}

// --- Data Structure for the DAG ---
class DAG {
    // Stores all units by their hash
    Map<String, Unit> unitsByHash = new HashMap<>();
    // Stores all units for a given round
    Map<Integer, List<Unit>> unitsByRound = new HashMap<>();

    public void addUnit(Unit u) {
        unitsByHash.put(u.hash, u);
        unitsByRound.putIfAbsent(u.round, new ArrayList<>());
        unitsByRound.get(u.round).add(u);
    }

    public List<Unit> getUnitsByRound(int r) {
        return unitsByRound.get(r);
    }
}

// --- The Main Simulator ---
public class AlephSimulator {

    // --- Configurable Parameters ---
    private int N; // Total Nodes
    private int f; // Faulty Nodes
    private int quorum; // 2f + 1

    // --- Simulation State ---
    private DAG dag;
    private List<Unit> orderedBlockchain;
    private Map<Integer, Unit> chosenHeads;
    private Scanner scanner;
    private Random random;

    public AlephSimulator(int n, int f) {
        this.N = n;
        this.f = f;
        this.quorum = (2 * f) + 1;

        this.dag = new DAG();
        this.orderedBlockchain = new ArrayList<>();
        this.chosenHeads = new HashMap<>();
        this.scanner = new Scanner(System.in);
        this.random = new Random();

        log("--- Aleph Protocol Simulator Initialized ---");
        log("Total Nodes (N): " + N);
        log("Faulty Nodes (f): " + f);
        log("Quorum (2f+1): " + quorum);
        log("----------------------------------------------");
        log("The simulation will decide on Round R only *after* Round R+2 is built.");
    }

    // --- Main Simulation Loop ---
    public void run() {
        int currentRound = 0;
        while (true) {
            log("\n========================================================");
            log("STARTING ROUND " + currentRound);
            log("========================================================");

            // 1. Node Activity (DAG-Grow)
            simulateDagGrow(currentRound);
            waitForInput();

            // 2. Print the DAG
            printDag(currentRound);
            waitForInput();

            // 3. Run Consensus (OrderUnits)
            // We can only decide on a round after a 2-round delay (for stability)
            int roundToDecide = currentRound - 2;
            runOrderUnits(roundToDecide, currentRound);
            waitForInput();

            currentRound++;
        }
    }

    /**
     * PART 1: Simulates all N nodes creating their units for the current round.
     */
    private void simulateDagGrow(int r) {
        log("--- Part 1: Node Activity (DAG-Grow) ---");
        log("Nodes P1 through P" + N + " are creating units for Round " + r + ".");

        // Get parents from the previous round
        List<Unit> parents = (r == 0) ? new ArrayList<>() : dag.getUnitsByRound(r - 1);

        // We assume all honest nodes (N-f) saw all parents.
        // Malicious nodes (f) might create units with fewer parents (not simulated here).
        // For simplicity, we just create N units.
        for (int i = 1; i <= N; i++) {
            String creator = "P" + i;
            String hash = creator + ":R" + r;
            // Generate some random transaction data
            String data = "[Tx_" + (char) ('A' + random.nextInt(26)) + r + "]";

            // In a real scenario, a node would wait for 2f+1 parents.
            // We'll just add all known parents from the last round.
            Unit newUnit = new Unit(creator, r, hash, data, parents);
            dag.addUnit(newUnit);
        }
        log("All " + N + " units for Round " + r + " have been created and broadcast.");
    }

    /**
     * PART 2: Prints the ASCII-art version of the DAG.
     */
    private void printDag(int maxRound) {
        log("--- Part 2: Current DAG Structure ---");
        for (int r = maxRound; r >= 0; r--) {
            List<Unit> units = dag.getUnitsByRound(r);
            if (units == null) continue;

            String border = "";
            String hashes = "";
            String data = "";
            String parentHeader = "";
            String parentList = ""; // Simplified: just show parent count

            for (Unit u : units) {
                border +=       "┌──────────┐    ";
                hashes += String.format("│ %-8s │    ", u.hash);
                data   += String.format("│ %-8s │    ", u.data);
                parentHeader += "│ Parents: │    ";
                parentList += String.format("│   %-6d │    ", u.parents.size());
            }

            log("--- ROUND " + r + " ---");
            log(border);
            log(hashes);
            log(data);
            log(parentHeader);
            log(parentList);
            log(border);

            if (r > 0) {
                log("             |                |               |");
                log("             ▼                ▼               ▼");
            }
        }
    }


    /**
     * PART 3: Runs the OrderUnits logic to finalize a round.
     */
    private void runOrderUnits(int roundToDecide, int currentRound) {
        log("--- Part 3: Running OrderUnits Protocol ---");
        if (roundToDecide < 0) {
            log("Not enough rounds built to finalize anything yet (need R+2 to decide R).");
            return;
        }

        if (chosenHeads.containsKey(roundToDecide)) {
            log("Round " + roundToDecide + " has already been finalized.");
            return;
        }

        log("Attempting to find a Head for Round " + roundToDecide + " (using data from Round " + currentRound + ").");
        Unit head = chooseHead(roundToDecide, currentRound);

        if (head != null) {
            log("SUCCESS: Head for Round " + roundToDecide + " is: " + head.hash);
            chosenHeads.put(roundToDecide, head);

            // Now, find all ancestors of this Head that aren't already ordered
            Set<Unit> ancestors = head.getAncestors();
            List<Unit> newBatch = new ArrayList<>();
            for (Unit u : ancestors) {
                if (!orderedBlockchain.contains(u)) {
                    newBatch.add(u);
                }
            }

            // Deterministically sort the new batch
            // Rule: Sort by round first, then by hash (as a tie-breaker)
            newBatch.sort(Comparator.comparingInt((Unit u) -> u.round).thenComparing((Unit u) -> u.hash));

            // Add to the final blockchain
            orderedBlockchain.addAll(newBatch);

            log("New Batch Ordered: " + newBatch);
            log("---");
            log("Final Ordered Blockchain: " + orderedBlockchain);
            log("---");

        } else {
            log("FAILURE: Could not determine a Head for Round " + roundToDecide + " yet.");
            // This might happen if no candidate got a quorum,
            // in which case a real protocol would use CommonVote in a later round.
        }
    }

    /**
     * Simulates the ChooseHead protocol.
     */
    private Unit chooseHead(int roundToDecide, int currentRound) {
        log("  -> Running ChooseHead(Round " + roundToDecide + ")...");
        List<Unit> candidates = dag.getUnitsByRound(roundToDecide);
        if (candidates == null || candidates.isEmpty()) {
            log("  -> No candidates found for Round " + roundToDecide + ".");
            return null;
        }
        log("  -> Candidates are: " + candidates);

        // 1. GeneratePermutation (Randomly shuffle the candidates)
        List<Unit> randomOrder = new ArrayList<>(candidates);
        Collections.shuffle(randomOrder);
        log("  -> Randomly permuted order: " + randomOrder);

        waitForInput();

        // 2. Iterate and call Decide
        for (Unit candidate : randomOrder) {
            log("  -> Calling Decide(" + candidate.hash + ")...");
            int decision = decide(candidate, currentRound);

            if (decision == 1) {
                log("  -> Decide(" + candidate.hash + ") returned 1 (YES). This is our Head!");
                return candidate;
            } else if (decision == 0) {
                log("  -> Decide(" + candidate.hash + ") returned 0 (NO). Checking next candidate.");
            } else {
                // decision == -1
                log("  -> Decide(" + candidate.hash + ") returned -1 (PENDING). Not enough future rounds.");
            }
        }

        log("  -> No candidate was confirmed in this pass.");
        return null;
    }

    /**
     * Simulates the Decide function using descendant-counting.
     */
    private int decide(Unit candidate, int currentRound) {
        // We decide on Round R by looking at descendants in Round R+2
        int votingRound = candidate.round + 2;

        if (currentRound < votingRound) {
            log("      -> Not enough future rounds built to decide. Need Round " + votingRound);
            return -1; // -1 means "Pending"
        }

        log("      -> Checking for descendant support in Round " + votingRound + " (Quorum: " + quorum + ")");
        List<Unit> voters = dag.getUnitsByRound(votingRound);
        if (voters == null || voters.isEmpty()) {
            log("      -> No units found in voting round " + votingRound + ".");
            return -1; // Should not happen, but good to check
        }

        int yesVotes = 0;
        for (Unit voter : voters) {
            // getAncestors() includes the unit itself.
            // A unit is a descendant if its ancestor set contains the candidate.
            if (voter.getAncestors().contains(candidate)) {
                yesVotes++;
            }
        }

        log("      -> Found " + yesVotes + " 'YES' votes (descendants) in Round " + votingRound + ".");

        if (yesVotes >= quorum) {
            log("      -> Quorum of " + quorum + " met!");
            return 1; // 1 means "YES"
        } else {
            // In a real protocol, if *no* candidate gets a quorum,
            // the CommonVote would be used in a later round (r+3, r+4) to force a decision.
            // For our simulation, we'll just say it's a "NO" for now.
            log("      -> Quorum not met. This candidate is not confirmed.");
            return 0; // 0 means "NO"
        }
    }


    // --- Helper Utilities ---
    private void log(String message) {
        System.out.println(message);
    }

    private void waitForInput() {
        log("\n... Press [Enter] to continue ...");
        scanner.nextLine();
    }

    // --- Main Entry Point ---
    public static void main(String[] args) {
        Scanner setupScanner = new Scanner(System.in);
        System.out.println("--- Setup Aleph Simulator ---");

        System.out.print("Enter Total Nodes (N) (e.g., 4): ");
        int n = Integer.parseInt(setupScanner.nextLine());

        System.out.print("Enter Max Faulty Nodes (f) (e.g., 1): ");
        int f = Integer.parseInt(setupScanner.nextLine());

        if (n < (3 * f + 1)) {
            System.out.println("Error: N must be >= 3f + 1.");
            System.out.println("For f=" + f + ", N must be at least " + (3 * f + 1));
            return;
        }

        AlephSimulator simulator = new AlephSimulator(n, f);
        simulator.run();

        setupScanner.close();
    }
}