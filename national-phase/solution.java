import java.util.*;
import java.io.*;

class Player {
	static class Point {
		int x, y;

		Point(int x, int y) {
			this.x = x;
			this.y = y;
		}

		double dist(Point p) {
			double dx = this.x - p.x;
			double dy = this.y - p.y;
			return Math.sqrt(dx * dx + dy * dy);
		}
	}

	static class Building {
		int id, type;
		Point loc;
		int[] astronautsByType = new int[21];
		int totalAstronauts = 0;
		boolean hasTeleporterEntrance = false;
		boolean hasTeleporterExit = false;

		Building(int id, int type, int x, int y) {
			this.id = id;
			this.type = type;
			this.loc = new Point(x, y);
		}
	}

	static class Route {
		int u, v, capacity;
		double length;
		boolean isTeleporter;

		Route(int u, int v, int capacity, double length) {
			this.u = u;
			this.v = v;
			this.capacity = capacity;
			this.length = length;
			this.isTeleporter = (capacity == 0);
		}
	}

	static class Pod {
		int id;
		List<Integer> path = new ArrayList<>();
	}

	static class Demand {
		Building pad;
		int astronautType;
		int count;
		List<Building> targetModules = new ArrayList<>();

		Demand(Building pad, int type, int count) {
			this.pad = pad;
			this.astronautType = type;
			this.count = count;
		}
	}

	static class Action implements Comparable<Action> {
		String type;
		int building1, building2;
		double cost;
		double priority;

		public int compareTo(Action o) {
			return Double.compare(o.priority, this.priority);
		}
	}

	static int resources;
	static Map<Integer, Building> buildings = new HashMap<>();
	static Map<Long, Route> routeMap = new HashMap<>();
	static List<Route> routes = new ArrayList<>();
	static List<Pod> pods = new ArrayList<>();
	static Set<Integer> usedPodIds = new HashSet<>();
	static int[][] hops = new int[151][151];
	static int[][] nextHop = new int[151][151];
	static int[] connectionCount = new int[151];
	static int maxBuildingId = 0;
	static Set<Long> coveredSegments = new HashSet<>();

	public static void main(String[] args) {
		Scanner in = new Scanner(System.in);

		while (true) {
			parseInput(in);
			computeAllPairsShortestPaths();
			List<Demand> demands = analyzeDemands();
			List<String> actions = generateOptimalActions(demands);

			if (actions.isEmpty()) {
				System.out.println("WAIT");
			} else {
				System.out.println(String.join(";", actions));
			}
		}
	}

	static void parseInput(Scanner in) {
		resources = in.nextInt();

		routes.clear();
		routeMap.clear();
		Arrays.fill(connectionCount, 0);
		for (Building b : buildings.values()) {
			b.hasTeleporterEntrance = false;
			b.hasTeleporterExit = false;
		}

		int numTravelRoutes = in.nextInt();
		for (int i = 0; i < numTravelRoutes; i++) {
			int u = in.nextInt();
			int v = in.nextInt();
			int cap = in.nextInt();

			double len = 0;
			if (buildings.containsKey(u) && buildings.containsKey(v)) {
				len = buildings.get(u).loc.dist(buildings.get(v).loc);
			}

			Route r = new Route(u, v, cap, len);
			routes.add(r);
			routeMap.put(routeKey(u, v), r);

			if (cap == 0) {
				if (buildings.containsKey(u))
					buildings.get(u).hasTeleporterEntrance = true;
				if (buildings.containsKey(v))
					buildings.get(v).hasTeleporterExit = true;
			} else {
				connectionCount[u]++;
				connectionCount[v]++;
			}
		}

		int numPods = in.nextInt();
		if (in.hasNextLine())
			in.nextLine();
		pods.clear();
		usedPodIds.clear();
		coveredSegments.clear();

		for (int i = 0; i < numPods; i++) {
			String[] parts = in.nextLine().split(" ");
			Pod p = new Pod();
			p.id = Integer.parseInt(parts[0]);
			usedPodIds.add(p.id);
			int numStops = Integer.parseInt(parts[1]);
			for (int j = 0; j < numStops; j++) {
				p.path.add(Integer.parseInt(parts[2 + j]));
			}
			pods.add(p);

			for (int j = 0; j < p.path.size() - 1; j++) {
				coveredSegments.add(routeKey(p.path.get(j), p.path.get(j + 1)));
			}
		}

		int numNewBuildings = in.nextInt();
		if (in.hasNextLine())
			in.nextLine();

		for (int i = 0; i < numNewBuildings; i++) {
			String[] parts = in.nextLine().split(" ");
			int type = Integer.parseInt(parts[0]);
			int id = Integer.parseInt(parts[1]);
			int x = Integer.parseInt(parts[2]);
			int y = Integer.parseInt(parts[3]);

			maxBuildingId = Math.max(maxBuildingId, id);

			Building b = new Building(id, type, x, y);
			if (type == 0) {
				int numAstro = Integer.parseInt(parts[4]);
				b.totalAstronauts = numAstro;
				for (int k = 0; k < numAstro; k++) {
					int aType = Integer.parseInt(parts[5 + k]);
					b.astronautsByType[aType]++;
				}
			}
			buildings.put(id, b);
		}
	}

