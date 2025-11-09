## Aleph Protocol Simulator: How It Works

This program is a simplified, step-by-step Java simulation. It was designed to help me prepare for a seminar presentation in my Master's degree Distributed Systems course by modeling the core consensus logic of the Aleph protocol, as described in the paper [Aleph: Efficient Atomic Broadcast in Asynchronous Networks
with Byzantine Nodes](https://webee.technion.ac.il/people/ittay/aft19/aft19-final49.pdf).

It visualizes how a "Communication History" DAG (ch-DAG) is built and how a total order of transactions is achieved by all nodes, even in the presence of potential faults.
### The Simulation Loop

The simulator runs in a continuous `while (true)` loop, where each iteration represents a new "Round" (starting from `Round 0`).

At each round, the simulation performs three main tasks and then pauses, waiting for the user to press [Enter] to continue:

1.  **`simulateDagGrow`:** Simulates all `N` nodes creating their units for the current round.
2.  **`printDag`:** Renders the current state of the DAG in text-based ASCII art.
3.  **`runOrderUnits`:** Attempts to finalize the order of an older round by electing a Head unit.

-----

### Key Simulation Steps

#### 1\. `simulateDagGrow(currentRound)`

This function simulates the "Network Layer" of the protocol. For the `currentRound`:

* It creates **`N`** new `Unit` objects, one for each node (e.g., `P1:R0`, `P2:R0`, etc.).
* It assigns random transaction data (e.g., `[Tx_A]`) to each new unit.
* It sets the **Parents** of these new units to be all the units created in the *previous* round (`currentRound - 1`), simulating the `2f+1` quorum rule and creating the DAG's structure.
* All new units are added to the shared `dag` object.

#### 2\. `runOrderUnits(roundToDecide)`

This function acts as the "Protocol Logic" or the "Accountant," following the `OrderUnits` logic.

> **[Here you can insert the `OrderUnits` pseudo-code from the article]**
>
> ```
> Aleph:
> 1 OrderUnits(D):
> 2 linord ← []
> 3 for r = 0, 1, . . . , R(D) do
> 4 Vr ← ChooseHead(r, D)
> ...
> ```

In our simulator, this function:

* **Calculates the "delay":** It only tries to decide on `roundToDecide = currentRound - 2`. This simulates the "stability delay," as a round cannot be finalized until future rounds are built on top of it.
* **Calls the Election:** If `roundToDecide` is 0 or greater, it calls `chooseHead(roundToDecide)` to find the Head for that old round.
* **Forms the Batch:** If `chooseHead` successfully returns a Head unit, `runOrderUnits` gathers all of the Head's ancestors.
* **Finalizes the Order:** It filters out any ancestors already in the `orderedBlockchain`, sorts the new batch deterministically (first by round, then by hash), and appends them to the final `orderedBlockchain` list.

#### 3\. `chooseHead(roundToDecide)`

This function simulates the "Election" process, following the `ChooseHead` logic.

> **[Here you can insert the `ChooseHead` pseudo-code from the article]**
>
> ```
> Aleph:
> ...
> 10 ChooseHead(r, D):
> 11 πr ← GeneratePermutation(r, D)
> ...
> 15 for i = 1, 2, . . . , k do
> 16 if Decide(Ui, D) = 1 then
> 17 output Ui
> ...
> ```

In our simulator, this function:

* **Gets Candidates:** Collects all units from the `roundToDecide`.
* **Simulates `GeneratePermutation`:** Randomly shuffles the list of candidates using `Collections.shuffle()`.
* **Iterates and Calls `Decide`:** It loops through the *randomly ordered* list and calls our `decide` function on each candidate.
* **Finds the Winner:** The **first** candidate to get a `1` (YES) from the `decide` function is immediately returned as the chosen Head for that round.

#### 4\. `decide(candidate, currentRound)`

This is our simplified version of the binary consensus. It simulates the "virtual voting" by **counting descendants**.

* **Sets Voting Round:** It determines the "future" round to look for votes in, which we set as `votingRound = candidate.round + 2`.
* **Checks for Descendants:** It gets all units from the `votingRound`.
* **Counts "YES" Votes:** It loops through these "voter" units and checks if the `candidate` is one of their ancestors.
* **Checks Quorum:** It tallies the "YES" votes. If `yesVotes >= quorum (2f+1)`, it returns `1` (YES).
* **Handles Failure:** If the quorum is not met, it returns `0` (NO). (A real protocol would use `CommonVote` to break ties, but our simulation simplifies this.)