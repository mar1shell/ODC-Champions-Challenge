import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Collectors;

/**
 * "The Efficient Opportunist" Bot for ODC Champions 2025 Quarter-Finals.
 * Strategy: Aggressive Tech Scaling -> Majority Sniping -> Efficient Resupplying.
 */

class StationObjective {
    public int stationId;
    public int objectiveScore;
    public List<Integer> objective;
    public boolean mine;

    public StationObjective(int stationId, int objectiveScore, List<Integer> objective, boolean mine) {
        this.stationId = stationId;
        this.objectiveScore = objectiveScore;
        this.objective = objective;
        this.mine = mine;
    }
}

class Station {
    public int id;
    public boolean available;
    public boolean mine;
    public List<Integer> tech;

    public Station(int id, boolean mine, boolean available, List<Integer> tech) {
        this.id = id;
        this.mine = mine;
        this.available = available;
        this.tech = tech;
    }
    
    // Helper: Calculate effective power against a planet
    public int getPowerAgainst(Planet p) {
        int power = 0;
        for (int i = 0; i < 4; i++) {
            if (p.tasks.get(i) > 0) {
                power += this.tech.get(i);
            }
        }
        return power;
    }
}

class Planet {
    public int id;
    public List<Integer> tasks;
    public int myContribution;
    public int oppContribution;
    public int colonizationScore;
    public List<String> bonuses;
    public int totalTasksRemaining;

    public Planet(int id, List<Integer> tasks, int myContribution, int oppContribution, int colonizationScore, List<String> bonuses) {
        this.id = id;
        this.tasks = tasks;
        this.myContribution = myContribution;
        this.oppContribution = oppContribution;
        this.colonizationScore = colonizationScore;
        this.bonuses = bonuses;
        this.totalTasksRemaining = 0;
        for(int t : tasks) this.totalTasksRemaining += t;
    }
}
class Game {
    public int sectorIndex;
    public Map<Integer, StationObjective> stationObjectives;
    public List<Station> myStations;
    public List<Station> oppStations;
    public List<Planet> planets;
    public List<String> myBonuses;
    public List<String> oppBonuses;
    public int myColonizationScore;
    public int oppColonizationScore;

    public Game() {
        sectorIndex = 0;
        myStations = new ArrayList<>();
        oppStations = new ArrayList<>();
        planets = new ArrayList<>();
        myBonuses = new ArrayList<>();
        oppBonuses = new ArrayList<>();
        stationObjectives = new HashMap<>();
        myColonizationScore = 0;
        oppColonizationScore = 0;
    }

    public void play() {
        // --- 1. BONUS ACTION: TECH_RESEARCH ---
        // Upgrades a specific tech level (e.g. 1 -> 2) using a specific research bonus.
        for (String bonus : myBonuses) {
            if (bonus.startsWith("TECH_RESEARCH_")) {
                try {
                    int targetLevel = Integer.parseInt(bonus.split("_")[2]);
                    for (Station s : myStations) {
                        for (int i = 0; i < 4; i++) {
                            // To reach level X, we must be at level X-1
                            if (s.tech.get(i) == targetLevel - 1) {
                                // Command: TECH_RESEARCH <station_id> <tech_index>
                                // The engine infers which bonus to use based on the level.
                                System.out.println("TECH_RESEARCH " + s.id + " " + i);
                                return;
                            }
                        }
                    }
                } catch (Exception e) {
                    // Ignore parsing errors
                }
            }
        }

        // --- 2. BONUS ACTION: NEW_TECH ---
        // Consumes ANY bonus to upgrade a tech from 0 -> 1.
        if (hasConsumableBonus()) {
            String bonusToBurn = getLeastValuableBonus();
            for (Station s : myStations) {
                for (int i = 0; i < 4; i++) {
                    if (s.tech.get(i) == 0) {
                        // FIX: Corrected order is Station -> Tech -> Bonus
                        System.out.println("NEW_TECH " + s.id + " " + i + " " + bonusToBurn);
                        return;
                    }
                }
            }
        }
        
        // --- 3. BONUS ACTION: ENERGY_CORE ---
        long disabledCount = myStations.stream().filter(s -> !s.available).count();
        if (myBonuses.contains("ENERGY_CORE")) {
            // Use core if we are significantly disabled (>60%)
            if (disabledCount >= myStations.size() * 0.6) {
                System.out.println("ENERGY_CORE");
                return;
            }
        }

        // --- 4. MAIN ACTION: COLONIZE vs RESUPPLY ---
        Move bestMove = null;
        double bestScore = -1.0;

        // Heuristic: Resupply value increases as more stations are disabled
        double resupplyValue = disabledCount * 1.5; 
        if (disabledCount == myStations.size()) resupplyValue += 500; // Force resupply if fully disabled

        List<Station> availableStations = myStations.stream().filter(s -> s.available).collect(Collectors.toList());

        for (Station station : availableStations) {
            for (Planet planet : planets) {
                double score = evaluateMove(station, planet);
                if (score > bestScore) {
                    bestScore = score;
                    bestMove = new Move(station, planet);
                }
            }
        }

        if (bestMove != null && bestScore > resupplyValue) {
            // Choose the preferred bonus. 
            // Default to 0, but take 1 if it is significantly better.
            int bonusIndex = 0;
            if (planetHasBetterBonusAtIndex1(bestMove.planet)) {
                bonusIndex = 1;
            }
            System.out.println("COLONIZE " + bestMove.station.id + " " + bestMove.planet.id + " " + bonusIndex);
        } else {
            System.out.println("RESUPPLY");
        }
    }