	static void computeAllPairsShortestPaths() {
		for (int i = 0; i <= maxBuildingId; i++) {
			for (int j = 0; j <= maxBuildingId; j++) {
				hops[i][j] = (i == j) ? 0 : 99999;
				nextHop[i][j] = -1;
			}
		}

		for (Route r : routes) {
			int weight = r.isTeleporter ? 0 : 1;
			if (weight < hops[r.u][r.v]) {
				hops[r.u][r.v] = weight;
				nextHop[r.u][r.v] = r.v;
			}
			if (weight < hops[r.v][r.u]) {
				hops[r.v][r.u] = weight;
				nextHop[r.v][r.u] = r.u;
			}
		}

		for (int k = 0; k <= maxBuildingId; k++) {
			if (!buildings.containsKey(k))
				continue;
			for (int i = 0; i <= maxBuildingId; i++) {
				if (!buildings.containsKey(i))
					continue;
				if (hops[i][k] >= 99999)
					continue;
				for (int j = 0; j <= maxBuildingId; j++) {
					if (!buildings.containsKey(j))
						continue;
					if (hops[i][k] + hops[k][j] < hops[i][j]) {
						hops[i][j] = hops[i][k] + hops[k][j];
						nextHop[i][j] = nextHop[i][k];
					}
				}
			}
		}
	}

	static List<Integer> reconstructPath(int from, int to) {
		if (hops[from][to] >= 99999)
			return null;

		List<Integer> path = new ArrayList<>();
		path.add(from);

		int current = from;
		int safety = 0;
		while (current != to && safety < 100) {
			current = nextHop[current][to];
			if (current == -1)
				return null;
			path.add(current);
			safety++;
		}

		return path;
	}

	static List<Demand> analyzeDemands() {
		Map<Integer, List<Building>> modulesByType = new HashMap<>();
		for (Building b : buildings.values()) {
			if (b.type > 0) {
				modulesByType.computeIfAbsent(b.type, k -> new ArrayList<>()).add(b);
			}
		}

		List<Demand> demands = new ArrayList<>();

		for (Building pad : buildings.values()) {
			if (pad.type != 0)
				continue;

			for (int t = 1; t <= 20; t++) {
				if (pad.astronautsByType[t] > 0) {
					List<Building> modules = modulesByType.get(t);
					if (modules == null || modules.isEmpty())
						continue;

					Demand d = new Demand(pad, t, pad.astronautsByType[t]);
					d.targetModules.addAll(modules);

					final Building finalPad = pad;
					d.targetModules.sort((a, b) -> {
						double distA = finalPad.loc.dist(a.loc);
						double distB = finalPad.loc.dist(b.loc);
						return Double.compare(distA, distB);
					});

					demands.add(d);
				}
			}
		}

		demands.sort((a, b) -> Integer.compare(b.count, a.count));

		return demands;
	}

	static List<String> generateOptimalActions(List<Demand> demands) {
		List<String> actions = new ArrayList<>();

		actions.addAll(connectUnconnectedDemands(demands));
		actions.addAll(buildBalancingConnections(demands));
		actions.addAll(ensureAllTubesHavePods());
		actions.addAll(upgradeHighTrafficTubes(demands));
		actions.addAll(buildTeleporters(demands));
		actions.addAll(addExtraPodsForTraffic(demands)); // NEW
		actions.addAll(spendRemainingResources(demands));

		return actions;
	}

	static List<String> connectUnconnectedDemands(List<Demand> demands) {
		List<String> actions = new ArrayList<>();

		for (Demand demand : demands) {
			Building pad = demand.pad;

			boolean hasAnyConnection = false;
			for (Building mod : demand.targetModules) {
				if (hops[pad.id][mod.id] < 99999) {
					hasAnyConnection = true;
					break;
				}
			}

			if (hasAnyConnection)
				continue;

			Building bestMod = null;
			double bestCost = Double.MAX_VALUE;

			for (Building mod : demand.targetModules) {
				if (routeMap.containsKey(routeKey(pad.id, mod.id)))
					continue;

				double distance = pad.loc.dist(mod.loc);
				double tubeCost = Math.floor(distance * 10);

				if (tubeCost < bestCost && canBuildTube(pad, mod)) {
					bestCost = tubeCost;
					bestMod = mod;
				}
			}

			if (bestMod != null && resources >= bestCost + 1000) {
				actions.add("TUBE " + pad.id + " " + bestMod.id);
				resources -= bestCost;

				double len = pad.loc.dist(bestMod.loc);
				Route newRoute = new Route(pad.id, bestMod.id, 1, len);
				routes.add(newRoute);
				routeMap.put(routeKey(pad.id, bestMod.id), newRoute);
				connectionCount[pad.id]++;
				connectionCount[bestMod.id]++;

				int podId = getNextPodId();
				actions.add("POD " + podId + " " + pad.id + " " + bestMod.id + " " + pad.id);
				resources -= 1000;

				Pod newPod = new Pod();
				newPod.id = podId;
				newPod.path.add(pad.id);
				newPod.path.add(bestMod.id);
				newPod.path.add(pad.id);
				pods.add(newPod);
				usedPodIds.add(podId);
				coveredSegments.add(routeKey(pad.id, bestMod.id));

				computeAllPairsShortestPaths();
			}
		}

		return actions;
	}

	static List<String> buildBalancingConnections(List<Demand> demands) {
		List<String> actions = new ArrayList<>();
		List<Action> candidates = new ArrayList<>();

		for (Demand demand : demands) {
			Building pad = demand.pad;
			int numModules = demand.targetModules.size();

			if (numModules <= 1)
				continue;

			int reachableModules = 0;
			for (Building mod : demand.targetModules) {
				if (hops[pad.id][mod.id] < 99999) {
					reachableModules++;
				}
			}

			// TWEAK: slightly more aggressive
			int targetModulesToConnect = Math.min(numModules,
					Math.max(reachableModules + 1, demand.count / 35));

			for (Building mod : demand.targetModules) {
				if (reachableModules >= targetModulesToConnect)
					break;
				if (hops[pad.id][mod.id] < 99999)
					continue;
				if (routeMap.containsKey(routeKey(pad.id, mod.id)))
					continue;

				double distance = pad.loc.dist(mod.loc);
				double tubeCost = Math.floor(distance * 10);

				if (tubeCost > resources - 1000)
					continue;
				if (!canBuildTube(pad, mod))
					continue;

				double priority = (double) demand.count / (tubeCost + 1)
						* (numModules - reachableModules);

				Action action = new Action();
				action.type = "TUBE";
				action.building1 = pad.id;
				action.building2 = mod.id;
				action.cost = tubeCost;
				action.priority = priority;

				candidates.add(action);
			}
		}

		Collections.sort(candidates);

		for (Action action : candidates) {
			if (resources < action.cost + 1000)
				continue;

			Building b1 = buildings.get(action.building1);
			Building b2 = buildings.get(action.building2);

			if (b1 == null || b2 == null)
				continue;
			if (connectionCount[b1.id] >= 5 || connectionCount[b2.id] >= 5)
				continue;
			if (routeMap.containsKey(routeKey(b1.id, b2.id)))
				continue;
			if (!canBuildTube(b1, b2))
				continue;

			actions.add("TUBE " + b1.id + " " + b2.id);
			resources -= action.cost;

			double len = b1.loc.dist(b2.loc);
			Route newRoute = new Route(b1.id, b2.id, 1, len);
			routes.add(newRoute);
			routeMap.put(routeKey(b1.id, b2.id), newRoute);
			connectionCount[b1.id]++;
			connectionCount[b2.id]++;

			if (resources >= 1000) {
				int podId = getNextPodId();
				actions.add("POD " + podId + " " + b1.id + " " + b2.id + " " + b1.id);
				resources -= 1000;

				Pod newPod = new Pod();
				newPod.id = podId;
				newPod.path.add(b1.id);
				newPod.path.add(b2.id);
				newPod.path.add(b1.id);
				pods.add(newPod);
				usedPodIds.add(podId);
				coveredSegments.add(routeKey(b1.id, b2.id));
			}

			computeAllPairsShortestPaths();
		}

		return actions;
	}