    // --- HELPER LOGIC ---

    class Move {
        Station station;
        Planet planet;
        public Move(Station s, Planet p) { this.station = s; this.planet = p; }
    }

    private double evaluateMove(Station station, Planet planet) {
        int tasksSolved = 0;
        boolean canContribute = false;
        
        for (int i = 0; i < 4; i++) {
            int needed = planet.tasks.get(i);
            int power = station.tech.get(i);
            if (needed > 0 && power > 0) {
                canContribute = true;
                tasksSolved += Math.min(needed, power);
            }
        }

        if (!canContribute) return -100;

        double score = 0;
        score += tasksSolved * 2.0; 

        boolean willComplete = (planet.totalTasksRemaining - tasksSolved <= 0);
        if (willComplete) {
            int myTotal = planet.myContribution + tasksSolved;
            int oppTotal = planet.oppContribution;
            
            if (myTotal > oppTotal) {
                score += planet.colonizationScore + 10;
                score += getBonusValue(planet.bonuses.get(0));
            } else if (myTotal > 0) {
                 score += getBonusValue(planet.bonuses.get(1)) + 2; 
            }
        } else {
             // Avoid investing in lost planets
             if (planet.oppContribution > planet.myContribution + tasksSolved + 5) {
                 score -= 10;
             }
        }
        return score;
    }

    private boolean planetHasBetterBonusAtIndex1(Planet p) {
        return getBonusValue(p.bonuses.get(1)) > getBonusValue(p.bonuses.get(0));
    }

    private int getBonusValue(String bonus) {
        if (bonus.contains("POINTS_3")) return 15;
        if (bonus.contains("POINTS_2")) return 10;
        if (bonus.contains("POINTS_1")) return 5;
        if (bonus.contains("ENERGY")) return 8;
        if (bonus.contains("TECH")) return 12;
        if (bonus.contains("ALIEN")) return 6;
        return 0;
    }

    private boolean hasConsumableBonus() {
        for (String b : myBonuses) {
            if (!b.equals("ENERGY_CORE")) return true;
        }
        return false;
    }

    private String getLeastValuableBonus() {
        // Priority for burning: Points < Alien < Tech < Energy
        for (String b : myBonuses) { if (b.contains("POINTS")) return b; }
        for (String b : myBonuses) { if (b.contains("ALIEN")) return b; }
        for (String b : myBonuses) { if (b.contains("TECH")) return b; }
        // Fallback: return the first available bonus that isn't null
        if (!myBonuses.isEmpty()) return myBonuses.get(0);
        return "";
    }
}
class Player {

    public static void main(String args[]) {
        Game mainGame = new Game();
        Scanner in = new Scanner(System.in);

        // --- INIT PHASE ---
        for (int i = 0; i < 8; i++) {
            int stationId = in.nextInt();
            boolean mine = in.nextInt() == 1;
            int objectiveScore = in.nextInt();
            int obj0 = in.nextInt();
            int obj1 = in.nextInt();
            int obj2 = in.nextInt();
            int obj3 = in.nextInt();
            StationObjective stationObjective = new StationObjective(stationId, objectiveScore, Arrays.asList(obj0, obj1, obj2, obj3), mine);
            mainGame.stationObjectives.put(stationId, stationObjective);
        }

        // --- GAME LOOP ---
        while (true) {
            int sectorIndex = in.nextInt();
            mainGame.sectorIndex = sectorIndex;
            mainGame.myStations.clear();
            mainGame.oppStations.clear();
            
            for (int i = 0; i < 8; i++) {
                int stationId = in.nextInt();
                boolean mine = in.nextInt() == 1;
                boolean available = in.nextInt() == 1;
                int tech0 = in.nextInt();
                int tech1 = in.nextInt();
                int tech2 = in.nextInt();
                int tech3 = in.nextInt();

                Station station = new Station(stationId, mine, available, Arrays.asList(tech0, tech1, tech2, tech3));
                if (mine) {
                    mainGame.myStations.add(station);
                } else {
                    mainGame.oppStations.add(station);
                }
            }
            
            mainGame.planets.clear();
            int planetCount = in.nextInt();
            for (int i = 0; i < planetCount; i++) {
                int planetId = in.nextInt();
                int tasks0 = in.nextInt();
                int tasks1 = in.nextInt();
                int tasks2 = in.nextInt();
                int tasks3 = in.nextInt();
                int myContribution = in.nextInt();
                int oppContribution = in.nextInt();
                int colonizationScore = in.nextInt();
                String bonus0 = in.next();
                String bonus1 = in.next();
                Planet planet = new Planet(
                    planetId,
                    Arrays.asList(tasks0, tasks1, tasks2, tasks3),
                    myContribution,
                    oppContribution,
                    colonizationScore,
                    Arrays.asList(bonus0, bonus1)
                );
                mainGame.planets.add(planet);
            }
            
            int bonusCount = in.nextInt();
            mainGame.myBonuses.clear();
            mainGame.oppBonuses.clear();
            for (int i = 0; i < bonusCount; i++) {
                boolean mine = in.nextInt() == 1;
                String bonus = in.next();
                if (mine) {
                    mainGame.myBonuses.add(bonus);
                } else {
                    mainGame.oppBonuses.add(bonus);
                }
            }
            mainGame.myColonizationScore = in.nextInt();
            mainGame.oppColonizationScore = in.nextInt();

            // Execute Bot Logic
            mainGame.play();
        }
    }
}