	static List<String> ensureAllTubesHavePods() {
		List<String> actions = new ArrayList<>();

		for (Route route : routes) {
			if (route.isTeleporter)
				continue;
			if (coveredSegments.contains(routeKey(route.u, route.v)))
				continue;

			if (resources >= 1000) {
				int podId = getNextPodId();
				actions.add("POD " + podId + " " + route.u + " " + route.v + " " + route.u);
				resources -= 1000;
				coveredSegments.add(routeKey(route.u, route.v));

				Pod newPod = new Pod();
				newPod.id = podId;
				newPod.path.add(route.u);
				newPod.path.add(route.v);
				newPod.path.add(route.u);
				pods.add(newPod);
				usedPodIds.add(podId);
			}
		}

		return actions;
	}

	static List<String> upgradeHighTrafficTubes(List<Demand> demands) {
		List<String> actions = new ArrayList<>();

		Map<Long, Integer> tubeTraffic = new HashMap<>();

		for (Demand demand : demands) {
			for (Building mod : demand.targetModules) {
				List<Integer> path = reconstructPath(demand.pad.id, mod.id);
				if (path == null)
					continue;

				int trafficShare = demand.count / demand.targetModules.size();

				for (int i = 0; i < path.size() - 1; i++) {
					int a = path.get(i);
					int b = path.get(i + 1);
					Route r = routeMap.get(routeKey(a, b));
					if (r != null && !r.isTeleporter) {
						long key = routeKey(a, b);
						tubeTraffic.merge(key, trafficShare, Integer::sum);
					}
				}
			}
		}

		List<Map.Entry<Long, Integer>> sortedTraffic = new ArrayList<>(tubeTraffic.entrySet());
		sortedTraffic.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));

		for (Map.Entry<Long, Integer> entry : sortedTraffic) {
			Route r = routeMap.get(entry.getKey());
			if (r == null || r.isTeleporter)
				continue;

			int traffic = entry.getValue();
			int neededCapacity = (traffic + 99) / 100;

			while (r.capacity < neededCapacity && r.capacity < 5) {
				double upgradeCost = Math.floor(r.length * 10) * (r.capacity + 1);
				if (resources >= upgradeCost) {
					actions.add("UPGRADE " + r.u + " " + r.v);
					resources -= upgradeCost;
					r.capacity++;

					if (resources >= 1000) {
						int podId = getNextPodId();
						actions.add("POD " + podId + " " + r.u + " " + r.v + " " + r.u);
						resources -= 1000;

						Pod newPod = new Pod();
						newPod.id = podId;
						newPod.path.add(r.u);
						newPod.path.add(r.v);
						newPod.path.add(r.u);
						pods.add(newPod);
						usedPodIds.add(podId);
					}
				} else {
					break;
				}
			}
		}

		return actions;
	}

	static List<String> buildTeleporters(List<Demand> demands) {
		List<String> actions = new ArrayList<>();
		List<Action> candidates = new ArrayList<>();

		for (Demand demand : demands) {
			for (Building mod : demand.targetModules) {
				Building pad = demand.pad;

				if (pad.hasTeleporterEntrance || mod.hasTeleporterExit)
					continue;

				int currentHops = hops[pad.id][mod.id];

				double speedGain = currentHops * demand.count;

				double distance = pad.loc.dist(mod.loc);
				double tubeCost = Math.floor(distance * 10);

				// TWEAK: slightly lower threshold
				boolean worthIt = (currentHops >= 99999) ||
						(speedGain >= 2500) ||
						(tubeCost >= 450 && demand.count >= 18) ||
						(currentHops >= 2 && demand.count >= 25);

				if (worthIt) {
					Action action = new Action();
					action.type = "TELEPORT";
					action.building1 = pad.id;
					action.building2 = mod.id;
					action.cost = 5000;
					action.priority = speedGain / 5000.0;

					candidates.add(action);
				}
			}
		}

		Collections.sort(candidates);

		for (Action action : candidates) {
			if (resources < 5000)
				break;

			Building b1 = buildings.get(action.building1);
			Building b2 = buildings.get(action.building2);

			if (b1 == null || b2 == null)
				continue;
			if (b1.hasTeleporterEntrance || b2.hasTeleporterExit)
				continue;

			actions.add("TELEPORT " + b1.id + " " + b2.id);
			resources -= 5000;

			double len = b1.loc.dist(b2.loc);
			Route newRoute = new Route(b1.id, b2.id, 0, len);
			routes.add(newRoute);
			routeMap.put(routeKey(b1.id, b2.id), newRoute);

			b1.hasTeleporterEntrance = true;
			b2.hasTeleporterExit = true;

			computeAllPairsShortestPaths();
		}

		return actions;
	}

	// NEW: Add extra pods on high traffic routes even without upgrading
	static List<String> addExtraPodsForTraffic(List<Demand> demands) {
		List<String> actions = new ArrayList<>();

		Map<Long, Integer> tubeTraffic = new HashMap<>();

		for (Demand demand : demands) {
			for (Building mod : demand.targetModules) {
				List<Integer> path = reconstructPath(demand.pad.id, mod.id);
				if (path == null)
					continue;

				int trafficShare = demand.count / demand.targetModules.size();

				for (int i = 0; i < path.size() - 1; i++) {
					int a = path.get(i);
					int b = path.get(i + 1);
					Route r = routeMap.get(routeKey(a, b));
					if (r != null && !r.isTeleporter) {
						tubeTraffic.merge(routeKey(a, b), trafficShare, Integer::sum);
					}
				}
			}
		}

		for (Map.Entry<Long, Integer> entry : tubeTraffic.entrySet()) {
			Route r = routeMap.get(entry.getKey());
			if (r == null || r.isTeleporter)
				continue;

			int traffic = entry.getValue();
			int desiredPods = Math.min(r.capacity, (traffic + 79) / 80);

			// Count current pods on this segment
			int currentPods = 0;
			for (Pod p : pods) {
				for (int i = 0; i < p.path.size() - 1; i++) {
					if (routeKey(p.path.get(i), p.path.get(i + 1)) == entry.getKey()) {
						currentPods++;
						break;
					}
				}
			}

			while (currentPods < desiredPods && resources >= 1000) {
				int podId = getNextPodId();
				actions.add("POD " + podId + " " + r.u + " " + r.v + " " + r.u);
				resources -= 1000;
				currentPods++;

				Pod newPod = new Pod();
				newPod.id = podId;
				newPod.path.add(r.u);
				newPod.path.add(r.v);
				newPod.path.add(r.u);
				pods.add(newPod);
				usedPodIds.add(podId);
			}
		}

		return actions;
	}

	static List<String> spendRemainingResources(List<Demand> demands) {
		List<String> actions = new ArrayList<>();

		for (Demand demand : demands) {
			if (resources < 5000)
				break;

			for (Building mod : demand.targetModules) {
				if (resources < 5000)
					break;

				Building pad = demand.pad;
				if (pad.hasTeleporterEntrance || mod.hasTeleporterExit)
					continue;

				int currentHops = hops[pad.id][mod.id];
				if (currentHops == 0)
					continue;
				if (currentHops >= 99999)
					continue;

				// TWEAK: slightly lower threshold
				if (currentHops >= 1 && demand.count >= 8) {
					actions.add("TELEPORT " + pad.id + " " + mod.id);
					resources -= 5000;

					Route newRoute = new Route(pad.id, mod.id, 0, pad.loc.dist(mod.loc));
					routes.add(newRoute);
					routeMap.put(routeKey(pad.id, mod.id), newRoute);

					pad.hasTeleporterEntrance = true;
					mod.hasTeleporterExit = true;

					computeAllPairsShortestPaths();
				}
			}
		}

		for (Demand demand : demands) {
			Building pad = demand.pad;

			for (Building mod : demand.targetModules) {
				if (resources < 2000)
					break;
				if (hops[pad.id][mod.id] < 99999)
					continue;
				if (routeMap.containsKey(routeKey(pad.id, mod.id)))
					continue;

				double distance = pad.loc.dist(mod.loc);
				double tubeCost = Math.floor(distance * 10);

				if (tubeCost + 1000 > resources)
					continue;
				if (!canBuildTube(pad, mod))
					continue;

				actions.add("TUBE " + pad.id + " " + mod.id);
				resources -= tubeCost;

				Route newRoute = new Route(pad.id, mod.id, 1, distance);
				routes.add(newRoute);
				routeMap.put(routeKey(pad.id, mod.id), newRoute);
				connectionCount[pad.id]++;
				connectionCount[mod.id]++;

				int podId = getNextPodId();
				actions.add("POD " + podId + " " + pad.id + " " + mod.id + " " + pad.id);
				resources -= 1000;

				Pod newPod = new Pod();
				newPod.id = podId;
				newPod.path.add(pad.id);
				newPod.path.add(mod.id);
				newPod.path.add(pad.id);
				pods.add(newPod);
				usedPodIds.add(podId);
				coveredSegments.add(routeKey(pad.id, mod.id));

				computeAllPairsShortestPaths();
			}
		}

		return actions;
	}

	static long routeKey(int u, int v) {
		int min = Math.min(u, v);
		int max = Math.max(u, v);
		return ((long) min << 20) | max;
	}

	static int getNextPodId() {
		for (int id = 1; id <= 500; id++) {
			if (!usedPodIds.contains(id)) {
				usedPodIds.add(id);
				return id;
			}
		}
		return 1;
	}

	static boolean canBuildTube(Building b1, Building b2) {
		if (connectionCount[b1.id] >= 5 || connectionCount[b2.id] >= 5)
			return false;

		for (Building b : buildings.values()) {
			if (b.id == b1.id || b.id == b2.id)
				continue;
			if (pointOnSegment(b.loc, b1.loc, b2.loc))
				return false;
		}

		for (Route r : routes) {
			if (r.isTeleporter)
				continue;

			Building r1 = buildings.get(r.u);
			Building r2 = buildings.get(r.v);
			if (r1 == null || r2 == null)
				continue;

			if (r.u == b1.id || r.u == b2.id || r.v == b1.id || r.v == b2.id)
				continue;

			if (segmentsIntersect(b1.loc, b2.loc, r1.loc, r2.loc))
				return false;
		}

		return true;
	}

	static boolean pointOnSegment(Point A, Point B, Point C) {
		double epsilon = 0.0001;
		double dBA = B.dist(A);
		double dAC = A.dist(C);
		double dBC = B.dist(C);
		return Math.abs(dBA + dAC - dBC) < epsilon;
	}

	static boolean segmentsIntersect(Point p1, Point q1, Point p2, Point q2) {
		long d1 = crossProduct(p2, q2, p1);
		long d2 = crossProduct(p2, q2, q1);
		long d3 = crossProduct(p1, q1, p2);
		long d4 = crossProduct(p1, q1, q2);

		if (((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) &&
				((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))) {
			return true;
		}

		return false;
	}

	static long crossProduct(Point O, Point A, Point B) {
		return (long) (A.x - O.x) * (B.y - O.y) - (long) (A.y - O.y) * (B.x - O.x);
	}
}